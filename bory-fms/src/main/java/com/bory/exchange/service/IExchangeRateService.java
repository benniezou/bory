package com.bory.exchange.service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.exchange.domain.MdExchangeRate;
import com.bory.exchange.domain.dto.ExchangeRateConvertRequest;
import com.bory.exchange.domain.dto.ExchangeRateQuery;
import com.bory.exchange.domain.vo.ExchangeRateConvertResult;
import com.bory.exchange.domain.vo.ExchangeRateVO;

/**
 * 汇率查询与人民币换算服务（全 ERP 统一入口）。
 * <p>
 * 所有金额换算必须经过本服务：金融金额一律 BigDecimal，
 * 禁止业务模块自行做 double 乘除或直接读表拼汇率。
 * </p>
 *
 * @author bory
 */
public interface IExchangeRateService
{
    /**
     * 取指定业务日期的有效汇率（1 外币 = N 本位币），带 Redis 缓存。
     *
     * @param currencyCode    外币编码
     * @param baseCurrencyCode 本位币编码，留空默认 CNY
     * @param rateType        汇率类型，留空默认 DAILY
     * @param effectiveDate   业务日期（不可为未来）
     * @param providerCode    数据源编码，留空表示不限
     */
    BigDecimal getRate(String currencyCode, String baseCurrencyCode, String rateType,
                       LocalDate effectiveDate, String providerCode);

    /** 外币金额换算为人民币 */
    ExchangeRateConvertResult convertToCny(ExchangeRateConvertRequest request);

    /** 人民币金额换算为指定外币（按该外币 minorUnit 舍入） */
    BigDecimal convertFromCny(String currencyCode, BigDecimal amount, LocalDate effectiveDate, String rateType);

    /** 查询指定业务日期命中的汇率实体（含实际生效日与数据源） */
    MdExchangeRate selectEffectiveRate(String currencyCode, String baseCurrencyCode, String rateType,
                                       LocalDate effectiveDate, String providerCode);

    /** 币种最新存量汇率；无记录返回 null */
    ExchangeRateVO getLatestRate(String currencyCode, String rateType, String providerCode);

    /** 历史汇率序列（倒序） */
    List<ExchangeRateVO> getHistory(String currencyCode, String rateType, String providerCode,
                                    LocalDate startDate, LocalDate endDate);

    /** 汇率档案分页 */
    IPage<ExchangeRateVO> selectRatePage(Page<ExchangeRateVO> page, ExchangeRateQuery query);

    /** 各币种最新汇率列表 */
    List<ExchangeRateVO> selectLatestList(String rateType, String providerCode);

    /** 汇率缓存整体失效（同步成功后调用，递增版本号即可） */
    void evictCache();
}
