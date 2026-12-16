package com.bory.material.service.impl;

import java.lang.reflect.Field;
import java.math.BigDecimal;
import java.util.Map;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.common.core.domain.entity.SysDictData;
import com.bory.common.utils.SecurityUtils;
import com.bory.material.domain.Material;
import com.bory.material.domain.MaterialBom;
import com.bory.material.mapper.MaterialBomEcnLogMapper;
import com.bory.material.mapper.MaterialBomItemMapper;
import com.bory.material.mapper.MaterialBomMapper;
import com.bory.material.mapper.MaterialBomSubstituteMapper;
import com.bory.material.mapper.MaterialMapper;
import com.bory.material.service.IMaterialBomEngineService;
import com.bory.material.service.MaterialInfoFiller;
import com.bory.system.mapper.SysDictDataMapper;
import com.bory.system.number.service.BusinessNumberService;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.MockedStatic;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Q062 / BORY-12-0135：MATERIAL / BOM 编码接入统一编码中心（sys_number_rule + sys_number_log）。
 * <p>
 * 新编号体系为 MATERIAL/BOM 预迁移的 V1 规则此前无任何调用方（sys_number_log 0 条），属误导性
 * 启用规则。本测试锁定切换后的取号口径：三个写侧入口（新建物料、新建 BOM、BOM 升版）必须走
 * BusinessNumberService（generate 三参数版本，business_id 预生成可溯源），且取号前先按业务表
 * 存量最大流水抬升序列下界（对齐 Q048 · BORY-12-0119 惯例）；用户显式指定单号时不发号。
 */
class MdNumberCenterSwitchTest
{
    @BeforeEach
    void initTableInfo()
    {
        // 合并 Q053 后 insertMaterial 先走重复守卫（LambdaQueryWrapper），列名解析依赖表元数据
        TableInfoHelper.initTableInfo(
                new MapperBuilderAssistant(new MybatisConfiguration(), ""), Material.class);
    }

    // ---------- 前缀解析（守卫与两种编码格式的适配核心） ----------

    @Test
    void dashFormatResolvesPrefixThroughLastDash()
    {
        assertEquals("MAT-202612-", MdNumberAlignSupport.resolveSerialPrefix("MAT-202612-00006"));
    }

    @Test
    void noDashFormatResolvesLeadingNonDigitPrefix()
    {
        // BOM 单号格式 B + 纯数字流水（无分隔符）
        assertEquals("B", MdNumberAlignSupport.resolveSerialPrefix("B7179"));
    }

    @Test
    void unparseablePreviewYieldsNullPrefix()
    {
        assertNull(MdNumberAlignSupport.resolveSerialPrefix(null));
        assertNull(MdNumberAlignSupport.resolveSerialPrefix(""));
        assertNull(MdNumberAlignSupport.resolveSerialPrefix("20261201"));
        assertNull(MdNumberAlignSupport.resolveSerialPrefix("MAT-"));
    }

    // ---------- 新建物料 ----------

    @Test
    void materialInsertRaisesSequenceThenGeneratesViaNumberCenter()
    {
        MaterialMapper materialMapper = mock(MaterialMapper.class);
        SysDictDataMapper dictDataMapper = mock(SysDictDataMapper.class);
        BusinessNumberService numberService = mock(BusinessNumberService.class);
        MaterialServiceImpl service = new MaterialServiceImpl();
        inject(service, MaterialServiceImpl.class, "materialMapper", materialMapper);
        inject(service, MaterialServiceImpl.class, "dictDataMapper", dictDataMapper);
        inject(service, MaterialServiceImpl.class, "businessNumberService", numberService);

        when(dictDataMapper.selectDictDataById(100L)).thenReturn(unitDict(100L));
        when(materialMapper.insert(any(Material.class))).thenReturn(1);
        // 序列预览到 00009，但表内存量已至 MAT-202612-00012（迁移/导入无编码日志）
        when(numberService.preview(eq("MATERIAL"), any())).thenReturn("MAT-202612-00009");
        when(materialMapper.selectMaxMaterialSerial("MAT-202612-")).thenReturn(12L);
        when(numberService.generate(eq("MATERIAL"), any(), anyLong())).thenReturn("MAT-202612-00013");

        Material input = new Material();
        input.setMaterialName("测试物料");
        input.setBaseUnitId(100L);
        try (MockedStatic<SecurityUtils> mocked = mockStatic(SecurityUtils.class))
        {
            mocked.when(SecurityUtils::getUsername).thenReturn("tester");
            assertEquals(1, service.insertMaterial(input));
        }

        InOrder ordered = inOrder(numberService);
        ordered.verify(numberService).preview(eq("MATERIAL"), any());
        ordered.verify(numberService).ensureMinimum(eq("MATERIAL"), any(), eq(12L));
        ArgumentCaptor<Long> businessId = ArgumentCaptor.forClass(Long.class);
        ordered.verify(numberService).generate(eq("MATERIAL"), any(), businessId.capture());

        assertEquals("MAT-202612-00013", input.getMaterialCode());
        // 编码日志的 business_id 必须是物料主键（服务端预生成，可反查）
        assertNotNull(input.getId());
        assertSame(businessId.getValue(), input.getId());
    }

