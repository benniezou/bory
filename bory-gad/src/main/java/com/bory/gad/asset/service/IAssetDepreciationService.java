package com.bory.gad.asset.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.gad.asset.domain.AssetDepreciation;
import com.bory.gad.asset.domain.dto.AssetDepreciationPreviewDTO;
import com.bory.gad.asset.domain.vo.AssetDepreciationDetailVO;
import com.bory.gad.asset.domain.vo.AssetDepreciationPreviewVO;

/**
 * 月度折旧服务
 *
 * @author bory
 * @date 2026-12-02
 */
public interface IAssetDepreciationService
{
    /**
     * 执行指定期间计提（同期幂等）
     *
     * @param periodMonth 计提期间（YYYY-MM）
     * @return 折旧批次号
     */
    String runDepreciation(String periodMonth);

    /**
     * 定时任务入口：与手工计提同口径，trigger_source 记为 SCHEDULED
     *
     * @param periodMonth 计提期间（YYYY-MM）
     * @return 折旧批次号
     */
    String runScheduled(String periodMonth);

    /**
     * 折旧试算（纯读）：逐行金额与正式计提同口径，不写任何表
     *
     * @param dto 试算入参（计提期间 YYYY-MM）
     * @return 汇总 + 明细（超限时明细截断、truncated=true，汇总仍按全量）
     */
    AssetDepreciationPreviewVO preview(AssetDepreciationPreviewDTO dto);

    /**
     * 折旧批次分页
     */
    IPage<AssetDepreciation> selectBatchPage(Page<AssetDepreciation> page, AssetDepreciation query);

    /**
     * 折旧批次详情（批次 + 逐资产明细）
     */
    AssetDepreciationDetailVO selectBatchDetail(Long id);

    /**
     * 人工冲销已过账批次
     *
     * @param batchId 被冲销批次ID
     * @param reason  冲销原因
     * @return 冲销批次ID
     */
    Long reverse(Long batchId, String reason);
}
