package com.bory.exchange.service.impl;

import java.lang.reflect.Field;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.exchange.config.ExchangeRateProperties;
import com.bory.exchange.constant.ExchangeRateConstants;
import com.bory.exchange.domain.MdCurrency;
import com.bory.exchange.domain.MdExchangeRate;
import com.bory.exchange.domain.MdExchangeRateProvider;
import com.bory.exchange.domain.MdExchangeRateSync;
import com.bory.exchange.domain.MdExchangeRateSyncDetail;
import com.bory.exchange.mapper.MdExchangeRateMapper;
import com.bory.exchange.mapper.MdExchangeRateProviderMapper;
import com.bory.exchange.mapper.MdExchangeRateSyncDetailMapper;
import com.bory.exchange.mapper.MdExchangeRateSyncMapper;
import com.bory.exchange.provider.ExchangeRateApiResult;
import com.bory.exchange.provider.ExchangeRateProvider;
import com.bory.exchange.service.ExchangeRateNormalizer;
import com.bory.exchange.service.ICurrencyService;
import com.bory.exchange.service.IExchangeRateService;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.AbstractPlatformTransactionManager;
import org.springframework.transaction.support.DefaultTransactionStatus;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * 汇率同步的事务边界：外部 HTTP 拉取不得占用事务连接，RUNNING 批次要在拉取前提交可见，
 * 逐币种写入由 {@link ExchangeRateStore} 各自独立事务完成（单币种失败不拖垮整批）。
 */
class ExchangeRateSyncTransactionScopeTest
{
    private static final Long BATCH_ID = 9001L;

    private MdExchangeRateMapper exchangeRateMapper;

    private MdExchangeRateSyncMapper syncMapper;

    private MdExchangeRateSyncDetailMapper syncDetailMapper;

    private MdExchangeRateProviderMapper providerMapper;

    private ExchangeRateStore store;

    private ExchangeRateProvider adapter;

    private RecordingTransactionManager transactionManager;

    private ExchangeRateSyncServiceImpl service;

    private final AtomicBoolean transactionActiveAtFetch = new AtomicBoolean(true);

    private final AtomicBoolean transactionActiveAtRateWrite = new AtomicBoolean(true);

    @BeforeEach
    void setUp() throws Exception
    {
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        TableInfoHelper.initTableInfo(assistant, MdExchangeRate.class);

        exchangeRateMapper = mock(MdExchangeRateMapper.class);
        syncMapper = mock(MdExchangeRateSyncMapper.class);
        syncDetailMapper = mock(MdExchangeRateSyncDetailMapper.class);
        providerMapper = mock(MdExchangeRateProviderMapper.class);
        store = mock(ExchangeRateStore.class);
        adapter = mock(ExchangeRateProvider.class);
        transactionManager = new RecordingTransactionManager();

        StringRedisTemplate redisTemplate = mock(StringRedisTemplate.class);
        ValueOperations<String, String> valueOperations = mock(ValueOperations.class);
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.setIfAbsent(anyString(), anyString(), any(Duration.class))).thenReturn(true);

        ExchangeRateProperties properties = mock(ExchangeRateProperties.class);
        when(properties.getProviderCode()).thenReturn("FRANKFURTER");
        when(properties.getBaseCurrency()).thenReturn("CNY");
        when(properties.getRateType()).thenReturn("DAILY");

        when(providerMapper.selectByCode(anyString())).thenReturn(providerConfig());
        when(adapter.getCode()).thenReturn("FRANKFURTER");
        when(adapter.fetchLatest(any(), any())).thenAnswer(invocation -> {
            transactionActiveAtFetch.set(TransactionSynchronizationManager.isActualTransactionActive());
            transactionManager.events.add("fetch");
            return apiResult();
        });

        ICurrencyService currencyService = mock(ICurrencyService.class);
        when(currencyService.selectEnabledList())
                .thenReturn(List.of(currency("USD"), currency("EUR"), currency("CNY")));

        when(syncMapper.selectRunningBatch()).thenReturn(null);
        when(syncMapper.insert(any(MdExchangeRateSync.class))).thenAnswer(invocation -> {
            MdExchangeRateSync batch = invocation.getArgument(0);
            batch.setId(BATCH_ID);
            transactionManager.events.add("insert");
            return 1;
        });
        when(syncMapper.updateById(any(MdExchangeRateSync.class))).thenAnswer(invocation -> {
            transactionManager.events.add("update");
            return 1;
        });

        when(exchangeRateMapper.selectOne(any())).thenReturn(null);
        doAnswer(invocation -> {
            transactionManager.events.add("detail");
            return null;
        }).when(store).insertDetail(any(MdExchangeRateSyncDetail.class));
        doAnswer(invocation -> {
            transactionActiveAtRateWrite.set(TransactionSynchronizationManager.isActualTransactionActive());
            return null;
        }).when(store).insertRateWithDetail(any(MdExchangeRate.class), any(MdExchangeRateSyncDetail.class));

