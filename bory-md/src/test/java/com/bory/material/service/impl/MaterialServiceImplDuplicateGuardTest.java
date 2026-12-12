package com.bory.material.service.impl;

import java.lang.reflect.Field;
import java.util.List;
import java.util.Map;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.core.domain.entity.SysDictData;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.SecurityUtils;
import com.bory.material.domain.Material;
import com.bory.material.domain.vo.MaterialDuplicateGroupVO;
import com.bory.material.domain.vo.MaterialExcelVO;
import com.bory.material.mapper.MaterialBomItemMapper;
import com.bory.material.mapper.MaterialBomMapper;
import com.bory.material.mapper.MaterialBomSubstituteMapper;
import com.bory.material.mapper.MaterialDrawingMapper;
import com.bory.material.mapper.MaterialMapper;
import com.bory.material.service.MaterialInfoFiller;
import com.bory.system.mapper.SysDictDataMapper;
import com.bory.system.number.service.BusinessNumberService;
import com.bory.system.service.ISysDeleteLogService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;
import org.springframework.transaction.PlatformTransactionManager;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Q053 / BORY-12-0126 物料重复纠重：
 * 新增与三要素（名称+规格+基本单位）变更在写侧拦截疑似重复（口径对齐 BORY-12-0153 供应商名称查重），
 * 三要素未变的存量重复行改其他字段不被同组误拦；检测报告按组键聚合成员并填充单位名称；
 * 导入路径复用同一守卫，重复行计入失败明细。
 */
class MaterialServiceImplDuplicateGuardTest
{
    private MaterialMapper materialMapper;

    private BusinessNumberService businessNumberService;

    private MaterialInfoFiller materialInfoFiller;

    private SysDictDataMapper dictDataMapper;

    private MaterialServiceImpl service;