    @Test
    void materialInsertSkipsEnsureMinimumWhenNoExistingSerial()
    {
        MaterialMapper materialMapper = mock(MaterialMapper.class);
        SysDictDataMapper dictDataMapper = mock(SysDictDataMapper.class);
        BusinessNumberService numberService = mock(BusinessNumberService.class);
        MaterialServiceImpl service = new MaterialServiceImpl();
        inject(service, MaterialServiceImpl.class, "materialMapper", materialMapper);
        inject(service, MaterialServiceImpl.class, "dictDataMapper", dictDataMapper);
        inject(service, MaterialServiceImpl.class, "businessNumberService", numberService);

        when(dictDataMapper.selectDictDataById(100L)).thenReturn(unitDict(100L));
        when(materialMapper.insert(any(Material.class))).thenReturn(1);
        // preview 失败/无存量都不允许阻断取号（守卫静默跳过）
        when(numberService.preview(eq("MATERIAL"), any())).thenReturn("MAT-202612-00001");
        when(materialMapper.selectMaxMaterialSerial(anyString())).thenReturn(null);
        when(numberService.generate(eq("MATERIAL"), any(), anyLong())).thenReturn("MAT-202612-00001");

        Material input = new Material();
        input.setMaterialName("测试物料");
        input.setBaseUnitId(100L);
        try (MockedStatic<SecurityUtils> mocked = mockStatic(SecurityUtils.class))
        {
            mocked.when(SecurityUtils::getUsername).thenReturn("tester");
            assertEquals(1, service.insertMaterial(input));
        }
        verify(numberService, never()).ensureMinimum(anyString(), any(), anyLong());
        verify(numberService).generate(eq("MATERIAL"), any(), anyLong());
    }

    @Test
    void materialInsertSkipsGuardWhenPreviewUnusable()
    {
        MaterialMapper materialMapper = mock(MaterialMapper.class);
        SysDictDataMapper dictDataMapper = mock(SysDictDataMapper.class);
        BusinessNumberService numberService = mock(BusinessNumberService.class);
        MaterialServiceImpl service = new MaterialServiceImpl();
        inject(service, MaterialServiceImpl.class, "materialMapper", materialMapper);
        inject(service, MaterialServiceImpl.class, "dictDataMapper", dictDataMapper);
        inject(service, MaterialServiceImpl.class, "businessNumberService", numberService);

        when(dictDataMapper.selectDictDataById(100L)).thenReturn(unitDict(100L));
        when(materialMapper.insert(any(Material.class))).thenReturn(1);
        when(numberService.preview(eq("MATERIAL"), any())).thenReturn(null);
        when(numberService.generate(eq("MATERIAL"), any(), anyLong())).thenReturn("MAT-202612-00001");

        Material input = new Material();
        input.setMaterialName("测试物料");
        input.setBaseUnitId(100L);
        try (MockedStatic<SecurityUtils> mocked = mockStatic(SecurityUtils.class))
        {
            mocked.when(SecurityUtils::getUsername).thenReturn("tester");
            service.insertMaterial(input);
        }
        verify(materialMapper, never()).selectMaxMaterialSerial(anyString());
        verify(numberService, never()).ensureMinimum(anyString(), any(), anyLong());
    }

    // ---------- 新建 BOM ----------

    @Test
    void bomInsertAlignsNoDashSequenceBeforeGenerate()
    {
        MaterialBomMapper bomMapper = mock(MaterialBomMapper.class);
        MaterialMapper materialMapper = mock(MaterialMapper.class);
        BusinessNumberService numberService = mock(BusinessNumberService.class);
        MaterialBomServiceImpl service = new MaterialBomServiceImpl();
        inject(service, MaterialBomServiceImpl.class, "bomMapper", bomMapper);
        inject(service, MaterialBomServiceImpl.class, "materialMapper", materialMapper);
        inject(service, MaterialBomServiceImpl.class, "businessNumberService", numberService);

        Material parent = new Material();
        parent.setId(1L);
        parent.setStatus("0");
        when(materialMapper.selectById(1L)).thenReturn(parent);
        when(bomMapper.insert(any(MaterialBom.class))).thenReturn(1);
        when(numberService.preview(eq("BOM"), any())).thenReturn("B7179");
        when(bomMapper.selectMaxBomSerial("B")).thenReturn(9999L);
        when(numberService.generate(eq("BOM"), any(), anyLong())).thenReturn("B10000");

        MaterialBom bom = new MaterialBom();
        bom.setParentMaterialId(1L);
        bom.setBaseQty(BigDecimal.ONE);
        try (MockedStatic<SecurityUtils> mocked = mockStatic(SecurityUtils.class))
        {
            mocked.when(SecurityUtils::getUsername).thenReturn("tester");
            assertEquals(1, service.insertBom(bom));
        }

        InOrder ordered = inOrder(numberService);
        ordered.verify(numberService).preview(eq("BOM"), any());
        ordered.verify(numberService).ensureMinimum(eq("BOM"), any(), eq(9999L));
        ArgumentCaptor<Long> businessId = ArgumentCaptor.forClass(Long.class);
        ordered.verify(numberService).generate(eq("BOM"), any(), businessId.capture());
        assertEquals("B10000", bom.getBomNo());
        assertNotNull(bom.getId());
        assertSame(businessId.getValue(), bom.getId());
    }

