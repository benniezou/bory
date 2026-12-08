package com.bory.exchange.service.impl;

import com.bory.exchange.domain.MdExchangeRate;
import com.bory.exchange.domain.MdExchangeRateSyncDetail;
import com.bory.exchange.mapper.MdExchangeRateMapper;
import com.bory.exchange.mapper.MdExchangeRateSyncDetailMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 汇率落库组件：把「插入汇率 + 维护 is_latest + 写明细」收在一个事务里。
 * <p>
 * 单独成类是为了让 {@link ExchangeRateSyncServiceImpl} 的循环经过 Spring 代理，
 * 每个币种独立提交：单个币种失败不会拖垮整批，外部 HTTP 调用也不会占用事务连接。
 * </p>
 *
 * @author bory
 */
@Service
public class ExchangeRateStore
{
    @Autowired
    private MdExchangeRateMapper exchangeRateMapper;

    @Autowired
    private MdExchangeRateSyncDetailMapper syncDetailMapper;

    /** 新增汇率并把「同组其他记录」的 is_latest 清零、本条标记为最新，明细一并写入 */
    @Transactional(rollbackFor = Exception.class)
    public void insertRateWithDetail(MdExchangeRate rate, MdExchangeRateSyncDetail detail)
    {
        exchangeRateMapper.insert(rate);
        exchangeRateMapper.clearLatestFlags(rate.getCurrencyCode(), rate.getBaseCurrencyCode(),
                rate.getRateType(), rate.getProviderCode(), rate.getId());
        exchangeRateMapper.markLatest(rate.getId());

        detail.setExchangeRateId(rate.getId());
        syncDetailMapper.insert(detail);
    }

    /** 幂等命中已存在记录时：修正 is_latest 指向并记录 SKIPPED 明细 */
    @Transactional(rollbackFor = Exception.class)
    public void refreshLatestWithDetail(MdExchangeRate existing, MdExchangeRateSyncDetail detail)
    {
        exchangeRateMapper.clearLatestFlags(existing.getCurrencyCode(), existing.getBaseCurrencyCode(),
                existing.getRateType(), existing.getProviderCode(), existing.getId());
        exchangeRateMapper.markLatest(existing.getId());

        detail.setExchangeRateId(existing.getId());
        syncDetailMapper.insert(detail);
    }

    /** 只写明细（失败 / 未返回报价的币种） */
    public void insertDetail(MdExchangeRateSyncDetail detail)
    {
        syncDetailMapper.insert(detail);
    }
}
