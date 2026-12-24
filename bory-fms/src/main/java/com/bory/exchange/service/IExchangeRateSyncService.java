package com.bory.exchange.service;

import java.util.List;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.exchange.domain.MdExchangeRateSync;
import com.bory.exchange.domain.MdExchangeRateSyncDetail;
import com.bory.exchange.domain.dto.ExchangeRateQuery;
import com.bory.exchange.domain.vo.SyncStatusVO;

/**
 * 汇率同步服务。
 * <p>
 * 同步是一次「单批多币种」事务外编排：先落批次，再一次 HTTP 拉全量报价，
 * 然后逐币种标准化、幂等入库、写明细，最后收敛批次状态。
 * </p>
 *
 * @author bory
 */
public interface IExchangeRateSyncService
{
    /**
     * 执行一次同步（定时或手工）。
     *
     * @param triggerType 触发来源：SCHEDULED / MANUAL，仅用于日志与批次备注
     * @return 完成后的批次记录
     */
    MdExchangeRateSync sync(String triggerType);

    /** 同步状态快照（是否进行中、最近批次与明细、最近成功批次） */
    SyncStatusVO getStatus();

    /** 同步批次分页 */
    IPage<MdExchangeRateSync> selectSyncPage(Page<MdExchangeRateSync> page, ExchangeRateQuery query);

    /** 批次明细 */
    List<MdExchangeRateSyncDetail> selectDetails(Long syncId);
}