    // ---------- BOM 升版 ----------

    @Test
    void bomUpgradeBlankNoGeneratesViaNumberCenter()
    {
        Fixture fixture = lifecycleFixture();
        Long newId = fixture.service().upgradeBomVersion(10L, null, "V2.0", "升版", "tester");

        InOrder ordered = inOrder(fixture.numberService());
        ordered.verify(fixture.numberService()).preview(eq("BOM"), any());
        ordered.verify(fixture.numberService()).ensureMinimum(eq("BOM"), any(), eq(7178L));
        ArgumentCaptor<Long> businessId = ArgumentCaptor.forClass(Long.class);
        ordered.verify(fixture.numberService()).generate(eq("BOM"), any(), businessId.capture());

        ArgumentCaptor<MaterialBom> captor = ArgumentCaptor.forClass(MaterialBom.class);
        verify(fixture.bomMapper()).insert(captor.capture());
        assertEquals("B7179", captor.getValue().getBomNo());
        assertEquals(newId, businessId.getValue());
    }

    @Test
    void bomUpgradeExplicitNoSkipsNumberCenter()
    {
        Fixture fixture = lifecycleFixture();
        try (MockedStatic<SecurityUtils> mocked = mockStatic(SecurityUtils.class))
        {
            mocked.when(SecurityUtils::getUsername).thenReturn("tester");
            fixture.service().upgradeBomVersion(10L, " B9001 ", null, "升版", "tester");
        }
        verify(fixture.numberService(), never()).generate(anyString(), any(), anyLong());
        verify(fixture.numberService(), never()).preview(anyString(), any());
        ArgumentCaptor<MaterialBom> captor = ArgumentCaptor.forClass(MaterialBom.class);
        verify(fixture.bomMapper()).insert(captor.capture());
        assertEquals("B9001", captor.getValue().getBomNo());
    }

    // ---------- 工具 ----------

    private record Fixture(MaterialBomLifecycleServiceImpl service, MaterialBomMapper bomMapper,
            BusinessNumberService numberService)
    {
    }

    private Fixture lifecycleFixture()
    {
        MaterialBomMapper bomMapper = mock(MaterialBomMapper.class);
        BusinessNumberService numberService = mock(BusinessNumberService.class);
        MaterialBomLifecycleServiceImpl service = new MaterialBomLifecycleServiceImpl();
        inject(service, MaterialBomLifecycleServiceImpl.class, "bomMapper", bomMapper);
        inject(service, MaterialBomLifecycleServiceImpl.class, "bomItemMapper", mock(MaterialBomItemMapper.class));
        inject(service, MaterialBomLifecycleServiceImpl.class, "bomSubstituteMapper",
                mock(MaterialBomSubstituteMapper.class));
        inject(service, MaterialBomLifecycleServiceImpl.class, "bomEcnLogMapper",
                mock(MaterialBomEcnLogMapper.class));
        inject(service, MaterialBomLifecycleServiceImpl.class, "bomEngineService",
                mock(IMaterialBomEngineService.class));
        inject(service, MaterialBomLifecycleServiceImpl.class, "businessNumberService", numberService);
        inject(service, MaterialBomLifecycleServiceImpl.class, "materialInfoFiller",
                mock(MaterialInfoFiller.class));
        inject(service, MaterialBomLifecycleServiceImpl.class, "objectMapper",
                mock(tools.jackson.databind.ObjectMapper.class));

        MaterialBom source = new MaterialBom();
        source.setId(10L);
        source.setParentMaterialId(1L);
        source.setBomType("1");
        source.setBomVersion("V1.0");
        source.setBomStatus("1");
        source.setBaseQty(BigDecimal.ONE);
        when(bomMapper.selectById(10L)).thenReturn(source);
        when(bomMapper.insert(any(MaterialBom.class))).thenReturn(1);
        when(numberService.preview(eq("BOM"), any(Map.class))).thenReturn("B7179");
        when(bomMapper.selectMaxBomSerial("B")).thenReturn(7178L);
        when(numberService.generate(eq("BOM"), any(), anyLong())).thenReturn("B7179");
        return new Fixture(service, bomMapper, numberService);
    }

    private SysDictData unitDict(Long code)
    {
        SysDictData data = new SysDictData();
        data.setDictCode(code);
        data.setDictLabel("个");
        data.setDictType("erp_material_unit");
        data.setStatus("0");
        return data;
    }

    private static void inject(Object target, Class<?> declaringClass, String field, Object value)
    {
        try
        {
            Field f = declaringClass.getDeclaredField(field);
            f.setAccessible(true);
            f.set(target, value);
        }
        catch (ReflectiveOperationException e)
        {
            throw new IllegalStateException(e);
        }
    }
}