        service = new ExchangeRateSyncServiceImpl();
        inject("exchangeRateMapper", exchangeRateMapper);
        inject("syncMapper", syncMapper);
        inject("syncDetailMapper", syncDetailMapper);
        inject("providerMapper", providerMapper);
        inject("store", store);
        inject("normalizer", new ExchangeRateNormalizer());
        inject("currencyService", currencyService);
        inject("exchangeRateService", mock(IExchangeRateService.class));
        inject("properties", properties);
        inject("stringRedisTemplate", redisTemplate);
        inject("transactionManager", transactionManager);
        inject("providers", List.of(adapter));
    }

    @Test
    void fetchRatesRunsOutsideTransaction()
    {
        MdExchangeRateSync batch = service.sync("MANUAL");

        assertEquals(ExchangeRateConstants.SYNC_SUCCESS, batch.getSyncStatus());
        assertFalse(transactionActiveAtFetch.get(), "外部 HTTP 拉取期间不得持有事务连接");
    }

    @Test
    void runningBatchIsCommittedBeforeFetchingRates()
    {
        service.sync("MANUAL");

        List<String> events = transactionManager.events;
        int insert = events.indexOf("insert");
        int fetch = events.indexOf("fetch");
        assertTrue(insert >= 0 && fetch > insert, "RUNNING 批次必须先落库再拉取报价");
        int firstCommit = events.indexOf("commit");
        assertTrue(firstCommit >= 0 && firstCommit < fetch,
                "RUNNING 批次必须先提交，拉取期间其他实例才能看到同步中状态");
    }

    @Test
    void perCurrencyWritesKeepStoreOwnTransaction()
    {
        service.sync("MANUAL");

        assertFalse(transactionActiveAtRateWrite.get(),
                "逐币种写入不得被外层事务吞并，否则单币种失败会拖垮整批");
    }

    @Test
    void fetchFailureMarksBatchFailedAndCommitsFailureDetails()
    {
        when(adapter.fetchLatest(any(), any())).thenThrow(new IllegalStateException("网络不可达"));

        MdExchangeRateSync batch = service.sync("MANUAL");

        assertEquals(ExchangeRateConstants.SYNC_FAILED, batch.getSyncStatus());
        assertEquals(2, batch.getFailureCount());
        assertTrue(batch.getErrorMessage().contains("网络不可达"));

        List<String> events = transactionManager.events;
        int fetch = events.indexOf("fetch");
        int detail = events.indexOf("detail");
        int update = events.indexOf("update");
        int commitAfterUpdate = events.subList(update, events.size()).indexOf("commit") + update;
        assertTrue(detail > fetch && update > detail, "失败明细与批次收敛必须都在拉取失败之后");
        assertTrue(commitAfterUpdate > update, "失败明细与批次状态必须同事务提交");
    }

    @Test
    void perCurrencyFailureLogsThrowableWithBatchAndCurrencyContext()
    {
        ExchangeRateApiResult partial = apiResult();
        partial.getRates().remove("EUR");
        when(adapter.fetchLatest(any(), any())).thenReturn(partial);

        Logger logger = (Logger) LoggerFactory.getLogger(ExchangeRateSyncServiceImpl.class);
        ListAppender<ILoggingEvent> appender = new ListAppender<>();
        appender.start();
        logger.addAppender(appender);
        MdExchangeRateSync batch;
        try
        {
            batch = service.sync("MANUAL");
        }
        finally
        {
            logger.detachAppender(appender);
            appender.stop();
        }

        assertEquals(ExchangeRateConstants.SYNC_PARTIAL, batch.getSyncStatus());
        assertEquals(1, batch.getFailureCount());
        ILoggingEvent event = appender.list.stream()
                .filter(e -> e.getFormattedMessage().contains("汇率同步币种处理失败"))
                .findFirst().orElse(null);
        assertNotNull(event, "逐币种失败应有 warn 日志");
        assertTrue(event.getFormattedMessage().contains(batch.getBatchNo()));
        assertTrue(event.getFormattedMessage().contains("EUR"));
        assertNotNull(event.getThrowableProxy());
    }

    private void inject(String fieldName, Object value) throws Exception
    {
        Field field = ExchangeRateSyncServiceImpl.class.getDeclaredField(fieldName);
        field.setAccessible(true);
        field.set(service, value);
    }

    private MdExchangeRateProvider providerConfig()
    {
        MdExchangeRateProvider config = new MdExchangeRateProvider();
        config.setProviderCode("FRANKFURTER");
        config.setEnabled(ExchangeRateConstants.FLAG_YES);
        return config;
    }

    private MdCurrency currency(String code)
    {
        MdCurrency currency = new MdCurrency();
        currency.setCurrencyCode(code);
        currency.setStatus(ExchangeRateConstants.FLAG_YES);
        return currency;
    }

    private ExchangeRateApiResult apiResult()
    {
        ExchangeRateApiResult result = new ExchangeRateApiResult();
        result.setProviderCode("FRANKFURTER");
        result.setBaseCurrency("USD");
        result.setEffectiveDate(LocalDate.of(2026, 12, 12));
        Map<String, BigDecimal> rates = new LinkedHashMap<>();
        rates.put("CNY", new BigDecimal("7.10"));
        rates.put("USD", BigDecimal.ONE);
        rates.put("EUR", new BigDecimal("0.90"));
        result.setRates(rates);
        return result;
    }

    private static final class RecordingTransactionManager extends AbstractPlatformTransactionManager
    {
        private final List<String> events = new ArrayList<>();

        @Override
        protected Object doGetTransaction()
        {
            return new Object();
        }

        @Override
        protected void doBegin(Object transaction, TransactionDefinition definition)
        {
            events.add("begin");
        }

        @Override
        protected void doCommit(DefaultTransactionStatus status)
        {
            events.add("commit");
        }

        @Override
        protected void doRollback(DefaultTransactionStatus status)
        {
            events.add("rollback");
        }
    }
}
