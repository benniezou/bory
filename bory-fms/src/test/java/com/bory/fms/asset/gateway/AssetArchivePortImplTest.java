package com.bory.fms.asset.gateway;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.Date;
import java.util.List;
import java.util.Map;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.common.port.AssetArchivePort.AssetCategoryRef;
import com.bory.common.port.AssetArchivePort.AssetDerived;
import com.bory.common.port.AssetArchivePort.AssetSnapshot;
import com.bory.fms.asset.domain.AssetCategory;
import com.bory.fms.asset.domain.AssetInfo;
import com.bory.fms.asset.mapper.AssetCategoryMapper;
import com.bory.fms.asset.mapper.AssetInfoMapper;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * EAM-02：FMS 资产档案端口适配，保持原 Mapper 查询/逻辑删除/稀疏更新语义。
 */
@ExtendWith(MockitoExtension.class)
class AssetArchivePortImplTest
{
    @Mock
    private AssetInfoMapper assetInfoMapper;

    @Mock
    private AssetCategoryMapper assetCategoryMapper;

    @InjectMocks
    private AssetArchivePortImpl port;

    @BeforeAll
    static void initTableInfo()
    {
        MybatisConfiguration configuration = new MybatisConfiguration();
        if (TableInfoHelper.getTableInfo(AssetInfo.class) == null)
        {
            MapperBuilderAssistant assetAssistant = new MapperBuilderAssistant(configuration, "");
            assetAssistant.setCurrentNamespace(AssetInfoMapper.class.getName());
            TableInfoHelper.initTableInfo(assetAssistant, AssetInfo.class);
        }
        if (TableInfoHelper.getTableInfo(AssetCategory.class) == null)
        {
            MapperBuilderAssistant categoryAssistant = new MapperBuilderAssistant(configuration, "");
            categoryAssistant.setCurrentNamespace(AssetCategoryMapper.class.getName());
            TableInfoHelper.initTableInfo(categoryAssistant, AssetCategory.class);
        }
    }

    @Test
    void nullAndEmptyInputsReturnEmptyWithoutQuerying()
    {
        assertNull(port.findAssetById(null));
        assertNull(port.lockAssetById(null));
        assertTrue(port.findAssetDerivedByIds(null).isEmpty());
        assertTrue(port.findAssetDerivedByIds(List.of()).isEmpty());
        assertTrue(port.findAssetDerivedByIds(Arrays.asList((Long) null, null)).isEmpty());
        assertNull(port.findCategoryById(null));
        assertTrue(port.findAssetIdsByCategoryTree(null).isEmpty());
        assertEquals(0, port.updateAssetStatus(null, "REPAIRING", "op", "操作员", new Date()));
        verifyNoInteractions(assetInfoMapper, assetCategoryMapper);
    }

