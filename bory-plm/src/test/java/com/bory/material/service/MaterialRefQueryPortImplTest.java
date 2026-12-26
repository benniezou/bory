package com.bory.material.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.lang.reflect.Field;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.bory.common.port.MaterialRefQueryPort.BomRef;
import com.bory.common.port.MaterialRefQueryPort.MaterialRef;
import com.bory.material.domain.Material;
import com.bory.material.domain.MaterialBom;
import com.bory.material.mapper.MaterialBomMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * 物料只读端口适配测试：空集合短路、快照字段映射与未命中返回 null。
 */
class MaterialRefQueryPortImplTest
{
    private MaterialInfoFiller materialInfoFiller;

    private MaterialBomMapper materialBomMapper;

    private MaterialRefQueryPortImpl port;

    @BeforeEach
    void setUp()
    {
        materialInfoFiller = mock(MaterialInfoFiller.class);
        materialBomMapper = mock(MaterialBomMapper.class);
        port = new MaterialRefQueryPortImpl();
        inject("materialInfoFiller", materialInfoFiller);
        inject("materialBomMapper", materialBomMapper);
    }

    private void inject(String field, Object value)
    {
        try
        {
            Field f = MaterialRefQueryPortImpl.class.getDeclaredField(field);
            f.setAccessible(true);
            f.set(port, value);
        }
        catch (ReflectiveOperationException e)
        {
            throw new IllegalStateException(e);
        }
    }

    @Test
    void findByIdsReturnsEmptyWithoutQueryingOnNullOrEmptyInput()
    {
        assertTrue(port.findByIds(null).isEmpty());
        assertTrue(port.findByIds(List.of()).isEmpty());
        verifyNoInteractions(materialInfoFiller);
    }

    @Test
    void findByIdsMapsMaterialSnapshotFieldByField()
    {
        Material material = new Material();
        material.setId(101L);
        material.setMaterialCode("M-001");
        material.setMaterialName("轴承 6204");
        material.setStatus("0");
        material.setSpecModel("20x47x14");
        material.setBaseUnitId(9001L);
        Map<Long, Material> loaded = new LinkedHashMap<>();
        loaded.put(101L, material);
        when(materialInfoFiller.loadMaterials(anyCollection())).thenReturn(loaded);

        Map<Long, MaterialRef> result = port.findByIds(List.of(101L, 202L));

        assertEquals(1, result.size());
        MaterialRef ref = result.get(101L);
        assertEquals(101L, ref.getId());
        assertEquals("M-001", ref.getMaterialCode());
        assertEquals("轴承 6204", ref.getMaterialName());
        assertEquals("0", ref.getStatus());
        assertEquals("20x47x14", ref.getSpecModel());
        assertEquals(9001L, ref.getBaseUnitId());
        verify(materialInfoFiller).loadMaterials(List.of(101L, 202L));
    }

    @Test
    void findByIdsReturnsEmptyWhenFillerReturnsNullOrEmpty()
    {
        when(materialInfoFiller.loadMaterials(anyCollection())).thenReturn(null);
        assertTrue(port.findByIds(List.of(1L)).isEmpty());

        when(materialInfoFiller.loadMaterials(anyCollection())).thenReturn(Map.of());
        assertTrue(port.findByIds(List.of(2L)).isEmpty());
    }

    @Test
    void findByIdReturnsNullForNullOrMissingId()
    {
        assertNull(port.findById(null));
        verifyNoInteractions(materialInfoFiller);

        when(materialInfoFiller.loadMaterials(List.of(404L))).thenReturn(Map.of());
        assertNull(port.findById(404L));
    }

    @Test
    void findByIdReturnsMappedRefForExistingId()
    {
        Material material = new Material();
        material.setId(7L);
        material.setMaterialCode("M-007");
        material.setMaterialName("壳体");
        material.setStatus("1");
        material.setSpecModel("HT200");
        material.setBaseUnitId(3L);
        when(materialInfoFiller.loadMaterials(List.of(7L))).thenReturn(Map.of(7L, material));

        MaterialRef ref = port.findById(7L);

        assertEquals(7L, ref.getId());
        assertEquals("M-007", ref.getMaterialCode());
        assertEquals("壳体", ref.getMaterialName());
        assertEquals("1", ref.getStatus());
        assertEquals("HT200", ref.getSpecModel());
        assertEquals(3L, ref.getBaseUnitId());
    }

    @Test
    void findBomByIdReturnsNullForNullOrMissingBom()
    {
        assertNull(port.findBomById(null));
        verifyNoInteractions(materialBomMapper);

        when(materialBomMapper.selectById(88L)).thenReturn(null);
        assertNull(port.findBomById(88L));
    }

    @Test
    void findBomByIdMapsBomRef()
    {
        MaterialBom bom = new MaterialBom();
        bom.setId(55L);
        bom.setParentMaterialId(101L);
        bom.setBomNo("BOM-2026-001");
        when(materialBomMapper.selectById(55L)).thenReturn(bom);

        BomRef ref = port.findBomById(55L);

        assertEquals(55L, ref.getId());
        assertEquals(101L, ref.getParentMaterialId());
        assertEquals("BOM-2026-001", ref.getBomNo());
    }

    @Test
    void findUnitNamesDelegatesToFillerAndReturnsEmptyOnNull()
    {
        Map<Long, String> names = Map.of(9001L, "个");
        when(materialInfoFiller.loadUnitNames(List.of(9001L))).thenReturn(names);
        assertSame(names, port.findUnitNames(List.of(9001L)));

        when(materialInfoFiller.loadUnitNames(anyCollection())).thenReturn(null);
        assertTrue(port.findUnitNames(List.of(9002L)).isEmpty());
    }

    @Test
    void findUnitNamesReturnsEmptyWithoutQueryingOnNullOrEmptyInput()
    {
        assertTrue(port.findUnitNames(null).isEmpty());
        assertTrue(port.findUnitNames(List.of()).isEmpty());
        verifyNoInteractions(materialInfoFiller);
    }
}
