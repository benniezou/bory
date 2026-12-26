package com.bory.eam.equipment.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.common.port.AssetArchivePort;
import com.bory.eam.equipment.domain.EamEquipment;
import com.bory.eam.equipment.domain.dto.AssetImportQuery;
import com.bory.eam.equipment.domain.vo.AssetImportCandidateVO;
import com.bory.eam.equipment.mapper.EamEquipmentMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * EAM-02：设备台账分类树筛选通过资产档案端口解析为 assetScope 传给 Mapper，
 * 台账/详情派生列由端口批量回填；引入候选校验与快照映射保持原口径。
 */
@ExtendWith(MockitoExtension.class)
class EamEquipmentPageCategoryScopeTest
{
    @Mock
    private EamEquipmentMapper equipmentMapper;

    @Mock
    private AssetArchivePort assetArchivePort;

    @InjectMocks
    private EamEquipmentServiceImpl service;

    @Test
    @SuppressWarnings("unchecked")
    void pagePassesCategoryTreeAssetScopeAndEnrichesDerivedFields()
    {
        EamEquipment query = new EamEquipment();
        query.setCategoryId(500L);
        query.setEquipCode("  A%B  ");
        when(assetArchivePort.findAssetIdsByCategoryTree(500L)).thenReturn(List.of(11L, 12L));
        EamEquipment matched = equipment(1L, 11L);
        EamEquipment missingDerived = equipment(2L, 99L);
        Page<EamEquipment> pageResult = new Page<>(1, 10);
        pageResult.setRecords(List.of(matched, missingDerived));
        when(equipmentMapper.selectEquipmentLedgerPage(any(IPage.class), any(EamEquipment.class),
                eq(List.of(11L, 12L)))).thenReturn(pageResult);

        Map<Long, AssetArchivePort.AssetDerived> derivedMap = new LinkedHashMap<>();
        AssetArchivePort.AssetDerived derived = new AssetArchivePort.AssetDerived();
        derived.setId(11L);
        derived.setCategoryId(501L);
        derived.setCategoryName("生产设备");
        derived.setUnit("台");
        derived.setOriginalValue(new BigDecimal("8800.00"));
        derivedMap.put(11L, derived);
        when(assetArchivePort.findAssetDerivedByIds(List.of(11L, 99L))).thenReturn(derivedMap);

        IPage<EamEquipment> result = service.selectEamEquipmentPage(new Page<>(1, 10), query);

        assertEquals(2, result.getRecords().size());
        assertEquals(501L, matched.getCategoryId());
        assertEquals("生产设备", matched.getCategoryName());
        assertEquals("台", matched.getUnit());
        assertEquals(new BigDecimal("8800.00"), matched.getAssetValue());
        assertNull(missingDerived.getCategoryName(), "端口未返回的资产不覆盖原值");
        assertNull(missingDerived.getAssetValue());
        ArgumentCaptor<EamEquipment> condCaptor = ArgumentCaptor.forClass(EamEquipment.class);
        verify(equipmentMapper).selectEquipmentLedgerPage(any(IPage.class), condCaptor.capture(),
                eq(List.of(11L, 12L)));
        assertEquals("A\\%B", condCaptor.getValue().getEquipCode(), "查询副本应转义 LIKE 通配符");
        assertNull(condCaptor.getValue().getCategoryId(), "分类ID不作为实体条件直传 Mapper");
        verify(assetArchivePort).findAssetDerivedByIds(List.of(11L, 99L));
    }

    @Test
    @SuppressWarnings("unchecked")
    void pagePassesEmptyScopeWhenCategoryHasNoAssets()
    {
        EamEquipment query = new EamEquipment();
        query.setCategoryId(500L);
        when(assetArchivePort.findAssetIdsByCategoryTree(500L)).thenReturn(List.of());
        Page<EamEquipment> pageResult = new Page<>(1, 10);
        pageResult.setRecords(List.of());
        when(equipmentMapper.selectEquipmentLedgerPage(any(IPage.class), any(EamEquipment.class),
                eq(List.of()))).thenReturn(pageResult);

        IPage<EamEquipment> result = service.selectEamEquipmentPage(new Page<>(1, 10), query);

        assertTrue(result.getRecords().isEmpty());
        verify(equipmentMapper).selectEquipmentLedgerPage(any(IPage.class), any(EamEquipment.class),
                eq(List.of()));
        verify(assetArchivePort, never()).findAssetDerivedByIds(any());
    }