    @Test
    void findAssetByIdReadsAliveAssetAndMapsSnapshotFields()
    {
        AssetInfo asset = fullAsset();
        when(assetInfoMapper.selectById(101L)).thenReturn(asset);
        when(assetInfoMapper.selectById(404L)).thenReturn(null);

        AssetSnapshot snapshot = port.findAssetById(101L);

        assertEquals(101L, snapshot.getId());
        assertEquals("ZC-001", snapshot.getAssetCode());
        assertEquals("注塑机", snapshot.getAssetName());
        assertEquals("注塑机-别名", snapshot.getAliasName());
        assertEquals("FIXED", snapshot.getAssetCategory());
        assertEquals(500L, snapshot.getCategoryId());
        assertEquals("B0401", snapshot.getCategoryCode());
        assertEquals("生产设备", snapshot.getCategoryName());
        assertEquals("X100", snapshot.getSpecModel());
        assertEquals("SN-001", snapshot.getSerialNo());
        assertEquals("NP-001", snapshot.getNameplateNo());
        assertEquals("BORY", snapshot.getBrand());
        assertEquals("BORY制造", snapshot.getManufacturer());
        assertEquals("代理A", snapshot.getAgent());
        assertEquals("台", snapshot.getUnit());
        assertEquals(LocalDate.of(2025, 1, 2), snapshot.getPurchaseDate());
        assertEquals(LocalDate.of(2025, 1, 10), snapshot.getEnableDate());
        assertEquals("PURCHASE", snapshot.getAcquisitionType());
        assertEquals("VAT", snapshot.getTaxType());
        assertEquals(new BigDecimal("12000.50"), snapshot.getOriginalValue());
        assertEquals(new BigDecimal("0.05"), snapshot.getResidualRate());
        assertEquals(new BigDecimal("600.03"), snapshot.getResidualValue());
        assertEquals(new BigDecimal("1000.00"), snapshot.getAccumulatedDepreciation());
        assertEquals(new BigDecimal("11000.50"), snapshot.getNetValue());
        assertEquals(120, snapshot.getUsefulLifeMonths());
        assertEquals("STRAIGHT_LINE", snapshot.getDepreciationMethod());
        assertEquals("NEXT_MONTH", snapshot.getDepreciationStartRule());
        assertEquals(LocalDate.of(2025, 2, 1), snapshot.getDepreciationStartDate());
        assertEquals(LocalDate.of(2035, 2, 1), snapshot.getDepreciationExpireDate());
        assertEquals(Boolean.FALSE, snapshot.getDepreciationExpired());
        assertEquals(10L, snapshot.getDeptId());
        assertEquals("生产部", snapshot.getDeptName());
        assertEquals(20L, snapshot.getCustodianId());
        assertEquals("李四", snapshot.getCustodianName());
        assertEquals("王五", snapshot.getResponsiblePerson());
        assertEquals(30L, snapshot.getSiteId());
        assertEquals("一号厂房", snapshot.getSiteName());
        assertEquals("IN_USE", snapshot.getAssetStatus());
        assertEquals("A", snapshot.getMgmtCategory());
        assertEquals(1, snapshot.getIntroduceStatus());
        assertEquals("张三", snapshot.getUpdateByName());
        assertEquals("0", snapshot.getDelFlag());
        assertEquals("admin", snapshot.getCreateBy());
        assertEquals(Long.valueOf(1000L), snapshot.getGmtCreate().getTime());
        assertEquals("editor", snapshot.getUpdateBy());
        assertEquals(Long.valueOf(2000L), snapshot.getGmtModified().getTime());
        assertEquals("备注", snapshot.getRemark());
        verify(assetInfoMapper).selectById(101L);

        assertNull(port.findAssetById(404L));
    }

    @Test
    void lockAssetByIdKeepsDeletedRowForCallerCheck()
    {
        AssetInfo deleted = fullAsset();
        deleted.setDelFlag("2");
        deleted.setAssetStatus("SCRAPPED");
        when(assetInfoMapper.selectByIdForUpdate(101L)).thenReturn(deleted);

        AssetSnapshot snapshot = port.lockAssetById(101L);

        assertEquals("2", snapshot.getDelFlag());
        assertEquals("SCRAPPED", snapshot.getAssetStatus());
        verify(assetInfoMapper).selectByIdForUpdate(101L);
        verify(assetInfoMapper, never()).selectById(any());
    }

    @Test
    void findCategoryByIdMapsAliveCategoryOnly()
    {
        AssetCategory category = category(500L, 100L, "B04", "生产设备", "/100/500/", 0);
        when(assetCategoryMapper.selectById(500L)).thenReturn(category);
        when(assetCategoryMapper.selectById(404L)).thenReturn(null);

        AssetCategoryRef ref = port.findCategoryById(500L);

        assertEquals(500L, ref.getId());
        assertEquals(100L, ref.getParentId());
        assertEquals("B04", ref.getCategoryCode());
        assertEquals("生产设备", ref.getCategoryName());
        assertEquals("/100/500/", ref.getCategoryPath());
        assertEquals(0, ref.getIsLeaf());
        assertNull(port.findCategoryById(404L));
    }

