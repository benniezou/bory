package com.bory.eam;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.bory.asset.domain.AssetCategory;
import com.bory.asset.domain.AssetInfo;
import com.bory.asset.mapper.AssetCategoryMapper;
import com.bory.asset.mapper.AssetInfoMapper;
import com.bory.common.exception.ServiceException;
import com.bory.eam.domain.EamEquipment;
import com.bory.eam.domain.dto.AssetImportQuery;
import com.bory.eam.domain.vo.AssetImportCandidateVO;
import com.bory.eam.mapper.EamEquipmentMapper;
import com.bory.eam.service.IEamEquipmentService;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

/**
 * 设备引入：快照、状态映射与候选查询验证。
 * <p>
 * 全程事务回滚，不污染开发库。
 * 手工运行：{@code mvn -o -pl bory-admin -Dtest=EamEquipmentImportIT test}
 * </p>
 *
 * @author bory
 * @date 2026-12-05
 */
@SpringBootTest
@Transactional
class EamEquipmentImportIT
{
    @Autowired private IEamEquipmentService equipmentService;
    @Autowired private EamEquipmentMapper equipmentMapper;
    @Autowired private AssetInfoMapper assetInfoMapper;
    @Autowired private AssetCategoryMapper assetCategoryMapper;

    private AssetInfo newAsset(String code, String status)
    {
        // B 门类按层级编码 category_code 匹配（national_code 的 B 分支为 A02xxxxxx，不能作门类口径）
        AssetCategory category = assetCategoryMapper.selectOne(new LambdaQueryWrapper<AssetCategory>()
                .likeRight(AssetCategory::getCategoryCode, "B").eq(AssetCategory::getStatus, 1).last("LIMIT 1"));
        assertNotNull(category, "测试库需存在 B 设备门类分类");
        AssetInfo asset = new AssetInfo();
        asset.setCompanyId(1L);
        asset.setAssetCode(code);
        asset.setAssetName("测试设备-" + code);
        asset.setAssetCategory("通用资产");
        asset.setAcquisitionType("DOMESTIC");
        asset.setUnit("台");
        asset.setCategoryId(category.getId());
        asset.setCategoryCode(category.getCategoryCode());
        asset.setCategoryName(category.getCategoryName());
        asset.setAssetStatus(status);
        asset.setOriginalValue(new BigDecimal("12000.00"));
        asset.setEnableDate(LocalDate.of(2025, 1, 15));
        assetInfoMapper.insert(asset);
        return asset;
    }

    @Test
    void importEquipment_shouldSnapshotAssetAndMapStatus()
    {
        AssetInfo asset = newAsset("EAM-IT-001", "IN_USE");
        var result = equipmentService.importEquipments(List.of(asset.getId()));
        assertEquals(1, result.getSuccessCount());

        EamEquipment eq = equipmentMapper.selectOne(new LambdaQueryWrapper<EamEquipment>()
                .eq(EamEquipment::getAssetId, asset.getId()));
        assertNotNull(eq);
        assertEquals(asset.getAssetCode(), eq.getEquipCode());
        assertEquals(asset.getAssetName(), eq.getAssetName());
        assertEquals(asset.getCategoryId(), eq.getCategoryId());
        assertEquals(LocalDate.of(2025, 1, 15), eq.getEnableDate());
        assertEquals("RUNNING", eq.getStatus());
    }

    @Test
    void importEquipment_shouldSkipDuplicateAndScrapped()
    {
        AssetInfo asset = newAsset("EAM-IT-002", "IDLE");
        assertEquals(1, equipmentService.importEquipments(List.of(asset.getId())).getSuccessCount());

        EamEquipment eq = equipmentMapper.selectOne(new LambdaQueryWrapper<EamEquipment>()
                .eq(EamEquipment::getAssetId, asset.getId()));
        assertEquals("STANDBY", eq.getStatus());

        var dup = equipmentService.importEquipments(List.of(asset.getId()));
        assertEquals(0, dup.getSuccessCount());
        assertEquals(1, dup.getSkipCount());
        assertEquals("已引入设备", dup.getSkipped().get(0).getReason());

        AssetInfo scrapped = newAsset("EAM-IT-003", "SCRAPPED");
        var skip = equipmentService.importEquipments(List.of(scrapped.getId()));
        assertEquals(0, skip.getSuccessCount());
        assertEquals("资产已报废", skip.getSkipped().get(0).getReason());
    }

    @Test
    void selectImportCandidates_shouldRejectInvalidCategoryAndEscapeKeyword()
    {
        // 分类不在 B 子树：前置校验必须报错而非静默空集
        AssetImportQuery badQuery = new AssetImportQuery();
        badQuery.setCategoryId(-999L);
        assertThrows(ServiceException.class, () -> equipmentService.selectImportCandidates(badQuery));

        // 合法资产应出现在候选中；引入后消失
        AssetInfo asset = newAsset("EAM-IT-004", "IN_USE");
        AssetImportQuery query = new AssetImportQuery();
        query.setKeyword(" EAM-IT-004 ");
        List<AssetImportCandidateVO> candidates = equipmentService.selectImportCandidates(query);
        assertTrue(candidates.stream().anyMatch(c -> asset.getId().equals(c.getAssetId())),
                "去空格后的关键字应命中刚插入的资产");

        equipmentService.importEquipments(List.of(asset.getId()));
        List<AssetImportCandidateVO> after = equipmentService.selectImportCandidates(query);
        assertTrue(after.stream().noneMatch(c -> asset.getId().equals(c.getAssetId())),
                "已引入资产不应再出现在候选中");

        // LIKE 通配符已转义：% 按字面量匹配，不应命中
        AssetImportQuery wildcard = new AssetImportQuery();
        wildcard.setKeyword("EAM-IT-00%");
        assertTrue(equipmentService.selectImportCandidates(wildcard).stream()
                        .noneMatch(c -> asset.getId().equals(c.getAssetId())),
                "% 应作为字面量匹配而非通配符");
    }
}
