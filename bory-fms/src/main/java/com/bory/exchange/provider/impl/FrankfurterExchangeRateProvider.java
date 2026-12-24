package com.bory.exchange.provider.impl;

import java.io.IOException;
import java.math.BigDecimal;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDate;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

import com.bory.common.utils.StringUtils;
import com.bory.exchange.config.ExchangeRateProperties;
import com.bory.exchange.domain.MdExchangeRateProvider;
import com.bory.exchange.provider.ExchangeRateApiResult;
import com.bory.exchange.provider.ExchangeRateProvider;
import com.bory.exchange.provider.ExchangeRateProviderException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import com.bory.common.json.BoryJson;
import tools.jackson.databind.JsonNode;

/**
 * Frankfurter 公开汇率数据源适配器（欧洲央行 ECB 数据，无需密钥）。
 * <p>
 * 接口形如 {@code GET https://api.frankfurter.dev/v1/latest?from=USD&to=CNY,EUR}，
 * 返回 {@code {"base":"USD","date":"2026-12-05","rates":{"CNY":7.10,...}}}。
 * 旧域名 api.frankfurter.app 已 301 迁移，HttpClient 按 NORMAL 策略跟随重定向兜底。
 * 该接口不支持 TWD / VND 等币种，同步时会以明细 FAILED 记录，不影响其他币种。
 * </p>
 *
 * @author bory
 */
@Component
public class FrankfurterExchangeRateProvider implements ExchangeRateProvider
{
    /** 数据源编码，与 md_exchange_rate_provider.provider_code 保持一致 */
    public static final String PROVIDER_CODE = "FRANKFURTER";

    private static final Logger log = LoggerFactory.getLogger(FrankfurterExchangeRateProvider.class);

    @Autowired
    private ExchangeRateProperties properties;

    @Override
    public String getCode()
    {
        return PROVIDER_CODE;
    }

    @Override
    public ExchangeRateApiResult fetchLatest(MdExchangeRateProvider config, Collection<String> currencies)
    {
        if (config == null || StringUtils.isEmpty(config.getApiBaseUrl()))
        {
            throw new ExchangeRateProviderException("数据源配置缺失：api_base_url 为空");
        }
        String apiBase = StringUtils.isEmpty(config.getApiBaseCurrency())
                ? "USD" : config.getApiBaseCurrency().trim().toUpperCase();

        // 目标集合排除 API 基准币种本身（from 与 to 不能重叠）
        Set<String> targets = new LinkedHashSet<>();
        if (currencies != null)
        {
            for (String currency : currencies)
            {
                if (StringUtils.isNotEmpty(currency))
                {
                    String code = currency.trim().toUpperCase();
                    if (!code.equals(apiBase))
                    {
                        targets.add(code);
                    }
                }
            }
        }
        if (targets.isEmpty())
        {
            throw new ExchangeRateProviderException("没有需要获取的币种集合");
        }

        String url = buildUrl(config, apiBase, targets);
        String body = execute(url, config.getTimeoutSeconds());
        return parse(body, apiBase);
    }

    /** 拼接查询地址：参数名取自 request_config，缺省 from/to */
    private String buildUrl(MdExchangeRateProvider config, String apiBase, Set<String> targets)
    {
        String fromParam = "from";
        String toParam = "to";
        if (StringUtils.isNotEmpty(config.getRequestConfig()))
        {
            try
            {
                JsonNode requestConfig = BoryJson.wire().readTree(config.getRequestConfig());
                fromParam = requestConfig == null || requestConfig.path("fromParam").asString(null) == null
                        ? fromParam : requestConfig.path("fromParam").asString(null);
                toParam = requestConfig == null || requestConfig.path("toParam").asString(null) == null
                        ? toParam : requestConfig.path("toParam").asString(null);
            }
            catch (Exception e)
            {
                log.warn("数据源 {} 的 request_config 不是合法 JSON，按默认参数名处理", config.getProviderCode(), e);
            }
        }

        String baseUrl = config.getApiBaseUrl().trim();
        if (baseUrl.endsWith("/"))
        {
            baseUrl = baseUrl.substring(0, baseUrl.length() - 1);
        }
        String path = StringUtils.isEmpty(config.getApiPath()) ? "" : config.getApiPath().trim();
        if (!path.isEmpty() && !path.startsWith("/"))
        {
            path = "/" + path;
        }

        StringBuilder url = new StringBuilder(baseUrl).append(path);
        url.append(path.contains("?") ? "&" : "?");
        url.append(encode(fromParam)).append("=").append(encode(apiBase));
        url.append("&").append(encode(toParam)).append("=")
                .append(encode(String.join(",", targets)));
        return url.toString();
    }