    @Test
    void findAssetDerivedByIdsQueriesOnlyMinimalColumnsAndDropsDeleted()
    {
        AssetInfo row1 = new AssetInfo();
        row1.setId(1L);
        row1.setCategoryId(10L);
        row1.setCategoryName("办公设备");
        row1.setUnit("台");
        row1.setOriginalValue(new BigDecimal("5000"));
        AssetInfo row2 = new AssetInfo();
        row2.setId(2L);
        row2.setCategoryId(20L);
        row2.setCategoryName("生产设备");
        row2.setUnit("套");
        row2.setOriginalValue(new BigDecimal("8000"));
        when(assetInfoMapper.selectList(any())).thenReturn(List.of(row1, row2));

        Map<Long, AssetDerived> derived = port.findAssetDerivedByIds(Arrays.asList(1L, 1L, null, 2L));

        assertEquals(2, derived.size());
        assertEquals(10L, derived.get(1L).getCategoryId());
        assertEquals("办公设备", derived.get(1L).getCategoryName());
        assertEquals("台", derived.get(1L).getUnit());
        assertEquals(new BigDecimal("5000"), derived.get(1L).getOriginalValue());
        assertEquals("生产设备", derived.get(2L).getCategoryName());
        @SuppressWarnings("unchecked")
        ArgumentCaptor<Wrapper<AssetInfo>> captor = ArgumentCaptor.forClass(Wrapper.class);
        verify(assetInfoMapper).selectList(captor.capture());
        LambdaQueryWrapper<AssetInfo> wrapper = (LambdaQueryWrapper<AssetInfo>) captor.getValue();
        String select = wrapper.getSqlSelect();
        assertTrue(select.contains("id"));
        assertTrue(select.contains("category_id"));
        assertTrue(select.contains("category_name"));
        assertTrue(select.contains("unit"));
        assertTrue(select.contains("original_value"));
        assertFalse(select.contains("asset_name"), "派生投影不应拉整行: " + select);
        assertTrue(wrapper.getSqlSegment().contains("id IN"));
        assertTrue(wrapper.getParamNameValuePairs().values().containsAll(List.of(1L, 2L)));
    }

    @Test
    void categoryTreeLeafQueriesAssetsOfSelfOnly()
    {
        when(assetCategoryMapper.selectById(500L)).thenReturn(category(500L, 100L, "B0401", "生产设备", "/100/500/", 1));
        AssetInfo a1 = new AssetInfo();
        a1.setId(9001L);
        AssetInfo a2 = new AssetInfo();
        a2.setId(9002L);
        when(assetInfoMapper.selectList(any())).thenReturn(List.of(a1, a2));

        List<Long> ids = port.findAssetIdsByCategoryTree(500L);

        assertEquals(List.of(9001L, 9002L), ids);
        verify(assetCategoryMapper, never()).selectList(any());
        @SuppressWarnings("unchecked")
        ArgumentCaptor<Wrapper<AssetInfo>> captor = ArgumentCaptor.forClass(Wrapper.class);
        verify(assetInfoMapper).selectList(captor.capture());
        LambdaQueryWrapper<AssetInfo> wrapper = (LambdaQueryWrapper<AssetInfo>) captor.getValue();
        assertTrue(wrapper.getSqlSegment().contains("category_id IN"));
        assertTrue(wrapper.getParamNameValuePairs().values().contains(500L));
        assertFalse(wrapper.getParamNameValuePairs().values().contains(501L));
    }

