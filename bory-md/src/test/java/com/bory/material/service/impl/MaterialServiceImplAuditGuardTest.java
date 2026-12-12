package com.bory.material.service.impl;

import java.lang.reflect.Field;
import java.util.List;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.common.core.domain.entity.SysDictData;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.SecurityUtils;
import com.bory.material.domain.Material;
import com.bory.material.domain.MaterialAuditFlow;
import com.bory.material.mapper.MaterialAttrValueMapper;
import com.bory.material.mapper.MaterialAuditFlowMapper;
import com.bory.material.mapper.MaterialBomItemMapper;
import com.bory.material.mapper.MaterialBomMapper;
import com.bory.material.mapper.MaterialBomSubstituteMapper;
import com.bory.material.mapper.MaterialDrawingMapper;
import com.bory.material.mapper.MaterialMapper;
import com.bory.material.service.MaterialInfoFiller;
import com.bory.system.mapper.SysDictDataMapper;
import com.bory.system.number.service.BusinessNumberService;
import com.bory.system.service.ISysDeleteLogService;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;
import org.springframework.transaction.PlatformTransactionManager;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Q056 / BORY-12-0129 物料主档受控状态机（草稿→生效）：
 * 审核开关启用时新增落草稿并写流水，关闭时直接生效且不写流水；
 * 生效物料关键要素变更自动回落草稿申请复审（非关键变更不回落）；
 * 审核通过仅草稿可置位并条件更新防并发；草稿物料禁改业务状态；
 * 业务选择器恒过滤草稿。开关默认关闭，存量行为不破坏。
 */
class MaterialServiceImplAuditGuardTest
{
    private MaterialMapper materialMapper;

    private MaterialAuditFlowMapper auditFlowMapper;

    private BusinessNumberService businessNumberService;

    private SysDictDataMapper dictDataMapper;

    private MaterialServiceImpl service;

    @BeforeEach
    void setUp()
    {
        // LambdaQueryWrapper 的列名解析依赖表元数据（对齐 Q053 纠重守卫测试惯例）
        TableInfoHelper.initTableInfo(
                new MapperBuilderAssistant(new MybatisConfiguration(), ""), Material.class);
        materialMapper = mock(MaterialMapper.class);
        auditFlowMapper = mock(MaterialAuditFlowMapper.class);
        businessNumberService = mock(BusinessNumberService.class);
        dictDataMapper = mock(SysDictDataMapper.class);
        service = new MaterialServiceImpl();
        inject("materialMapper", materialMapper);
        inject("auditFlowMapper", auditFlowMapper);
        inject("bomMapper", mock(MaterialBomMapper.class));
        inject("bomItemMapper", mock(MaterialBomItemMapper.class));
        inject("bomSubstituteMapper", mock(MaterialBomSubstituteMapper.class));
        inject("drawingMapper", mock(MaterialDrawingMapper.class));
        inject("attrValueMapper", mock(MaterialAttrValueMapper.class));
        inject("businessNumberService", businessNumberService);
        inject("materialInfoFiller", mock(MaterialInfoFiller.class));
        inject("dictDataMapper", dictDataMapper);
        inject("deleteLogService", mock(ISysDeleteLogService.class));
        inject("materialReferenceGuards", List.of());
        inject("transactionManager", mock(PlatformTransactionManager.class));
        when(dictDataMapper.selectDictDataById(100L)).thenReturn(unitDict(100L, "个"));
        when(dictDataMapper.selectDictDataByType("erp_material_unit"))
                .thenReturn(List.of(unitDict(100L, "个")));
        when(dictDataMapper.selectDictDataByType("erp_material_category")).thenReturn(List.of());
    }

    private void inject(String field, Object value)
    {
        try
        {
            Field f = MaterialServiceImpl.class.getDeclaredField(field);
            f.setAccessible(true);
            f.set(service, value);
        }
        catch (ReflectiveOperationException e)
        {
            throw new IllegalStateException(e);
        }
    }

