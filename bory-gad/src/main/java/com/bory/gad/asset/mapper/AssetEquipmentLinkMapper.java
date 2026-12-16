package com.bory.gad.asset.mapper;

import com.bory.gad.asset.domain.vo.ItEquipmentLinkVO;
import org.apache.ibatis.annotations.Param;

/**
 * 统一设备身份挂接查询（md_equipment 为设备身份唯一主表）。
 *
 * @author bory
 * @date 2026-12-09
 */
public interface AssetEquipmentLinkMapper
{
    /**
     * 按主资产查有效设备身份；资产未登记设备身份时返回 null。
     *
     * @param assetId 主资产ID（asset_info.id）
     * @return 设备身份最小投影
     */
    ItEquipmentLinkVO selectByAssetId(@Param("assetId") Long assetId);
}
