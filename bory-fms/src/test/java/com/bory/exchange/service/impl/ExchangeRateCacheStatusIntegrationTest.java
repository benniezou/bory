package com.bory.exchange.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.lang.reflect.Field;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;

import com.bory.common.core.redis.RedisCache;
import com.bory.common.exception.ServiceException;
import com.bory.exchange.config.ExchangeRateProperties;
import com.bory.exchange.constant.ExchangeRateConstants;
import com.bory.exchange.domain.MdCurrency;
import com.bory.exchange.domain.MdExchangeRate;
import com.bory.exchange.mapper.MdCurrencyMapper;
import com.bory.exchange.mapper.MdExchangeRateMapper;
import com.bory.exchange.service.IExchangeRateService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;

/**
 * N-222：币种停用后刷新缓存版本，下一次取数必须未命中缓存并因停用被拒。
 */
class ExchangeRateCacheStatusIntegrationTest
{
    private static final LocalDate BUSINESS_DATE = LocalDate.of(2026, 12, 23);

    @Test
    @DisplayName("停用币种后旧缓存不再命中，取数抛已停用")
    @SuppressWarnings("unchecked")
    void disablingCurrencyEvictsCachedRateAndNextLookupRejects() throws Exception
    {
        MdCurrencyMapper currencyMapper = mock(MdCurrencyMapper.class);
        MdCurrency usd = new MdCurrency();
        usd.setId(1L);
        usd.setCurrencyCode("USD");
        usd.setStatus(ExchangeRateConstants.FLAG_YES);
        usd.setMinorUnit(2);
        when(currencyMapper.selectByCode("USD")).thenReturn(usd);
        when(currencyMapper.selectById(1L)).thenReturn(usd);
        when(currencyMapper.updateById(usd)).thenReturn(1);

        CurrencyServiceImpl currencyService = new CurrencyServiceImpl();
        inject(currencyService, "currencyMapper", currencyMapper);

        MdExchangeRateMapper rateMapper = mock(MdExchangeRateMapper.class);
        MdExchangeRate rate = new MdExchangeRate();
        rate.setCurrencyCode("USD");
        rate.setBaseCurrencyCode("CNY");
        rate.setRateType("DAILY");
        rate.setProviderCode("FRANKFURTER");
        rate.setEffectiveDate(BUSINESS_DATE);
        rate.setExchangeRate(new BigDecimal("7.10"));
        rate.setStatus(ExchangeRateConstants.FLAG_YES);
        when(rateMapper.selectEffectiveRate("USD", "CNY", "DAILY", BUSINESS_DATE, null)).thenReturn(rate);

        Map<String, Object> redisStore = new HashMap<>();
        RedisCache redisCache = mock(RedisCache.class);
        when(redisCache.getCacheObject(anyString()))
                .thenAnswer(invocation -> redisStore.get(invocation.getArgument(0, String.class)));
        doAnswer(invocation -> {
            redisStore.put(invocation.getArgument(0, String.class), invocation.getArgument(1));
            return null;
        }).when(redisCache).setCacheObject(anyString(), any(), anyInt(), any(TimeUnit.class));

        ExchangeRateServiceImpl rateService = new ExchangeRateServiceImpl();
        inject(rateService, "exchangeRateMapper", rateMapper);
        inject(rateService, "currencyService", currencyService);
        inject(rateService, "properties", new ExchangeRateProperties());
        inject(rateService, "redisCache", redisCache);

        ObjectProvider<IExchangeRateService> provider = mock(ObjectProvider.class);
        when(provider.getIfAvailable()).thenReturn(rateService);
        inject(currencyService, "exchangeRateServiceProvider", provider);

        BigDecimal first = rateService.getRate("USD", null, "DAILY", BUSINESS_DATE, null);
        assertEquals(0, new BigDecimal("7.10").compareTo(first));
        verify(rateMapper, times(1)).selectEffectiveRate("USD", "CNY", "DAILY", BUSINESS_DATE, null);

        MdCurrency update = new MdCurrency();
        update.setId(1L);
        update.setStatus(ExchangeRateConstants.FLAG_NO);
        currencyService.updateCurrency(update);
        assertEquals(ExchangeRateConstants.FLAG_NO, usd.getStatus());
        verify(currencyMapper).updateById(usd);

        ServiceException failure = assertThrows(ServiceException.class,
                () -> rateService.getRate("USD", null, "DAILY", BUSINESS_DATE, null));

        assertTrue(failure.getMessage().contains("已停用"));
        verify(rateMapper, times(1)).selectEffectiveRate("USD", "CNY", "DAILY", BUSINESS_DATE, null);
    }

    private static void inject(Object target, String fieldName, Object value) throws Exception
    {
        Field field = target.getClass().getDeclaredField(fieldName);
        field.setAccessible(true);
        field.set(target, value);
    }
}