    private SysDictData unitDict(Long code, String label)
    {
        SysDictData data = new SysDictData();
        data.setDictCode(code);
        data.setDictLabel(label);
        data.setDictType("erp_material_unit");
        data.setStatus("0");
        return data;
    }

    private Material existing(Long id, String code, String name, String spec, String auditStatus)
    {
        Material m = new Material();
        m.setId(id);
        m.setMaterialCode(code);
        m.setMaterialName(name);
        m.setSpecModel(spec);
        m.setBaseUnitId(100L);
        m.setMaterialType("1");
        m.setCategoryId(0L);
        m.setAuditStatus(auditStatus);
        return m;
    }

    private Material newForm(String name, String spec)
    {
        Material form = new Material();
        form.setMaterialName(name);
        form.setSpecModel(spec);
        form.setBaseUnitId(100L);
        return form;
    }

    // ---------- 新增：开关开落草稿，开关关直接生效 ----------

    @Test
    void insertLandsDraftAndWritesFlowWhenAuditEnabled()
    {
        inject("auditEnabled", true);
        when(materialMapper.selectOne(any())).thenReturn(null);
        when(businessNumberService.generate(eq("MATERIAL"), any(), any())).thenReturn("M20261223001");
        when(materialMapper.insert(any(Material.class))).thenReturn(1);

        try (MockedStatic<SecurityUtils> mocked = mockStatic(SecurityUtils.class))
        {
            mocked.when(SecurityUtils::getUsername).thenReturn("tester");
            assertEquals(1, service.insertMaterial(newForm("轴承 6205", "25x52x15")));
        }

        ArgumentCaptor<Material> saved = ArgumentCaptor.forClass(Material.class);
        verify(materialMapper).insert(saved.capture());
        assertEquals("0", saved.getValue().getAuditStatus());
        ArgumentCaptor<MaterialAuditFlow> flow = ArgumentCaptor.forClass(MaterialAuditFlow.class);
        verify(auditFlowMapper).insert(flow.capture());
        assertEquals("1", flow.getValue().getActionType());
        assertNull(flow.getValue().getFromStatus());
        assertEquals("0", flow.getValue().getToStatus());
        assertEquals("tester", flow.getValue().getCreateBy());
    }

    @Test
    void insertStaysEffectiveWhenAuditDisabled()
    {
        // 开关默认关：新增直接生效（audit_status='1'），零流水，存量行为不破坏
        when(materialMapper.selectOne(any())).thenReturn(null);
        when(businessNumberService.generate(eq("MATERIAL"), any(), any())).thenReturn("M20261223002");
        when(materialMapper.insert(any(Material.class))).thenReturn(1);

        try (MockedStatic<SecurityUtils> mocked = mockStatic(SecurityUtils.class))
        {
            mocked.when(SecurityUtils::getUsername).thenReturn("tester");
            assertEquals(1, service.insertMaterial(newForm("轴承 6206", "30x62x16")));
        }
        ArgumentCaptor<Material> saved = ArgumentCaptor.forClass(Material.class);
        verify(materialMapper).insert(saved.capture());
        assertEquals("1", saved.getValue().getAuditStatus());
        verify(auditFlowMapper, never()).insert(any(MaterialAuditFlow.class));
    }

    // ---------- 变更：关键要素回落草稿，非关键保持生效 ----------

    @Test
    void updateKeyChangeOnEffectiveBackToDraftWhenAuditEnabled()
    {
        inject("auditEnabled", true);
        when(materialMapper.selectById(1L)).thenReturn(existing(1L, "M001", "旧名称", "S1", "1"));
        when(materialMapper.selectOne(any())).thenReturn(null);
        when(materialMapper.updateById(any(Material.class))).thenReturn(1);

        Material input = new Material();
        input.setId(1L);
        input.setMaterialName("新名称");
        try (MockedStatic<SecurityUtils> mocked = mockStatic(SecurityUtils.class))
        {
            mocked.when(SecurityUtils::getUsername).thenReturn("tester");
            assertEquals(1, service.updateMaterial(input));
        }
        ArgumentCaptor<Material> saved = ArgumentCaptor.forClass(Material.class);
        verify(materialMapper).updateById(saved.capture());
        assertEquals("0", saved.getValue().getAuditStatus());
        ArgumentCaptor<MaterialAuditFlow> flow = ArgumentCaptor.forClass(MaterialAuditFlow.class);
        verify(auditFlowMapper).insert(flow.capture());
        assertEquals("3", flow.getValue().getActionType());
        assertEquals("1", flow.getValue().getFromStatus());
        assertEquals("0", flow.getValue().getToStatus());
    }