    /** 发送 GET 请求并返回响应体，非 2xx 视为数据源异常 */
    private String execute(String url, Integer timeoutSeconds)
    {
        int timeout = timeoutSeconds != null && timeoutSeconds > 0
                ? timeoutSeconds : properties.getReadTimeoutSeconds();
        HttpClient client = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(properties.getConnectTimeoutSeconds()))
                // 跟随 301/302（如 Frankfurter 旧域名迁移），避免数据源换址导致整批同步失败
                .followRedirects(HttpClient.Redirect.NORMAL)
                .build();
        HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                .timeout(Duration.ofSeconds(timeout))
                .header("Accept", "application/json")
                .GET()
                .build();
        try
        {
            HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (response.statusCode() != 200)
            {
                throw new ExchangeRateProviderException("汇率接口返回 HTTP " + response.statusCode()
                        + "：" + abbreviate(response.body()));
            }
            return response.body();
        }
        catch (InterruptedException e)
        {
            Thread.currentThread().interrupt();
            throw new ExchangeRateProviderException("汇率接口调用被中断", e);
        }
        catch (IOException | IllegalArgumentException e)
        {
            throw new ExchangeRateProviderException("调用汇率接口失败：" + e.getMessage(), e);
        }
    }

    /** 解析响应：字段名取自 response_config，缺省 base/date/rates */
    private ExchangeRateApiResult parse(String body, String apiBase)
    {
        String baseField = "base";
        String dateField = "date";
        String ratesField = "rates";
        try
        {
            JsonNode json = BoryJson.wire().readTree(body);
            if (json == null || !json.isObject())
            {
                throw new ExchangeRateProviderException("汇率接口返回空响应");
            }
            JsonNode ratesJson = json.path(ratesField);
            if (!ratesJson.isObject() || ratesJson.isEmpty())
            {
                throw new ExchangeRateProviderException("汇率接口响应缺少 rates 字段");
            }

            Map<String, BigDecimal> rates = new LinkedHashMap<>();
            for (String code : ratesJson.propertyNames())
            {
                JsonNode v = ratesJson.path(code);
                // B5 实测对齐：fastjson2 getBigDecimal 对数字直取、对文本试解析（非法值同旧由外层报解析失败）
                BigDecimal value = v.isNumber() ? v.decimalValue() : new BigDecimal(v.asString(null));
                if (value != null)
                {
                    rates.put(code.trim().toUpperCase(), value);
                }
            }

            ExchangeRateApiResult result = new ExchangeRateApiResult();
            result.setProviderCode(PROVIDER_CODE);
            result.setBaseCurrency(json.path(baseField).asString(null) == null
                    ? apiBase : json.path(baseField).asString(null).trim().toUpperCase());
            String date = json.path(dateField).asString(null);
            result.setEffectiveDate(StringUtils.isEmpty(date) ? LocalDate.now() : LocalDate.parse(date));
            result.setRates(rates);
            return result;
        }
        catch (ExchangeRateProviderException e)
        {
            throw e;
        }
        catch (Exception e)
        {
            throw new ExchangeRateProviderException("汇率接口响应解析失败：" + e.getMessage(), e);
        }
    }

    private String encode(String value)
    {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }

    private String abbreviate(String text)
    {
        if (text == null)
        {
            return "";
        }
        return text.length() <= 200 ? text : text.substring(0, 200) + "...";
    }
}
