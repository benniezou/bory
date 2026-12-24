package com.bory.material.service.impl;

import java.lang.reflect.Field;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import com.bory.common.exception.ServiceException;
import com.bory.material.domain.Material;
import com.bory.material.domain.MaterialBom;
import com.bory.material.domain.MaterialBomEcnLog;
import com.bory.material.domain.MaterialBomItem;
import com.bory.material.domain.MaterialBomSubstitute;
import com.bory.material.mapper.MaterialBomEcnLogMapper;
import com.bory.material.mapper.MaterialBomItemMapper;
import com.bory.material.mapper.MaterialBomMapper;
import com.bory.material.mapper.MaterialBomSubstituteMapper;
import com.bory.material.service.IMaterialBomEngineService;
import com.bory.material.service.MaterialInfoFiller;
import com.bory.system.number.service.BusinessNumberService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * BOM 明细保存前的物料校验：子件与替代料必须存在、正常态、单位可解析；
 * 校验失败不得触达删除旧明细的破坏性操作。
 */
class MaterialBomItemValidationTest
{
    private static final Long BOM_ID = 9L;

    private MaterialBomMapper bomMapper;

    private MaterialBomItemMapper bomItemMapper;

    private MaterialBomSubstituteMapper bomSubstituteMapper;

    private MaterialInfoFiller materialInfoFiller;

    private MaterialBomLifecycleServiceImpl service;

    @BeforeEach
    void setUp()
    {
        bomMapper = mock(MaterialBomMapper.class);
        bomItemMapper = mock(MaterialBomItemMapper.class);
        bomSubstituteMapper = mock(MaterialBomSubstituteMapper.class);
        materialInfoFiller = mock(MaterialInfoFiller.class);
        service = new MaterialBomLifecycleServiceImpl();
        inject("bomMapper", bomMapper);
        inject("bomItemMapper", bomItemMapper);
        inject("bomSubstituteMapper", bomSubstituteMapper);
        inject("bomEcnLogMapper", mock(MaterialBomEcnLogMapper.class));
        inject("bomEngineService", mock(IMaterialBomEngineService.class));
        inject("businessNumberService", mock(BusinessNumberService.class));
        inject("objectMapper", mock(ObjectMapper.class));
        inject("materialInfoFiller", materialInfoFiller);

        MaterialBom bom = new MaterialBom();
        bom.setId(BOM_ID);
        bom.setBomStatus("0");
        when(bomMapper.selectById(BOM_ID)).thenReturn(bom);
    }

    private void inject(String field, Object value)
    {
        try
        {
            Field f = MaterialBomLifecycleServiceImpl.class.getDeclaredField(field);
            f.setAccessible(true);
            f.set(service, value);
        }
        catch (ReflectiveOperationException e)
        {
            throw new IllegalStateException(e);
        }
    }

    private MaterialBomItem item(Long childMaterialId, Long unitId)
    {
        MaterialBomItem item = new MaterialBomItem();
        item.setChildMaterialId(childMaterialId);
        item.setUnitId(unitId);
        item.setNumeratorQty(BigDecimal.ONE);
        item.setDenominatorQty(BigDecimal.ONE);
        return item;
    }

    private Material material(Long id, String code, String status, Long baseUnitId)
    {
        Material material = new Material();
        material.setId(id);
        material.setMaterialCode(code);
        material.setStatus(status);
        material.setBaseUnitId(baseUnitId);
        return material;
    }

    @Test
    void childMissingBlockedBeforeDestructiveDelete()
    {
        when(materialInfoFiller.loadMaterials(any())).thenReturn(Map.of());
        when(materialInfoFiller.loadUnitNames(any())).thenReturn(Map.of());

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.saveBomItemsControlled(BOM_ID, List.of(item(300L, 200L)), "tester"));
        assertTrue(ex.getMessage().contains("子件物料不存在或已删除"));
        verify(bomItemMapper, never()).delete(any());
        verify(bomItemMapper, never()).insert(any(MaterialBomItem.class));
    }

    @Test
    void childDisabledBlocked()
    {
        when(materialInfoFiller.loadMaterials(any()))
                .thenReturn(Map.of(300L, material(300L, "M-300", "1", 100L)));
        when(materialInfoFiller.loadUnitNames(any())).thenReturn(Map.of(100L, "件", 200L, "件"));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.saveBomItemsControlled(BOM_ID, List.of(item(300L, 200L)), "tester"));
        assertTrue(ex.getMessage().contains("已停用或淘汰"));
        verify(bomItemMapper, never()).delete(any());
    }

    @Test
    void childBaseUnitMissingBlocked()
    {
        when(materialInfoFiller.loadMaterials(any()))
                .thenReturn(Map.of(300L, material(300L, "M-300", "0", 100L)));
        when(materialInfoFiller.loadUnitNames(any())).thenReturn(Map.of(200L, "件"));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.saveBomItemsControlled(BOM_ID, List.of(item(300L, 200L)), "tester"));
        assertTrue(ex.getMessage().contains("计量单位缺失或已停用"));
    }

    @Test
    void substituteMissingBlocked()
    {
        MaterialBomItem item = item(300L, 200L);
        MaterialBomSubstitute substitute = new MaterialBomSubstitute();
        substitute.setSubMaterialId(400L);
        item.setSubstitutes(new ArrayList<>(List.of(substitute)));
        when(materialInfoFiller.loadMaterials(any()))
                .thenReturn(Map.of(300L, material(300L, "M-300", "0", 100L)));
        when(materialInfoFiller.loadUnitNames(any())).thenReturn(Map.of(100L, "件", 200L, "件"));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.saveBomItemsControlled(BOM_ID, List.of(item), "tester"));
        assertTrue(ex.getMessage().contains("第 1 行替代料物料不存在或已删除"));
        verify(bomItemMapper, never()).delete(any());
    }

    @Test
    void validItemsSaved()
    {
        when(materialInfoFiller.loadMaterials(any()))
                .thenReturn(Map.of(300L, material(300L, "M-300", "0", 100L)));
        when(materialInfoFiller.loadUnitNames(any())).thenReturn(Map.of(100L, "件", 200L, "件"));
        when(bomItemMapper.selectList(any())).thenReturn(List.of());
        when(bomItemMapper.insert(any(MaterialBomItem.class))).thenReturn(1);

        assertDoesNotThrow(() -> service.saveBomItemsControlled(BOM_ID, List.of(item(300L, 200L)), "tester"));
        verify(bomItemMapper).delete(any());
        verify(bomItemMapper, times(1)).insert(any(MaterialBomItem.class));
        verify(bomSubstituteMapper, never()).delete(any());
    }
}
