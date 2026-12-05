package com.bory.eam.service;

import com.bory.asset.domain.AssetCategory;
import com.bory.asset.domain.AssetEquipmentInfo;
import com.bory.asset.domain.AssetInfo;
import com.bory.eam.domain.EamEquipment;
import com.bory.eam.domain.dto.AssetImportQuery;
import com.bory.eam.domain.vo.AssetImportCandidateVO;
import com.bory.eam.domain.vo.AssetImportResultVO;
import java.util.List;

/**
 * 设备档案服务。
 *
 * @author bory
 */
public interface IEamEquipmentService
{
    /**
     * 可引入资产：B 设备门类、未报废、未引入设备，可按关键字/分类子树过滤。
     *
     * @param query 查询条件
     * @return 候选资产列表
     */
    List<AssetImportCandidateVO> selectImportCandidates(AssetImportQuery query);

    /**
     * 批量从固定资产引入设备（一资产一设备，重复/报废/非 B 门类跳过）。
     *
     * @param assetIds 资产ID列表
     * @return 引入结果（成功数/跳过明细）
     */
    AssetImportResultVO importEquipments(List<Long> assetIds);

    /**
     * 构建设备档案快照（引入与单测共用）。
     *
     * @param asset     资产主表
     * @param category  资产分类（B 门类）
     * @param extension 设备扩展信息（可空）
     * @return 未落库的设备档案
     */
    EamEquipment buildSnapshot(AssetInfo asset, AssetCategory category, AssetEquipmentInfo extension);

    /**
     * 固定资产状态 → 设备状态映射。
     *
     * @param assetStatus 资产状态
     * @return 设备状态
     */
    String mapStatus(String assetStatus);
}