    @Test
    void updateTypeChangeOnEffectiveBackToDraftWhenAuditEnabled()
    {
        inject("auditEnabled", true);
        when(materialMapper.selectById(1L)).thenReturn(existing(1L, "M001", "轴承", "S1", "1"));
        when(materialMapper.updateById(any(Material.class))).thenReturn(1);

        Material input = new Material();
        input.setId(1L);
        input.setMaterialType("3");
        try (MockedStatic<SecurityUtils> mocked = mockStatic(SecurityUtils.class))
        {
            mocked.when(SecurityUtils::getUsername).thenReturn("tester");
            assertEquals(1, service.updateMaterial(input));
        }
        ArgumentCaptor<Material> saved = ArgumentCaptor.forClass(Material.class);
        verify(materialMapper).updateById(saved.capture());
        assertEquals("0", saved.getValue().getAuditStatus());
        verify(auditFlowMapper).insert(any(MaterialAuditFlow.class));
    }

    @Test
    void updateNonKeyFieldKeepsEffectiveAndWritesNoFlow()
    {
        inject("auditEnabled", true);
        when(materialMapper.selectById(1L)).thenReturn(existing(1L, "M001", "轴承", "S1", "1"));
        when(materialMapper.updateById(any(Material.class))).thenReturn(1);

        Material input = new Material();
        input.setId(1L);
        input.setRemark("治理备注");
        try (MockedStatic<SecurityUtils> mocked = mockStatic(SecurityUtils.class))
        {
            mocked.when(SecurityUtils::getUsername).thenReturn("tester");
            assertEquals(1, service.updateMaterial(input));
        }
        ArgumentCaptor<Material> saved = ArgumentCaptor.forClass(Material.class);
        verify(materialMapper).updateById(saved.capture());
        // updateById 跳过 null：审核状态不回落，列保持已生效
        assertNull(saved.getValue().getAuditStatus());
        verify(auditFlowMapper, never()).insert(any(MaterialAuditFlow.class));
    }

    @Test
    void updateNeverTrustsClientAuditStatus()
    {
        // 开关关闭：前端传入的审核状态一律清空不入库，状态机只认服务端流转
        when(materialMapper.selectById(1L)).thenReturn(existing(1L, "M001", "旧名称", "S1", "1"));
        when(materialMapper.selectOne(any())).thenReturn(null);
        when(materialMapper.updateById(any(Material.class))).thenReturn(1);

        Material input = new Material();
        input.setId(1L);
        input.setMaterialName("新名称");
        input.setAuditStatus("0");
        try (MockedStatic<SecurityUtils> mocked = mockStatic(SecurityUtils.class))
        {
            mocked.when(SecurityUtils::getUsername).thenReturn("tester");
            assertEquals(1, service.updateMaterial(input));
        }
        ArgumentCaptor<Material> saved = ArgumentCaptor.forClass(Material.class);
        verify(materialMapper).updateById(saved.capture());
        assertNull(saved.getValue().getAuditStatus());
        verify(auditFlowMapper, never()).insert(any(MaterialAuditFlow.class));
    }

    // ---------- 审核通过：草稿→生效 ----------

