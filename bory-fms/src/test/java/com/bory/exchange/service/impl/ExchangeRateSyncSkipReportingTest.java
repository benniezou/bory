package com.bory.exchange.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.same;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.lang.reflect.Field;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import com.bory.exchange.config.ExchangeRateProperties;
import com.bory.exchange.constant.ExchangeRateConstants;
import com.bory.exchange.domain.MdCurrency;
import com.bory.exchange.domain.MdExchangeRate;
import com.bory.exchange.domain.MdExchangeRateProvider;
import com.bory.exchange.domain.MdExchangeRateSync;
import com.bory.exchange.domain.MdExchangeRateSyncDetail;
import com.bory.exchange.domain.vo.SyncStatusVO;
import com.bory.exchange.mapper.MdExchangeRateMapper;
import com.bory.exchange.mapper.MdExchangeRateProviderMapper;
import com.bory.exchange.mapper.MdExchangeRateSyncDetailMapper;
import com.bory.exchange.mapper.MdExchangeRateSyncMapper;
import com.bory.exchange.provider.ExchangeRateApiResult;
import com.bory.exchange.provider.ExchangeRateProvider;
import com.bory.exchange.service.ExchangeRateNormalizer;
import com.bory.exchange.service.ICurrencyService;
import com.bory.exchange.service.IExchangeRateService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.AbstractPlatformTransactionManager;
import org.springframework.transaction.support.DefaultTransactionStatus;

/**
 * N-223②：同步必须把「新增」与「幂等跳过」分开，全部跳过不得触发缓存失效，
 * 同步状态快照要能区分「全跳过」并给出表内最近实际写入日期。
 */
class ExchangeRateSyncSkipReportingTest
{
    private static final Long BATCH_ID = 9101L;

    private static final LocalDate RATE_DATE = LocalDate.of(2026, 12, 12);

    private MdExchangeRateMapper exchangeRateMapper;

    private MdExchangeRateSyncMapper syncMapper;

    private MdExchangeRateSyncDetailMapper syncDetailMapper;

    private MdExchangeRateProviderMapper providerMapper;

    private ExchangeRateStore store;

    private IExchangeRateService exchangeRateService;

    private ICurrencyService currencyService;

    private ExchangeRateSyncServiceImpl service;

    @BeforeEach
    void setUp() throws Exception
    {
        exchangeRateMapper = mock(MdExchangeRateMapper.class);
        syncMapper = mock(MdExchangeRateSyncMapper.class);
        syncDetailMapper = mock(MdExchangeRateSyncDetailMapper.class);
        providerMapper = mock(MdExchangeRateProviderMapper.class);
        store = mock(ExchangeRateStore.class);
        exchangeRateService = mock(IExchangeRateService.class);
        currencyService = mock(ICurrencyService.class);
        ExchangeRateProvider adapter = mock(ExchangeRateProvider.class);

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
        when(adapter.fetchLatest(any(), any())).thenReturn(apiResult());
        when(currencyService.selectEnabledList())
                .thenReturn(List.of(currency("USD"), currency("EUR"), currency("CNY")));

        when(syncMapper.selectRunningBatch()).thenReturn(null);
        when(syncMapper.insert(any(MdExchangeRateSync.class))).thenAnswer(invocation -> {
            MdExchangeRateSync batch = invocation.getArgument(0);
            batch.setId(BATCH_ID);
            return 1;
        });
        when(syncMapper.updateById(any(MdExchangeRateSync.class))).thenReturn(1);
        when(exchangeRateMapper.selectOne(any())).thenReturn(null);

        service = new ExchangeRateSyncServiceImpl();
        inject("exchangeRateMapper", exchangeRateMapper);
        inject("syncMapper", syncMapper);
        inject("syncDetailMapper", syncDetailMapper);
        inject("providerMapper", providerMapper);
        inject("store", store);
        inject("normalizer", new ExchangeRateNormalizer());
        inject("currencyService", currencyService);
        inject("exchangeRateService", exchangeRateService);
        inject("properties", properties);
        inject("stringRedisTemplate", redisTemplate);
        inject("transactionManager", new NoopTransactionManager());
        inject("providers", List.of(adapter));
    }

