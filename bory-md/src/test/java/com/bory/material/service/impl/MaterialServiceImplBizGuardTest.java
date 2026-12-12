package com.bory.material.service.impl;

import java.lang.reflect.Field;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

import com.bory.common.core.domain.entity.SysDictData;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.SecurityUtils;
import com.bory.material.domain.Material;
import com.bory.material.mapper.MaterialAttrValueMapper;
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
import org.mockito.MockedStatic;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 物料主档业务引用守卫与基本单位校验：
 * 删除/单位变更必须经 MaterialReferenceGuard 注册表检查，单位必须来自字典 erp_material_unit。
 */
class MaterialServiceImplBizGuardTest
{
    private MaterialMapper materialMapper;

    private MaterialBomMapper bomMapper;

    private MaterialBomItemMapper bomItemMapper;

    private MaterialBomSubstituteMapper bomSubstituteMapper;

    private MaterialDrawingMapper drawingMapper;

    private MaterialAttrValueMapper attrValueMapper;

    private BusinessNumberService businessNumberService;

    private MaterialInfoFiller materialInfoFiller;

    private SysDictDataMapper dictDataMapper;

    private ISysDeleteLogService deleteLogService;

    private MaterialServiceImpl service;

    @BeforeEach
    void setUp()
    {
        materialMapper = mock(MaterialMapper.class);
        bomMapper = mock(MaterialBomMapper.class);
        bomItemMapper = mock(MaterialBomItemMapper.class);
        bomSubstituteMapper = mock(MaterialBomSubstituteMapper.class);
        drawingMapper = mock(MaterialDrawingMapper.class);
        attrValueMapper = mock(MaterialAttrValueMapper.class);
        businessNumberService = mock(BusinessNumberService.class);
        materialInfoFiller = mock(MaterialInfoFiller.class);
        dictDataMapper = mock(SysDictDataMapper.class);
        deleteLogService = mock(ISysDeleteLogService.class);
        service = new MaterialServiceImpl();
        inject("materialMapper", materialMapper);
        inject("bomMapper", bomMapper);
        inject("bomItemMapper", bomItemMapper);
        inject("bomSubstituteMapper", bomSubstituteMapper);
        inject("drawingMapper", drawingMapper);
        inject("attrValueMapper", attrValueMapper);
        inject("businessNumberService", businessNumberService);
        inject("materialInfoFiller", materialInfoFiller);
        inject("dictDataMapper", dictDataMapper);
        inject("deleteLogService", deleteLogService);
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

    private void zeroBomReferences()
    {
        when(bomMapper.selectCount(any())).thenReturn(0L);
        when(bomItemMapper.selectCount(any())).thenReturn(0L);
        when(bomSubstituteMapper.selectCount(any())).thenReturn(0L);
    }

    private SysDictData unitDict()
    {
        SysDictData dictData = new SysDictData();
        dictData.setDictCode(100L);
        dictData.setDictType("erp_material_unit");
        dictData.setStatus("0");
        return dictData;
    }

    @Test
    void deleteBlockedByBusinessGuard()
    {
        zeroBomReferences();
        inject("materialReferenceGuards", List.<com.bory.material.service.MaterialReferenceGuard>of(
                ids -> "存在非零库存余额"));

        ServiceException ex = assertThrows(ServiceException.class, () -> service.deleteMaterialByIds(new Long[]{1L}));
        assertTrue(ex.getMessage().contains("禁止删除"));
        assertTrue(ex.getMessage().contains("存在非零库存余额"));
        verify(materialMapper, never()).deleteByIds(any());
    }

    @Test
    void deleteAllowedWhenNoGuards()
    {
        zeroBomReferences();
        inject("materialReferenceGuards", List.of());
        when(materialMapper.selectBatchIds(any())).thenReturn(List.of());
        when(materialMapper.deleteByIds(any())).thenReturn(1);

        assertEquals(1, service.deleteMaterialByIds(new Long[]{1L}));
        verify(drawingMapper).delete(any());
        // Q054：扩展属性取值随物料一并逻辑删除，不留悬挂行
        verify(attrValueMapper).delete(any());
    }

    @Test
    void updateUnitChangeBlockedByBusinessGuard()
    {
        Material existing = new Material();
        existing.setId(1L);
        existing.setBaseUnitId(100L);
        when(materialMapper.selectById(1L)).thenReturn(existing);
        SysDictData dictData = unitDict();
        dictData.setDictCode(200L);
        when(dictDataMapper.selectDictDataById(200L)).thenReturn(dictData);
        inject("materialReferenceGuards", List.<com.bory.material.service.MaterialReferenceGuard>of(
                ids -> "存在未完结采购订单"));

        Material input = new Material();
        input.setId(1L);
        input.setBaseUnitId(200L);
        ServiceException ex = assertThrows(ServiceException.class, () -> service.updateMaterial(input));
        assertTrue(ex.getMessage().contains("禁止变更基本单位"));
        verify(materialMapper, never()).updateById(any(Material.class));
    }

    @Test
    void updateUnitUnchangedSkipsGuard()
    {
        Material existing = new Material();
        existing.setId(1L);
        existing.setBaseUnitId(100L);
        when(materialMapper.selectById(1L)).thenReturn(existing);
        when(dictDataMapper.selectDictDataById(100L)).thenReturn(unitDict());
        AtomicBoolean guardCalled = new AtomicBoolean(false);
        inject("materialReferenceGuards", List.<com.bory.material.service.MaterialReferenceGuard>of(
                ids -> {
                    guardCalled.set(true);
                    return "存在非零库存余额";
                }));
        when(materialMapper.updateById(any(Material.class))).thenReturn(1);

        Material input = new Material();
        input.setId(1L);
        input.setBaseUnitId(100L);
        try (MockedStatic<SecurityUtils> mocked = mockStatic(SecurityUtils.class))
        {
            mocked.when(SecurityUtils::getUsername).thenReturn("tester");
            assertEquals(1, service.updateMaterial(input));
        }
        assertFalse(guardCalled.get());
    }

    @Test
    void updateUnitOutsideDictionaryRejected()
    {
        Material existing = new Material();
        existing.setId(1L);
        existing.setBaseUnitId(100L);
        when(materialMapper.selectById(1L)).thenReturn(existing);
        when(dictDataMapper.selectDictDataById(999L)).thenReturn(null);
        inject("materialReferenceGuards", List.of());

        Material input = new Material();
        input.setId(1L);
        input.setBaseUnitId(999L);
        ServiceException ex = assertThrows(ServiceException.class, () -> service.updateMaterial(input));
        assertTrue(ex.getMessage().contains("基本计量单位不合法"));
        verify(materialMapper, never()).updateById(any(Material.class));
    }

    @Test
    void insertUnitOutsideDictionaryRejectedBeforeNumberGenerated()
    {
        when(dictDataMapper.selectDictDataById(999L)).thenReturn(null);

        Material input = new Material();
        input.setMaterialName("测试物料");
        input.setBaseUnitId(999L);
        ServiceException ex = assertThrows(ServiceException.class, () -> service.insertMaterial(input));
        assertTrue(ex.getMessage().contains("基本计量单位不合法"));
        verify(businessNumberService, never()).generate(anyString(), any(), any());
        verify(materialMapper, never()).insert(any(Material.class));
    }
}