    @Test
    void categoryTreeNonLeafExpandsByCategoryPath()
    {
        when(assetCategoryMapper.selectById(100L)).thenReturn(category(100L, null, "B", "设备", "/100/", 0));
        AssetCategory c1 = category(100L, null, "B", "设备", "/100/", 0);
        AssetCategory c2 = category(101L, 100L, "B04", "生产设备", "/100/101/", 1);
        when(assetCategoryMapper.selectList(any())).thenReturn(List.of(c1, c2));
        AssetInfo a1 = new AssetInfo();
        a1.setId(9001L);
        when(assetInfoMapper.selectList(any())).thenReturn(List.of(a1));

        List<Long> ids = port.findAssetIdsByCategoryTree(100L);

        assertEquals(List.of(9001L), ids);
        @SuppressWarnings("unchecked")
        ArgumentCaptor<Wrapper<AssetCategory>> catCaptor = ArgumentCaptor.forClass(Wrapper.class);
        verify(assetCategoryMapper).selectList(catCaptor.capture());
        LambdaQueryWrapper<AssetCategory> catWrapper = (LambdaQueryWrapper<AssetCategory>) catCaptor.getValue();
        assertTrue(catWrapper.getSqlSegment().contains("category_path LIKE"));
        assertTrue(catWrapper.getParamNameValuePairs().values().stream()
                .anyMatch(v -> "/100/%".equals(v)), "非末级应按 category_path 前缀展开");
        @SuppressWarnings("unchecked")
        ArgumentCaptor<Wrapper<AssetInfo>> assetCaptor = ArgumentCaptor.forClass(Wrapper.class);
        verify(assetInfoMapper).selectList(assetCaptor.capture());
        LambdaQueryWrapper<AssetInfo> assetWrapper = (LambdaQueryWrapper<AssetInfo>) assetCaptor.getValue();
        assertTrue(assetWrapper.getSqlSegment().contains("category_id IN"));
        assertTrue(assetWrapper.getParamNameValuePairs().values().containsAll(List.of(100L, 101L)));
    }

    @Test
    void categoryTreeMissingOrBlankPathFallsBackToSelfAndEmptyAssetsYieldEmpty()
    {
        when(assetCategoryMapper.selectById(600L)).thenReturn(null);
        when(assetInfoMapper.selectList(any())).thenReturn(List.of());
        assertTrue(port.findAssetIdsByCategoryTree(600L).isEmpty());

        when(assetCategoryMapper.selectById(601L)).thenReturn(category(601L, null, "B", "设备", " ", 0));
        assertTrue(port.findAssetIdsByCategoryTree(601L).isEmpty());
        verify(assetCategoryMapper, never()).selectList(any());
    }

    @Test
    void equipmentImportCandidatesEscapesKeywordAndMapsRows()
    {
        AssetInfo row1 = fullAsset();
        when(assetInfoMapper.selectEquipmentImportCandidates("a\\%b\\_c\\\\d", 500L))
                .thenReturn(Arrays.asList(row1, null));

        List<AssetSnapshot> candidates = port.findEquipmentImportCandidates("  a%b_c\\d  ", 500L);

        assertEquals(1, candidates.size());
        assertEquals(101L, candidates.get(0).getId());
        assertEquals("ZC-001", candidates.get(0).getAssetCode());
        verify(assetInfoMapper).selectEquipmentImportCandidates("a\\%b\\_c\\\\d", 500L);
    }

    @Test
    void equipmentImportCandidatesBlankKeywordPassesNullAndEmptyRowsYieldEmpty()
    {
        when(assetInfoMapper.selectEquipmentImportCandidates(isNull(), isNull())).thenReturn(null);

        assertTrue(port.findEquipmentImportCandidates("   ", null).isEmpty());
        verify(assetInfoMapper).selectEquipmentImportCandidates(isNull(), isNull());
    }