    @Test
    void allSkippedBatchDoesNotEvictCacheAndKeepsSkippedDetails()
    {
        MdExchangeRate existing = existingRate();
        when(exchangeRateMapper.selectOne(any())).thenReturn(existing);

        MdExchangeRateSync batch = service.sync("MANUAL");

        assertEquals(ExchangeRateConstants.SYNC_SUCCESS, batch.getSyncStatus());
        assertEquals(2, batch.getSuccessCount());
        assertEquals(0, batch.getFailureCount());
        verify(exchangeRateService, never()).evictCache();
        verify(store, never()).insertRateWithDetail(any(), any());

        ArgumentCaptor<MdExchangeRateSyncDetail> detailCaptor = ArgumentCaptor.forClass(MdExchangeRateSyncDetail.class);
        verify(store, times(2)).refreshLatestWithDetail(same(existing), detailCaptor.capture());
        List<MdExchangeRateSyncDetail> details = detailCaptor.getAllValues();
        assertEquals(Set.of("USD", "EUR"),
                details.stream().map(MdExchangeRateSyncDetail::getCurrencyCode).collect(Collectors.toSet()));
        for (MdExchangeRateSyncDetail detail : details)
        {
            assertEquals(ExchangeRateConstants.RESULT_SKIPPED, detail.getResultStatus());
            assertEquals(RATE_DATE, detail.getEffectiveDate());
            assertTrue(detail.getErrorMessage().contains("按幂等跳过"));
        }
    }

    @Test
    void allSkippedStatusReportsSkippedOnlyAndLastWrittenDate()
    {
        MdExchangeRate existing = existingRate();
        when(exchangeRateMapper.selectOne(any())).thenReturn(existing);
        MdExchangeRateSync batch = service.sync("MANUAL");

        ArgumentCaptor<MdExchangeRateSyncDetail> detailCaptor = ArgumentCaptor.forClass(MdExchangeRateSyncDetail.class);
        verify(store, times(2)).refreshLatestWithDetail(same(existing), detailCaptor.capture());
        List<MdExchangeRateSyncDetail> details = new ArrayList<>(detailCaptor.getAllValues());
        LocalDate lastWritten = LocalDate.of(2026, 12, 10);
        when(syncMapper.selectLatestBatch()).thenReturn(batch);
        when(syncDetailMapper.selectBySyncId(BATCH_ID)).thenReturn(details);
        when(exchangeRateMapper.selectMaxEffectiveDate()).thenReturn(lastWritten);

        SyncStatusVO status = service.getStatus();

        assertEquals(Boolean.TRUE, status.getSkippedOnly());
        assertEquals(lastWritten, status.getLastWrittenDate());
        assertEquals(batch, status.getLatestBatch());
        assertEquals(details, status.getLatestDetails());
    }

    @Test
    void writtenBatchEvictsCacheAndIsNotSkippedOnly()
    {
        MdExchangeRateSync batch = service.sync("MANUAL");

        verify(exchangeRateService).evictCache();
        verify(store, never()).refreshLatestWithDetail(any(), any());
        ArgumentCaptor<MdExchangeRateSyncDetail> detailCaptor = ArgumentCaptor.forClass(MdExchangeRateSyncDetail.class);
        verify(store, times(2)).insertRateWithDetail(any(), detailCaptor.capture());
        List<MdExchangeRateSyncDetail> details = new ArrayList<>(detailCaptor.getAllValues());
        assertEquals(Set.of("USD", "EUR"),
                details.stream().map(MdExchangeRateSyncDetail::getCurrencyCode).collect(Collectors.toSet()));
        for (MdExchangeRateSyncDetail detail : details)
        {
            assertEquals(ExchangeRateConstants.RESULT_SUCCESS, detail.getResultStatus());
        }

        when(syncMapper.selectLatestBatch()).thenReturn(batch);
        when(syncDetailMapper.selectBySyncId(BATCH_ID)).thenReturn(details);
        when(exchangeRateMapper.selectMaxEffectiveDate()).thenReturn(RATE_DATE);

        SyncStatusVO status = service.getStatus();

        assertEquals(Boolean.FALSE, status.getSkippedOnly());
        assertEquals(RATE_DATE, status.getLastWrittenDate());
    }

