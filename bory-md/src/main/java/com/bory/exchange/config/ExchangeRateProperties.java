package com.bory.exchange.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * 汇率模块配置项，对应 application.yml 的 exchange-rate 段。
 *
 * @author bory
 */
@Component
@ConfigurationProperties(prefix = "exchange-rate")
public class ExchangeRateProperties
{
    /** 同步使用的数据源编码，对应 md_exchange_rate_provider.provider_code */
    private String providerCode = "FRANKFURTER";

    /** 本位币编码 */
    private String baseCurrency = "CNY";

    /** 同步写入的汇率类型 */
    private String rateType = "DAILY";

    /** 是否启用定时同步 */
    private boolean schedulerEnabled = true;

    /** 定时同步 cron（业务时区 Asia/Shanghai） */
    private String syncCron = "0 0 9 * * ?";

    /** HTTP 连接超时（秒） */
    private int connectTimeoutSeconds = 5;

    /** HTTP 读取超时（秒） */
    private int readTimeoutSeconds = 15;

    /** 取汇率时是否允许回退到历史最近有效日（关闭则仅当日有汇率才返回） */
    private boolean fallbackToPreviousDate = true;

    public String getProviderCode() { return providerCode; }
    public void setProviderCode(String providerCode) { this.providerCode = providerCode; }

    public String getBaseCurrency() { return baseCurrency; }
    public void setBaseCurrency(String baseCurrency) { this.baseCurrency = baseCurrency; }

    public String getRateType() { return rateType; }
    public void setRateType(String rateType) { this.rateType = rateType; }

    public boolean isSchedulerEnabled() { return schedulerEnabled; }
    public void setSchedulerEnabled(boolean schedulerEnabled) { this.schedulerEnabled = schedulerEnabled; }

    public String getSyncCron() { return syncCron; }
    public void setSyncCron(String syncCron) { this.syncCron = syncCron; }

    public int getConnectTimeoutSeconds() { return connectTimeoutSeconds; }
    public void setConnectTimeoutSeconds(int connectTimeoutSeconds) { this.connectTimeoutSeconds = connectTimeoutSeconds; }

    public int getReadTimeoutSeconds() { return readTimeoutSeconds; }
    public void setReadTimeoutSeconds(int readTimeoutSeconds) { this.readTimeoutSeconds = readTimeoutSeconds; }

    public boolean isFallbackToPreviousDate() { return fallbackToPreviousDate; }
    public void setFallbackToPreviousDate(boolean fallbackToPreviousDate) { this.fallbackToPreviousDate = fallbackToPreviousDate; }
}
