package com.bory.eam.repair.service;

import java.math.BigDecimal;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.eam.repair.domain.AssetRepairRecord;
import com.bory.eam.repair.domain.dto.AssetRepairCompleteDTO;
import com.bory.eam.repair.domain.dto.AssetRepairCreateDTO;
import com.bory.eam.repair.domain.vo.AssetRepairCostVO;

/**
 * 资产维修工单服务
 *
 * @author bory
 * @date 2026-12-02
 */
public interface IAssetRepairService
{
    /**
     * 手工报修（design §4.5）：锁资产 → 同资产未完结工单守卫 → 新建 PENDING 工单并把资产置 REPAIRING。
     *
     * @return 维修工单ID
     */
    Long createRepair(AssetRepairCreateDTO dto);

    /**
     * 开始维修：仅 PENDING 工单可迁移到 REPAIRING。
     */
    void startRepair(Long id);

    /**
     * 维修完结：工单 COMPLETED；资产按保管人恢复 IN_USE / IDLE（已报废不动）。
     */
    void completeRepair(AssetRepairCompleteDTO dto);

    /**
     * 标记无法修复：工单 UNREPAIRABLE；资产保持 REPAIRING 等待报废。
     */
    void markUnrepairable(Long id, String reason);

    /**
     * 维修工单分页（单号/资产/状态/来源/日期）。
     */
    IPage<AssetRepairRecord> selectRepairPage(Page<AssetRepairRecord> page, AssetRepairRecord query);

    /**
     * 维修工单详情。
     */
    AssetRepairRecord selectRepairDetail(Long id);

    /**
     * 工单费用视图：完结快照（备件/其他/合计）+ 实时备件成本 + 补领差异（design §4.10）。
     */
    AssetRepairCostVO selectRepairCost(Long repairId);

    /**
     * 单台设备累计备件成本（只算已过账出库单）。
     */
    BigDecimal selectAssetPartCost(Long assetId);
}