    @Test
    @SuppressWarnings("unchecked")
    void pageWithoutCategoryPassesNullScope()
    {
        EamEquipment query = new EamEquipment();
        EamEquipment row = equipment(3L, 11L);
        Page<EamEquipment> pageResult = new Page<>(1, 10);
        pageResult.setRecords(List.of(row));
        when(equipmentMapper.selectEquipmentLedgerPage(any(IPage.class), any(EamEquipment.class),
                isNull())).thenReturn(pageResult);
        AssetArchivePort.AssetDerived derived = new AssetArchivePort.AssetDerived();
        derived.setId(11L);
        derived.setCategoryName("办公设备");
        when(assetArchivePort.findAssetDerivedByIds(List.of(11L))).thenReturn(Map.of(11L, derived));

        service.selectEamEquipmentPage(new Page<>(1, 10), query);

        assertEquals("办公设备", row.getCategoryName());
        verify(assetArchivePort, never()).findAssetIdsByCategoryTree(any());
        verify(equipmentMapper).selectEquipmentLedgerPage(any(IPage.class), any(EamEquipment.class),
                isNull());
    }

    @Test
    void importCandidatesValidatesCategoryAndMapsSnapshot()
    {
        AssetImportQuery query = new AssetImportQuery();
        query.setKeyword("注塑");
        query.setCategoryId(4L);
        AssetArchivePort.AssetCategoryRef category = new AssetArchivePort.AssetCategoryRef();
        category.setId(4L);
        category.setCategoryCode("B04");
        when(assetArchivePort.findCategoryById(4L)).thenReturn(category);
        AssetArchivePort.AssetSnapshot asset = new AssetArchivePort.AssetSnapshot();
        asset.setId(101L);
        asset.setAssetCode("ZC-001");
        asset.setAssetName("注塑机");
        asset.setCategoryId(4L);
        asset.setCategoryName("生产设备");
        asset.setSpecModel("X100");
        asset.setOriginalValue(new BigDecimal("12000"));
        asset.setCustodianName("李四");
        asset.setDeptName("生产部");
        asset.setAssetStatus("IN_USE");
        when(assetArchivePort.findEquipmentImportCandidates("注塑", 4L))
                .thenReturn(java.util.Arrays.asList(asset, null));

        List<AssetImportCandidateVO> result = service.selectImportCandidates(query);

        assertEquals(1, result.size());
        AssetImportCandidateVO vo = result.get(0);
        assertEquals(101L, vo.getAssetId());
        assertEquals("ZC-001", vo.getAssetCode());
        assertEquals("注塑机", vo.getAssetName());
        assertEquals(4L, vo.getCategoryId());
        assertEquals("生产设备", vo.getCategoryName());
        assertEquals("X100", vo.getSpecModel());
        assertEquals(new BigDecimal("12000"), vo.getOriginalValue());
        assertEquals("李四", vo.getCustodianName());
        assertEquals("生产部", vo.getDeptName());
        assertEquals("IN_USE", vo.getAssetStatus());
    }

    @Test
    void importCandidatesRejectsNonEquipmentOrMissingCategoryWithoutQuery()
    {
        AssetImportQuery query = new AssetImportQuery();
        query.setCategoryId(4L);
        AssetArchivePort.AssetCategoryRef categoryA = new AssetArchivePort.AssetCategoryRef();
        categoryA.setId(4L);
        categoryA.setCategoryCode("A01");
        when(assetArchivePort.findCategoryById(4L)).thenReturn(categoryA);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.selectImportCandidates(query));

        assertEquals("分类不存在或不属于设备门类(B)", ex.getMessage());
        verify(assetArchivePort, never()).findEquipmentImportCandidates(any(), any());

        when(assetArchivePort.findCategoryById(4L)).thenReturn(null);
        assertThrows(ServiceException.class, () -> service.selectImportCandidates(query));
    }

    @Test
    void importCandidatesNullQueryAndNullRowsAreSafe()
    {
        when(assetArchivePort.findEquipmentImportCandidates(isNull(), isNull())).thenReturn(null);

        assertTrue(service.selectImportCandidates(null).isEmpty());
        verifyNoInteractions(equipmentMapper);
    }

    @Test
    void syncAssetSnapshotFailsClearlyWhenCategoryMissing()
    {
        EamEquipment eq = new EamEquipment();
        eq.setId(9001L);
        eq.setAssetId(101L);
        AssetArchivePort.AssetSnapshot asset = new AssetArchivePort.AssetSnapshot();
        asset.setId(101L);
        asset.setCategoryId(500L);
        when(equipmentMapper.selectById(9001L)).thenReturn(eq);
        when(assetArchivePort.findAssetById(101L)).thenReturn(asset);
        when(assetArchivePort.findCategoryById(500L)).thenReturn(null);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.syncAssetSnapshot(9001L));

        assertEquals("关联资产分类不存在", ex.getMessage());
        verify(equipmentMapper, never()).updateById(any(EamEquipment.class));
    }

    private static EamEquipment equipment(Long id, Long assetId)
    {
        EamEquipment eq = new EamEquipment();
        eq.setId(id);
        eq.setAssetId(assetId);
        return eq;
    }
}
