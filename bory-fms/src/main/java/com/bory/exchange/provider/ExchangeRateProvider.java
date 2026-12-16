package com.bory.exchange.provider;

import java.util.Collection;

import com.bory.exchange.domain.MdExchangeRateProvider;

/**
 * 汇率数据源可插拔适配器。
 * <p>
 * 新增数据源只需实现本接口并声明 @Component；同步流程按
 * md_exchange_rate_provider.provider_code 选取实现的 getCode() 匹配项，
 * 调用方不关心具体 HTTP 协议与 JSON 结构。
 * </p>
 *
 * @author bory
 */
public interface ExchangeRateProvider
{
    /** 数据源编码，需与 md_exchange_rate_provider.provider_code 一致 */
    String getCode();

    /**
     * 拉取最新汇率。
     *
     * @param config     数据源配置（地址、超时、请求/响应映射）
     * @param currencies 需要获取的外币编码集合（不含 API 基准币种）
     * @return 统一结构的汇率快照；调用方负责校验与标准化
     * @throws ExchangeRateProviderException 网络异常、响应非 2xx、JSON 解析失败
     */
    ExchangeRateApiResult fetchLatest(MdExchangeRateProvider config, Collection<String> currencies);
}
