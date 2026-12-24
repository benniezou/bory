package com.bory.gad.asset.service;

import java.util.List;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.gad.asset.domain.AssetCapitalization;
import com.bory.gad.asset.domain.dto.AssetCapitalizationConfirmDTO;
import com.bory.gad.asset.domain.dto.AssetCapitalizationQuery;
import com.bory.gad.asset.domain.dto.AssetCapitalizationSourceCommand;
import com.bory.gad.asset.domain.vo.AssetCapitalizationVO;

/**
 * 待转固池服务
 *
 * @author bory
 * @date 2026-12-04
 */
public interface IAssetCapitalizationService
{
    /**
     * 收货确认时把资产类合格行写入待转固池（同一幂等根只允许一行，重复确认跳过）。
     *
     * @return 实际新增的池行数
     */
    int onReceiptConfirmed(AssetCapitalizationSourceCommand command);

    /**
     * 收货作废守卫：存在已转固行时拒绝，否则物理删除该收货单的池行。
     */
    void onReceiptCancelled(Long receiptId);

    /**
     * 转固确认：按数量逐台建卡并回写池行累计量与状态。
     *
     * @return 本次新建的资产 ID 列表
     */
    List<Long> confirm(Long id, AssetCapitalizationConfirmDTO dto);

    /**
     * 放弃转固：仅未转固（capitalizedQty = 0）的池行允许置 DISCARDED。
     */
    void discard(Long id, String reason);

    /**
     * 待转固池分页（按验收日期支持 beginTime/endTime）。
     */
    IPage<AssetCapitalization> selectPage(Page<AssetCapitalization> page, AssetCapitalizationQuery query);

    /**
     * 待转固池详情（含剩余可转固量）。
     */
    AssetCapitalizationVO selectDetail(Long id);
}
