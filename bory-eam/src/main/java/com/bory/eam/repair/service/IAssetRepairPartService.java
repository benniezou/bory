package com.bory.eam.repair.service;

import java.util.List;

import com.bory.eam.repair.domain.dto.AssetRepairPartSaveDTO;
import com.bory.eam.repair.domain.vo.AssetRepairPartVO;

/**
 * 维修备件服务
 *
 * @author bory
 * @date 2026-12-04
 */
public interface IAssetRepairPartService
{
    /**
     * 工单备件行（含领料单与出库明细快照）
     */
    List<AssetRepairPartVO> selectByRepair(Long repairId);

    /**
     * 追加式登记备件，并生成/并入领料草稿
     *
     * @return 受影响的草稿出库单ID
     */
    Long saveParts(Long repairId, AssetRepairPartSaveDTO dto);
}
