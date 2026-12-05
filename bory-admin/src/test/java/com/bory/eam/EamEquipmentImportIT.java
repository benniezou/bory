package com.bory.eam;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.bory.asset.domain.AssetCategory;
import com.bory.asset.domain.AssetEquipmentInfo;
import com.bory.asset.domain.AssetInfo;
import com.bory.common.exception.ServiceException;
import com.bory.eam.domain.EamEquipment;
import com.bory.eam.domain.dto.AssetImportQuery;
import com.bory.eam.domain.vo.AssetImportCandidateVO;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;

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
class EamEquipmentImportIT extends AbstractEamIT
{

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
        // 空列表必须拒绝（spec §9.1：未选资产）
        assertThrows(ServiceException.class, () -> equipmentService.importEquipments(List.of()));
        assertThrows(ServiceException.class, () -> equipmentService.importEquipments(null));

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

        // LIKE 通配符已转义：% 按字面量匹配，不应命中未引入的 EAM-IT-005
        // （若 ESCAPE/转义失效，"EAM-IT-00%" 会通配命中 EAM-IT-005，断言即有区分度）
        AssetInfo unimported = newAsset("EAM-IT-005", "IN_USE");
        AssetImportQuery wildcard = new AssetImportQuery();
        wildcard.setKeyword("EAM-IT-00%");
        assertTrue(equipmentService.selectImportCandidates(wildcard).stream()
                        .noneMatch(c -> unimported.getId().equals(c.getAssetId())),
                "% 应作为字面量匹配而非通配符");
    }

    @Test
    void buildSnapshot_shouldPreferExtensionAndFallbackToPurchaseDate()
    {
        AssetCategory category = findBCategory();
        AssetInfo asset = newAsset("EAM-IT-006", "IN_USE");
        asset.setSpecModel("资产规格");
        asset.setBrand("资产品牌");
        asset.setSerialNo("ASSET-SN");

        // 扩展表字段优先
        AssetEquipmentInfo extension = new AssetEquipmentInfo();
        extension.setAssetId(asset.getId());
        extension.setEquipmentModel("扩展型号");
        extension.setManufacturer("扩展厂商");
        extension.setSerialNumber("EXT-SN");
        extension.setCommissionDate(LocalDate.of(2024, 6, 1));
        EamEquipment withExt = equipmentService.buildSnapshot(asset, category, extension);
        assertEquals("扩展型号", withExt.getModelSpec());
        assertEquals("扩展厂商", withExt.getManufacturer());
        assertEquals("EXT-SN", withExt.getSerialNo());
        assertEquals(LocalDate.of(2024, 6, 1), withExt.getEnableDate());
        assertEquals("RUNNING", withExt.getStatus());

        // 扩展缺失：规格/品牌/序列号回退资产主档；enableDate 为空时回退 purchaseDate
        asset.setEnableDate(null);
        asset.setPurchaseDate(LocalDate.of(2023, 3, 8));
        EamEquipment withoutExt = equipmentService.buildSnapshot(asset, category, null);
        assertEquals("资产规格", withoutExt.getModelSpec());
        assertEquals("资产品牌", withoutExt.getManufacturer());
        assertEquals("ASSET-SN", withoutExt.getSerialNo());
        assertEquals(LocalDate.of(2023, 3, 8), withoutExt.getEnableDate());
    }
}
