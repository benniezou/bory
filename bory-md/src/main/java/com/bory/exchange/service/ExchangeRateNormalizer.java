package com.bory.exchange.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Map;

import com.bory.common.exception.ServiceException;
import com.bory.common.utils.StringUtils;
import org.springframework.stereotype.Component;

/**
 * 汇率标准化器：把数据源原始报价折算为「1 单位外币 = N 人民币」。
 * <p>
 * 数据源基准币种为 B、目标外币为 X 时：
 * <ul>
 *   <li>B = CNY：R(X) = rates[X]（数据源直接以人民币报价）</li>
 *   <li>B ≠ CNY：R(X) = rates[CNY] / rates[X]（交叉汇率，rates 为「1 B = N X」）</li>
 * </ul>
 * 统一用 BigDecimal 计算，scale 固定 10 位（与 DECIMAL(20,10) 对齐），HALF_UP 舍入。
 * </p>
 *
 * @author bory
 */
@Component
public class ExchangeRateNormalizer
{
    /** 汇率存储精度：与 md_exchange_rate.exchange_rate 的 DECIMAL(20,10) 一致 */
    public static final int RATE_SCALE = 10;

    /**
     * 标准化汇率。
     *
     * @param apiBase       数据源基准币种（如 USD）
     * @param targetCurrency 目标外币（如 EUR）
     * @param baseCurrency  系统本位币（CNY）
     * @param rates         数据源报价：币种 -> 「1 单位基准币 = N 单位该币种」
     * @return 1 单位目标外币 = N 单位本位币，scale=10
     */
    public BigDecimal normalize(String apiBase, String targetCurrency, String baseCurrency,
                                Map<String, BigDecimal> rates)
    {
        if (StringUtils.isEmpty(apiBase) || StringUtils.isEmpty(targetCurrency)
                || StringUtils.isEmpty(baseCurrency))
        {
            throw new ServiceException("汇率标准化参数不完整");
        }
        String api = apiBase.trim().toUpperCase();
        String target = targetCurrency.trim().toUpperCase();
        String base = baseCurrency.trim().toUpperCase();

        if (target.equals(base))
        {
            return BigDecimal.ONE.setScale(RATE_SCALE, RoundingMode.HALF_UP);
        }
        if (rates == null || rates.isEmpty())
        {
            throw new ServiceException("数据源未返回任何汇率");
        }

        BigDecimal numerator = api.equals(base) ? BigDecimal.ONE : requirePositive(rates, base);
        BigDecimal denominator = api.equals(target) ? BigDecimal.ONE : requirePositive(rates, target);

        return numerator.divide(denominator, RATE_SCALE, RoundingMode.HALF_UP);
    }

    /** 取出正数报价；缺失或非正数都视为该币种失败 */
    private BigDecimal requirePositive(Map<String, BigDecimal> rates, String currency)
    {
        BigDecimal rate = rates.get(currency);
        if (rate == null)
        {
            throw new ServiceException("数据源未提供币种报价：" + currency);
        }
        if (rate.compareTo(BigDecimal.ZERO) <= 0)
        {
            throw new ServiceException("数据源报价非正数：" + currency + "=" + rate.toPlainString());
        }
        return rate;
    }
}