    @Test
    void approveDraftSetsEffectiveAndWritesFlow()
    {
        when(materialMapper.selectById(1L)).thenReturn(existing(1L, "M001", "轴承", "S1", "0"));
        when(materialMapper.update(isNull(), any())).thenReturn(1);

        try (MockedStatic<SecurityUtils> mocked = mockStatic(SecurityUtils.class))
        {
            mocked.when(SecurityUtils::getUsername).thenReturn("tester");
            assertEquals(1, service.approveMaterial(1L, "资料齐全，通过"));
        }
        ArgumentCaptor<Wrapper<Material>> wrapper = ArgumentCaptor.forClass(Wrapper.class);
        verify(materialMapper).update(isNull(), wrapper.capture());
        String sql = wrapper.getValue().getSqlSegment();
        assertTrue(sql.contains("audit_status"), sql);
        ArgumentCaptor<MaterialAuditFlow> flow = ArgumentCaptor.forClass(MaterialAuditFlow.class);
        verify(auditFlowMapper).insert(flow.capture());
        assertEquals("2", flow.getValue().getActionType());
        assertEquals("0", flow.getValue().getFromStatus());
        assertEquals("1", flow.getValue().getToStatus());
        assertEquals("资料齐全，通过", flow.getValue().getOpinion());
    }

    @Test
    void approveEffectiveMaterialRejected()
    {
        when(materialMapper.selectById(1L)).thenReturn(existing(1L, "M001", "轴承", "S1", "1"));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.approveMaterial(1L, null));
        assertTrue(ex.getMessage().contains("仅草稿状态"), ex.getMessage());
        verify(materialMapper, never()).update(any(), any());
        verify(auditFlowMapper, never()).insert(any(MaterialAuditFlow.class));
    }

    @Test
    void approveConcurrentFlipThrows()
    {
        // 预检通过后被并发置位：条件更新 rows=0 必须报错而非静默写流水
        when(materialMapper.selectById(1L)).thenReturn(existing(1L, "M001", "轴承", "S1", "0"));
        when(materialMapper.update(isNull(), any())).thenReturn(0);
        try (MockedStatic<SecurityUtils> mocked = mockStatic(SecurityUtils.class))
        {
            mocked.when(SecurityUtils::getUsername).thenReturn("tester");
            ServiceException ex = assertThrows(ServiceException.class,
                    () -> service.approveMaterial(1L, null));
            assertTrue(ex.getMessage().contains("请刷新后重试"), ex.getMessage());
        }
        verify(auditFlowMapper, never()).insert(any(MaterialAuditFlow.class));
    }

    // ---------- 草稿禁改业务状态；生效不受影响 ----------

    @Test
    void changeStatusBlockedOnDraft()
    {
        when(materialMapper.selectById(1L)).thenReturn(existing(1L, "M001", "轴承", "S1", "0"));
        Material input = new Material();
        input.setId(1L);
        input.setStatus("1");
        ServiceException ex = assertThrows(ServiceException.class, () -> service.changeStatus(input));
        assertTrue(ex.getMessage().contains("请先完成物料审核"), ex.getMessage());
        verify(materialMapper, never()).updateById(any(Material.class));
    }

    @Test
    void changeStatusAllowedOnEffective()
    {
        when(materialMapper.selectById(1L)).thenReturn(existing(1L, "M001", "轴承", "S1", "1"));
        when(materialMapper.updateById(any(Material.class))).thenReturn(1);
        Material input = new Material();
        input.setId(1L);
        input.setStatus("1");
        try (MockedStatic<SecurityUtils> mocked = mockStatic(SecurityUtils.class))
        {
            mocked.when(SecurityUtils::getUsername).thenReturn("tester");
            assertEquals(1, service.changeStatus(input));
        }
    }

    // ---------- 业务选择器过滤草稿 ----------

    @Test
    @SuppressWarnings("unchecked")
    void optionsExcludeDraftMaterials()
    {
        when(materialMapper.selectList(any())).thenReturn(List.of());
        service.selectMaterialOptions(new Material());
        ArgumentCaptor<LambdaQueryWrapper<Material>> wrapper =
                ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(materialMapper).selectList(wrapper.capture());
        String sql = wrapper.getValue().getSqlSegment();
        assertTrue(sql.contains("audit_status"), sql);
        assertTrue(sql.contains("<>"), sql);
    }
}