    @BeforeEach
    void setUp()
    {
        // LambdaQueryWrapper 的列名解析依赖表元数据，先注册实体（对齐供应商重名守卫测试惯例）
        TableInfoHelper.initTableInfo(
                new MapperBuilderAssistant(new MybatisConfiguration(), ""), Material.class);
        materialMapper = mock(MaterialMapper.class);
        businessNumberService = mock(BusinessNumberService.class);
        materialInfoFiller = mock(MaterialInfoFiller.class);
        dictDataMapper = mock(SysDictDataMapper.class);
        service = new MaterialServiceImpl();
        inject("materialMapper", materialMapper);
        inject("bomMapper", mock(MaterialBomMapper.class));
        inject("bomItemMapper", mock(MaterialBomItemMapper.class));
        inject("bomSubstituteMapper", mock(MaterialBomSubstituteMapper.class));
        inject("drawingMapper", mock(MaterialDrawingMapper.class));
        inject("businessNumberService", businessNumberService);
        inject("materialInfoFiller", materialInfoFiller);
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

    private Material material(Long id, String code, String name, String spec, Long unitId)
    {
        Material m = new Material();
        m.setId(id);
        m.setMaterialCode(code);
        m.setMaterialName(name);
        m.setSpecModel(spec);
        m.setBaseUnitId(unitId);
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

    // ---------- 写侧纠重：新增 ----------

    @Test
    void insertBlockedWhenSameNameSpecUnitExists()
    {
        when(materialMapper.selectOne(any()))
                .thenReturn(material(9L, "M20261201009", "轴承 6204", "20x47x14", 100L));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.insertMaterial(newForm("轴承 6204", "20x47x14")));
        assertTrue(ex.getMessage().contains("M20261201009"), ex.getMessage());
        assertTrue(ex.getMessage().contains("疑似重复"), ex.getMessage());
        // 拦截必须发生在发号之前，避免白占编码
        verify(businessNumberService, never()).generate(anyString(), any(), any());
        verify(materialMapper, never()).insert(any(Material.class));
    }

    @Test
    void insertAllowedWhenNoDuplicateTriple()
    {
        when(materialMapper.selectOne(any())).thenReturn(null);
        when(businessNumberService.generate(eq("MATERIAL"), any(), any())).thenReturn("M20261213001");
        when(materialMapper.insert(any(Material.class))).thenReturn(1);

        try (MockedStatic<SecurityUtils> mocked = mockStatic(SecurityUtils.class))
        {
            mocked.when(SecurityUtils::getUsername).thenReturn("tester");
            assertEquals(1, service.insertMaterial(newForm("轴承 6205", "25x52x15")));
        }
        verify(materialMapper).insert(any(Material.class));
    }

    // ---------- 写侧纠重：修改 ----------

    @Test
    void updateRenameIntoDuplicateGroupBlocked()
    {
        when(materialMapper.selectById(1L)).thenReturn(material(1L, "M001", "旧名称", "S1", 100L));
        when(materialMapper.selectOne(any()))
                .thenReturn(material(2L, "M002", "轴承 6204", "20x47x14", 100L));

        Material input = new Material();
        input.setId(1L);
        input.setMaterialName("轴承 6204");
        input.setSpecModel("20x47x14");
        ServiceException ex = assertThrows(ServiceException.class, () -> service.updateMaterial(input));
        assertTrue(ex.getMessage().contains("M002"), ex.getMessage());
        verify(materialMapper, never()).updateById(any(Material.class));
    }

    @Test
    void updateUnrelatedFieldOnExistingDuplicateRowNotBlocked()
    {
        // 存量重复组：id1 与 id2 三要素相同；本次只改备注，三要素未变，不得被同组误拦
        when(materialMapper.selectById(1L)).thenReturn(material(1L, "M001", "轴承 6204", "20x47x14", 100L));
        when(materialMapper.updateById(any(Material.class))).thenReturn(1);

        Material input = new Material();
        input.setId(1L);
        input.setRemark("治理中标记");
        try (MockedStatic<SecurityUtils> mocked = mockStatic(SecurityUtils.class))
        {
            mocked.when(SecurityUtils::getUsername).thenReturn("tester");
            assertEquals(1, service.updateMaterial(input));
        }
        verify(materialMapper, never()).selectOne(any());
    }

    @Test
    void updateSpecRefineEscapesDuplicate()
    {
        // 纠重动作之一：细化规格脱离重复组，守卫查询无命中即放行
        when(materialMapper.selectById(1L)).thenReturn(material(1L, "M001", "轴承 6204", null, 100L));
        when(materialMapper.selectOne(any())).thenReturn(null);
        when(materialMapper.updateById(any(Material.class))).thenReturn(1);

        Material input = new Material();
        input.setId(1L);
        input.setSpecModel("20x47x14");
        try (MockedStatic<SecurityUtils> mocked = mockStatic(SecurityUtils.class))
        {
            mocked.when(SecurityUtils::getUsername).thenReturn("tester");
            assertEquals(1, service.updateMaterial(input));
        }
        verify(materialMapper).selectOne(any());
    }

    // ---------- 检测报告 ----------

    @Test
    void duplicateReportAssemblesMembersByGroupKey()
    {
        Page<MaterialDuplicateGroupVO> page = new Page<>(1, 20);
        MaterialDuplicateGroupVO g1 = group("轴承 6204", "20x47x14", 100L, 2L);
        MaterialDuplicateGroupVO g2 = group("轴承 6204", "", 100L, 2L);
        when(materialMapper.selectDuplicateGroupPage(page, null)).thenReturn(List.of(g1, g2));
        when(materialMapper.selectDuplicateMembers(List.of("轴承 6204"))).thenReturn(List.of(
                material(1L, "M001", "轴承 6204", "20x47x14", 100L),
                material(2L, "M002", "轴承 6204", "20x47x14", 100L),
                material(3L, "M003", "轴承 6204", null, 100L),
                material(4L, "M004", "轴承 6204", "", 100L)));
        when(materialInfoFiller.loadUnitNames(any())).thenReturn(Map.of(100L, "个"));

        var result = service.selectDuplicateGroups(page, "  ");
        assertEquals(2, result.getRecords().size());
        assertEquals(List.of("M001", "M002"),
                g1.getMaterials().stream().map(Material::getMaterialCode).toList());
        assertEquals(List.of("M003", "M004"),
                g2.getMaterials().stream().map(Material::getMaterialCode).toList());
        assertEquals("个", g1.getBaseUnitName());
        assertEquals("个", g1.getMaterials().get(0).getBaseUnitName());
    }

    @Test
    void duplicateReportEmptyGroupsSkipsMemberQuery()
    {
        Page<MaterialDuplicateGroupVO> page = new Page<>(1, 20);
        when(materialMapper.selectDuplicateGroupPage(page, "不存在")).thenReturn(List.of());

        var result = service.selectDuplicateGroups(page, "不存在");
        assertTrue(result.getRecords().isEmpty());
        verify(materialMapper, never()).selectDuplicateMembers(any());
    }

    private MaterialDuplicateGroupVO group(String name, String spec, Long unitId, Long count)
    {
        MaterialDuplicateGroupVO vo = new MaterialDuplicateGroupVO();
        vo.setMaterialName(name);
        vo.setSpecModel(spec);
        vo.setBaseUnitId(unitId);
        vo.setDuplicateCount(count);
        return vo;
    }

    // ---------- 导入复用守卫 ----------

    @Test
    void importNewRowBlockedWhenDuplicateTripleExists()
    {
        when(materialMapper.selectList(any())).thenReturn(List.of());
        when(businessNumberService.generate(eq("MATERIAL"), any(), any())).thenReturn("M20261213001");
        when(materialMapper.insert(any(Material.class))).thenReturn(1);
        // 第一行查重放行并入库，第二行同三要素被守卫拦截
        when(materialMapper.selectOne(any()))
                .thenReturn(null)
                .thenReturn(material(9L, "M009", "轴承 6204", "20x47x14", 100L));

        MaterialExcelVO r1 = new MaterialExcelVO();
        r1.setMaterialName("轴承 6204");
        r1.setSpecModel("20x47x14");
        r1.setUnit("个");
        MaterialExcelVO r2 = new MaterialExcelVO();
        r2.setMaterialName("轴承 6204");
        r2.setSpecModel("20x47x14");
        r2.setUnit("个");

        String message;
        try (MockedStatic<SecurityUtils> mocked = mockStatic(SecurityUtils.class))
        {
            mocked.when(SecurityUtils::getUsername).thenReturn("tester");
            message = service.importMaterial(List.of(r1, r2), false);
        }
        assertTrue(message.contains("新增 1 条"), message);
        assertTrue(message.contains("失败 1 条"), message);
        assertTrue(message.contains("疑似重复"), message);
        ArgumentCaptor<Material> captor = ArgumentCaptor.forClass(Material.class);
        verify(materialMapper).insert(captor.capture());
        assertEquals("轴承 6204", captor.getValue().getMaterialName());
    }
}
