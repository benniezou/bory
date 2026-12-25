package com.bory.exchange;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.OutputStream;
import java.lang.reflect.Field;
import java.math.BigDecimal;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.bory.common.core.redis.RedisCache;
import com.bory.common.exception.ServiceException;
import com.bory.exchange.config.ExchangeRateProperties;
import com.bory.exchange.constant.ExchangeRateConstants;
import com.bory.exchange.domain.MdCurrency;
import com.bory.exchange.domain.MdExchangeRateProvider;
import com.bory.exchange.domain.vo.SyncStatusVO;
import com.bory.exchange.mapper.MdCurrencyMapper;
import com.bory.exchange.mapper.MdExchangeRateMapper;
import com.bory.exchange.mapper.MdExchangeRateProviderMapper;
import com.bory.exchange.mapper.MdExchangeRateSyncDetailMapper;
import com.bory.exchange.mapper.MdExchangeRateSyncMapper;
import com.bory.exchange.provider.ExchangeRateApiResult;
import com.bory.exchange.provider.impl.FrankfurterExchangeRateProvider;
import com.bory.exchange.service.ICurrencyService;
import com.bory.exchange.service.IExchangeRateSyncService;
import com.bory.exchange.service.impl.CurrencyServiceImpl;
import com.bory.exchange.service.impl.ExchangeRateServiceImpl;
import com.bory.exchange.service.impl.ExchangeRateSyncServiceImpl;
import com.bory.exchange.task.ExchangeRateSyncScheduler;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.context.SecurityContextHolder;

/**
 * C-04 切片：汇率/币种链路的静默兜底改为带上下文与异常堆栈的 warn，业务返回与异常语义不变。
 */
class ExchangeRateExceptionLoggingTest
{
    @AfterEach
    void tearDown()
    {
        SecurityContextHolder.clearContext();
    }

    @Test
    @DisplayName("币种更新无登录态：审计人仍回退 SYSTEM，日志带异常堆栈")
    void currencyUpdateLogsOperatorFallback() throws Exception
    {
        MdCurrencyMapper mapper = mock(MdCurrencyMapper.class);
        MdCurrency existing = new MdCurrency();
        existing.setId(1L);
        existing.setCurrencyCode("USD");
        MdCurrency update = new MdCurrency();
        update.setId(1L);
        update.setRemark("测试备注");
        when(mapper.selectById(1L)).thenReturn(existing);

        CurrencyServiceImpl service = new CurrencyServiceImpl();
        inject(service, "currencyMapper", mapper);

        ListAppender<ILoggingEvent> appender = attach(CurrencyServiceImpl.class);
        try
        {
            SecurityContextHolder.clearContext();
            service.updateCurrency(update);
        }
        finally
        {
            detach(CurrencyServiceImpl.class, appender);
        }

        verify(mapper).updateById(existing);
        assertEquals("SYSTEM", existing.getUpdateBy());
        ILoggingEvent event = find(appender, "币种更新审计人回退为 SYSTEM");
        assertNotNull(event);
        assertNotNull(event.getThrowableProxy());
    }

    @Test
    @DisplayName("汇率定时任务异常：仍不向外抛错，warn 日志带触发标识与异常堆栈")
    void schedulerFailureLogsThrowable() throws Exception
    {
        IExchangeRateSyncService syncService = mock(IExchangeRateSyncService.class);
        ExchangeRateProperties properties = new ExchangeRateProperties();
        properties.setSchedulerEnabled(true);
        ExchangeRateSyncScheduler scheduler = new ExchangeRateSyncScheduler();
        inject(scheduler, "syncService", syncService);
        inject(scheduler, "properties", properties);
        doThrow(new IllegalStateException("同步服务不可用")).when(syncService).sync("SCHEDULED");

        ListAppender<ILoggingEvent> appender = attach(ExchangeRateSyncScheduler.class);
        try
        {
            scheduler.dailySync();
        }
        finally
        {
            detach(ExchangeRateSyncScheduler.class, appender);
        }

        ILoggingEvent event = find(appender, "定时汇率同步未完成");
        assertNotNull(event);
        assertTrue(event.getFormattedMessage().contains("SCHEDULED"));
        assertNotNull(event.getThrowableProxy());
        assertTrue(event.getThrowableProxy().getMessage().contains("同步服务不可用"));
    }

    @Test
    @DisplayName("同步状态查询解析数据源异常：仍返回空数据源，日志带异常堆栈")
    void statusProviderResolutionLogsThrowable() throws Exception
    {
        ExchangeRateSyncServiceImpl service = new ExchangeRateSyncServiceImpl();
        MdExchangeRateSyncMapper syncMapper = mock(MdExchangeRateSyncMapper.class);
        MdExchangeRateSyncDetailMapper detailMapper = mock(MdExchangeRateSyncDetailMapper.class);
        MdExchangeRateProviderMapper providerMapper = mock(MdExchangeRateProviderMapper.class);
        ICurrencyService currencyService = mock(ICurrencyService.class);
        when(providerMapper.selectByCode(anyString())).thenThrow(new IllegalStateException("数据源查询失败"));
        when(currencyService.selectEnabledList()).thenReturn(List.of());
        inject(service, "syncMapper", syncMapper);
        inject(service, "syncDetailMapper", detailMapper);
        inject(service, "providerMapper", providerMapper);
        inject(service, "exchangeRateMapper", mock(MdExchangeRateMapper.class));
        inject(service, "currencyService", currencyService);
        inject(service, "properties", new ExchangeRateProperties());

        ListAppender<ILoggingEvent> appender = attach(ExchangeRateSyncServiceImpl.class);
        SyncStatusVO status;
        try
        {
            status = service.getStatus();
        }
        finally
        {
            detach(ExchangeRateSyncServiceImpl.class, appender);
        }

        assertNull(status.getProviderCode());
        assertNull(status.getLastSuccess());
        ILoggingEvent event = find(appender, "解析汇率数据源配置失败");
        assertNotNull(event);
        assertNotNull(event.getThrowableProxy());
        assertTrue(event.getThrowableProxy().getMessage().contains("数据源查询失败"));
    }