    @Test
    @SuppressWarnings("unchecked")
    void updateAssetStatusWritesSparseColumnsAndAuditFields()
    {
        Date modified = new Date(3000L);
        when(assetInfoMapper.update(isNull(), any())).thenReturn(1);

        int rows = port.updateAssetStatus(101L, "REPAIRING", "zhang", "张三", modified);

        assertEquals(1, rows);
        ArgumentCaptor<Wrapper<AssetInfo>> captor = ArgumentCaptor.forClass(Wrapper.class);
        verify(assetInfoMapper).update(isNull(), captor.capture());
        LambdaUpdateWrapper<AssetInfo> wrapper = (LambdaUpdateWrapper<AssetInfo>) captor.getValue();
        String set = wrapper.getSqlSet();
        assertTrue(set.contains("asset_status=") || set.contains("asset_status ="), set);
        assertTrue(set.contains("update_by=") || set.contains("update_by ="), set);
        assertTrue(set.contains("update_by_name=") || set.contains("update_by_name ="), set);
        assertTrue(set.contains("update_time=") || set.contains("update_time ="), set);
        assertFalse(set.contains("asset_name"), "状态写入不得触碰主档其他列: " + set);
        assertFalse(set.contains("del_flag"), "状态写入不得触碰逻辑删除列: " + set);
        String where = wrapper.getTargetSql();
        assertTrue(where.contains("id = "), where);
        assertTrue(wrapper.getParamNameValuePairs().values().containsAll(
                List.of(101L, "REPAIRING", "zhang", "张三", modified)));
    }

    private static AssetInfo fullAsset()
    {
        AssetInfo asset = new AssetInfo();
        asset.setId(101L);
        asset.setAssetCode("ZC-001");
        asset.setAssetName("注塑机");
        asset.setAliasName("注塑机-别名");
        asset.setAssetCategory("FIXED");
        asset.setCategoryId(500L);
        asset.setCategoryCode("B0401");
        asset.setCategoryName("生产设备");
        asset.setSpecModel("X100");
        asset.setSerialNo("SN-001");
        asset.setNameplateNo("NP-001");
        asset.setBrand("BORY");
        asset.setManufacturer("BORY制造");
        asset.setAgent("代理A");
        asset.setUnit("台");
        asset.setPurchaseDate(LocalDate.of(2025, 1, 2));
        asset.setEnableDate(LocalDate.of(2025, 1, 10));
        asset.setAcquisitionType("PURCHASE");
        asset.setTaxType("VAT");
        asset.setOriginalValue(new BigDecimal("12000.50"));
        asset.setResidualRate(new BigDecimal("0.05"));
        asset.setResidualValue(new BigDecimal("600.03"));
        asset.setAccumulatedDepreciation(new BigDecimal("1000.00"));
        asset.setNetValue(new BigDecimal("11000.50"));
        asset.setUsefulLifeMonths(120);
        asset.setDepreciationMethod("STRAIGHT_LINE");
        asset.setDepreciationStartRule("NEXT_MONTH");
        asset.setDepreciationStartDate(LocalDate.of(2025, 2, 1));
        asset.setDepreciationExpireDate(LocalDate.of(2035, 2, 1));
        asset.setDepreciationExpired(Boolean.FALSE);
        asset.setDeptId(10L);
        asset.setDeptName("生产部");
        asset.setCustodianId(20L);
        asset.setCustodianName("李四");
        asset.setResponsiblePerson("王五");
        asset.setSiteId(30L);
        asset.setSiteName("一号厂房");
        asset.setAssetStatus("IN_USE");
        asset.setMgmtCategory("A");
        asset.setIntroduceStatus(1);
        asset.setUpdateByName("张三");
        asset.setDelFlag("0");
        asset.setCreateBy("admin");
        asset.setGmtCreate(new Date(1000L));
        asset.setUpdateBy("editor");
        asset.setGmtModified(new Date(2000L));
        asset.setRemark("备注");
        return asset;
    }

    private static AssetCategory category(Long id, Long parentId, String code, String name,
            String path, Integer isLeaf)
    {
        AssetCategory category = new AssetCategory();
        category.setId(id);
        category.setParentId(parentId);
        category.setCategoryCode(code);
        category.setCategoryName(name);
        category.setCategoryPath(path);
        category.setIsLeaf(isLeaf);
        return category;
    }
}