    @Test
    void mixedBatchEvictsOnceAndIsNotSkippedOnly()
    {
        MdExchangeRate existing = existingRate();
        when(exchangeRateMapper.selectOne(any())).thenReturn(existing).thenReturn(null);

        MdExchangeRateSync batch = service.sync("MANUAL");

        assertEquals(2, batch.getSuccessCount());
        verify(exchangeRateService).evictCache();
        ArgumentCaptor<MdExchangeRateSyncDetail> skippedCaptor =
                ArgumentCaptor.forClass(MdExchangeRateSyncDetail.class);
        ArgumentCaptor<MdExchangeRateSyncDetail> writtenCaptor =
                ArgumentCaptor.forClass(MdExchangeRateSyncDetail.class);
        verify(store).refreshLatestWithDetail(same(existing), skippedCaptor.capture());
        verify(store).insertRateWithDetail(any(), writtenCaptor.capture());
        List<MdExchangeRateSyncDetail> details = List.of(skippedCaptor.getValue(), writtenCaptor.getValue());
        assertEquals(Set.of(ExchangeRateConstants.RESULT_SKIPPED, ExchangeRateConstants.RESULT_SUCCESS),
                details.stream().map(MdExchangeRateSyncDetail::getResultStatus).collect(Collectors.toSet()));

        when(syncMapper.selectLatestBatch()).thenReturn(batch);
        when(syncDetailMapper.selectBySyncId(BATCH_ID)).thenReturn(new ArrayList<>(details));
        when(exchangeRateMapper.selectMaxEffectiveDate()).thenReturn(RATE_DATE);

        SyncStatusVO status = service.getStatus();

        assertEquals(Boolean.FALSE, status.getSkippedOnly());
        assertEquals(RATE_DATE, status.getLastWrittenDate());
    }

    @Test
    void statusWithoutLatestBatchHasNullLastWrittenDateAndIsNotSkippedOnly()
    {
        when(syncMapper.selectLatestBatch()).thenReturn(null);
        when(exchangeRateMapper.selectMaxEffectiveDate()).thenReturn(null);

        SyncStatusVO status = service.getStatus();

        assertNull(status.getLatestBatch());
        assertNull(status.getLatestDetails());
        assertEquals(Boolean.FALSE, status.getSkippedOnly());
        assertNull(status.getLastWrittenDate());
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

    private MdExchangeRate existingRate()
    {
        MdExchangeRate existing = new MdExchangeRate();
        existing.setId(501L);
        existing.setCurrencyCode("USD");
        existing.setBaseCurrencyCode("CNY");
        existing.setRateType("DAILY");
        existing.setProviderCode("FRANKFURTER");
        existing.setEffectiveDate(RATE_DATE);
        existing.setExchangeRate(new BigDecimal("7.10"));
        existing.setStatus(ExchangeRateConstants.FLAG_YES);
        return existing;
    }

    private ExchangeRateApiResult apiResult()
    {
        ExchangeRateApiResult result = new ExchangeRateApiResult();
        result.setProviderCode("FRANKFURTER");
        result.setBaseCurrency("USD");
        result.setEffectiveDate(RATE_DATE);
        Map<String, BigDecimal> rates = new LinkedHashMap<>();
        rates.put("CNY", new BigDecimal("7.10"));
        rates.put("USD", BigDecimal.ONE);
        rates.put("EUR", new BigDecimal("0.90"));
        result.setRates(rates);
        return result;
    }

    private static final class NoopTransactionManager extends AbstractPlatformTransactionManager
    {
        @Override
        protected Object doGetTransaction()
        {
            return new Object();
        }

        @Override
        protected void doBegin(Object transaction, TransactionDefinition definition)
        {
        }

        @Override
        protected void doCommit(DefaultTransactionStatus status)
        {
        }

        @Override
        protected void doRollback(DefaultTransactionStatus status)
        {
        }
    }
}