    @Test
    @DisplayName("汇率缓存脏值：仍回源数据库，warn 日志带缓存键与异常堆栈")
    void corruptedRateCacheLogsThrowableAndFallsBack() throws Exception
    {
        ExchangeRateServiceImpl service = new ExchangeRateServiceImpl();
        MdExchangeRateMapper rateMapper = mock(MdExchangeRateMapper.class);
        RedisCache redisCache = mock(RedisCache.class);
        ICurrencyService currencyService = mock(ICurrencyService.class);
        MdCurrency usd = new MdCurrency();
        usd.setCurrencyCode("USD");
        usd.setStatus(ExchangeRateConstants.FLAG_YES);
        when(currencyService.requireByCode("USD")).thenReturn(usd);
        when(redisCache.getCacheObject(anyString())).thenReturn("not-a-number");
        inject(service, "exchangeRateMapper", rateMapper);
        inject(service, "currencyService", currencyService);
        inject(service, "properties", new ExchangeRateProperties());
        inject(service, "redisCache", redisCache);

        ListAppender<ILoggingEvent> appender = attach(ExchangeRateServiceImpl.class);
        try
        {
            ServiceException failure = assertThrows(ServiceException.class,
                    () -> service.getRate("USD", "CNY", "DAILY", LocalDate.now(), "FRANKFURTER"));
            assertTrue(failure.getMessage().contains("未找到 USD"));
        }
        finally
        {
            detach(ExchangeRateServiceImpl.class, appender);
        }

        ILoggingEvent event = find(appender, "汇率缓存值异常，回源数据库");
        assertNotNull(event);
        assertTrue(event.getFormattedMessage().contains("not-a-number"));
        assertNotNull(event.getThrowableProxy());
        assertEquals(NumberFormatException.class.getName(), event.getThrowableProxy().getClassName());
    }

    @Test
    @DisplayName("数据源 request_config 非法 JSON：仍按默认参数名调用，warn 日志带异常堆栈")
    void invalidRequestConfigLogsThrowableAndUsesDefaultParams() throws Exception
    {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/latest", exchange -> {
            byte[] body = "{\"base\":\"USD\",\"date\":\"2026-12-17\",\"rates\":{\"CNY\":7.10}}"
                    .getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, body.length);
            try (OutputStream os = exchange.getResponseBody())
            {
                os.write(body);
            }
        });
        server.start();

        FrankfurterExchangeRateProvider provider = new FrankfurterExchangeRateProvider();
        ExchangeRateProperties properties = new ExchangeRateProperties();
        properties.setConnectTimeoutSeconds(2);
        inject(provider, "properties", properties);

        MdExchangeRateProvider config = new MdExchangeRateProvider();
        config.setProviderCode("FRANKFURTER");
        config.setApiBaseUrl("http://127.0.0.1:" + server.getAddress().getPort());
        config.setApiBaseCurrency("USD");
        config.setApiPath("/latest");
        config.setRequestConfig("{not-json");
        config.setTimeoutSeconds(2);

        ListAppender<ILoggingEvent> appender = attach(FrankfurterExchangeRateProvider.class);
        ExchangeRateApiResult result;
        try
        {
            result = provider.fetchLatest(config, new ArrayList<>(List.of("CNY")));
        }
        finally
        {
            detach(FrankfurterExchangeRateProvider.class, appender);
            server.stop(0);
        }

        assertEquals(0, new BigDecimal("7.10").compareTo(result.getRates().get("CNY")));
        ILoggingEvent event = find(appender, "request_config 不是合法 JSON");
        assertNotNull(event);
        assertTrue(event.getFormattedMessage().contains("FRANKFURTER"));
        assertNotNull(event.getThrowableProxy());
    }

    private static ListAppender<ILoggingEvent> attach(Class<?> loggerClass)
    {
        Logger logger = (Logger) LoggerFactory.getLogger(loggerClass);
        ListAppender<ILoggingEvent> appender = new ListAppender<>();
        appender.start();
        logger.addAppender(appender);
        return appender;
    }

    private static void detach(Class<?> loggerClass, ListAppender<ILoggingEvent> appender)
    {
        ((Logger) LoggerFactory.getLogger(loggerClass)).detachAppender(appender);
        appender.stop();
    }

    private static ILoggingEvent find(ListAppender<ILoggingEvent> appender, String messagePart)
    {
        return appender.list.stream()
                .filter(event -> event.getFormattedMessage().contains(messagePart))
                .findFirst().orElse(null);
    }

    private static void inject(Object target, String fieldName, Object value) throws Exception
    {
        Field field = target.getClass().getDeclaredField(fieldName);
        field.setAccessible(true);
        field.set(target, value);
    }
}
