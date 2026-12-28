package com.bory.exchange.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.lang.reflect.Field;
import java.math.BigDecimal;
import java.time.LocalDate;

import com.bory.common.core.redis.RedisCache;
import com.bory.common.exception.ServiceException;
import com.bory.exchange.config.ExchangeRateProperties;
import com.bory.exchange.constant.ExchangeRateConstants;
import com.bory.exchange.domain.MdCurrency;
import com.bory.exchange.domain.MdExchangeRate;
import com.bory.exchange.domain.dto.ExchangeRateConvertRequest;
import com.bory.exchange.mapper.MdExchangeRateMapper;
import com.bory.exchange.service.ICurrencyService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * N-222：停用币种不得再进入取数/换算，校验落在三条路径共同下游 selectEffectiveRate。
 */
class ExchangeRateServiceCurrencyStatusTest
{
    private static final LocalDate BUSINESS_DATE = LocalDate.of(2026, 12, 23);

    private ExchangeRateServiceImpl service;

    private MdExchangeRateMapper rateMapper;

    private ICurrencyService currencyService;

    @BeforeEach
    void setUp() throws Exception
    {
        service = new ExchangeRateServiceImpl();
        rateMapper = mock(MdExchangeRateMapper.class);
        currencyService = mock(ICurrencyService.class);
        RedisCache redisCache = mock(RedisCache.class);
        when(redisCache.getCacheObject(anyString())).thenReturn(null);

        inject(service, "exchangeRateMapper", rateMapper);
        inject(service, "currencyService", currencyService);
        inject(service, "properties", new ExchangeRateProperties());
        inject(service, "redisCache", redisCache);
    }

    @Test
    @DisplayName("getRate 对停用币种抛已停用，不读取汇率档案")
    void getRateRejectsDisabledCurrency()
    {
        when(currencyService.requireByCode("USD")).thenReturn(currency("USD", ExchangeRateConstants.FLAG_NO));
        when(rateMapper.selectEffectiveRate("USD", "CNY", "DAILY", BUSINESS_DATE, "FRANKFURTER"))
                .thenReturn(rate());

        ServiceException failure = assertThrows(ServiceException.class,
                () -> service.getRate("USD", "CNY", "DAILY", BUSINESS_DATE, "FRANKFURTER"));

        assertTrue(failure.getMessage().contains("已停用"));
        verifyNoInteractions(rateMapper);
    }

    @Test
    @DisplayName("convertFromCny 对停用币种同样抛已停用")
    void convertFromCnyRejectsDisabledCurrency()
    {
        when(currencyService.requireByCode("USD")).thenReturn(currency("USD", ExchangeRateConstants.FLAG_NO));
        when(rateMapper.selectEffectiveRate("USD", "CNY", "DAILY", BUSINESS_DATE, null)).thenReturn(rate());

        ServiceException failure = assertThrows(ServiceException.class,
                () -> service.convertFromCny("USD", new BigDecimal("100"), BUSINESS_DATE, "DAILY"));

        assertTrue(failure.getMessage().contains("已停用"));
        verifyNoInteractions(rateMapper);
    }

    @Test
    @DisplayName("直连 selectEffectiveRate 的成本路径也拦截停用币种")
    void selectEffectiveRateRejectsDisabledCurrencyForCostPath()
    {
        when(currencyService.requireByCode("USD")).thenReturn(currency("USD", ExchangeRateConstants.FLAG_NO));
        when(rateMapper.selectEffectiveRate("USD", "CNY", "DAILY", BUSINESS_DATE, null)).thenReturn(rate());

        ServiceException failure = assertThrows(ServiceException.class,
                () -> service.selectEffectiveRate("USD", "CNY", "DAILY", BUSINESS_DATE, null));

        assertTrue(failure.getMessage().contains("已停用"));
        verifyNoInteractions(rateMapper);
    }

    @Test
    @DisplayName("本位币短路不经过停用校验，不拦截 CNY 自身")
    void getRateBaseCurrencyShortCircuitSkipsCurrencyStatusCheck()
    {
        when(currencyService.requireByCode("CNY")).thenReturn(currency("CNY", ExchangeRateConstants.FLAG_NO));

        BigDecimal result = service.getRate("CNY", "CNY", "DAILY", BUSINESS_DATE, null);

        assertEquals(new BigDecimal("1.00"), result);
        verifyNoInteractions(currencyService);
        verifyNoInteractions(rateMapper);
    }

    @Test
    @DisplayName("convertToCny 保留自身停用文案")
    void convertToCnyKeepsOwnDisabledMessage()
    {
        when(currencyService.requireByCode("USD")).thenReturn(currency("USD", ExchangeRateConstants.FLAG_NO));
        ExchangeRateConvertRequest request = new ExchangeRateConvertRequest();
        request.setCurrencyCode("USD");
        request.setAmount(new BigDecimal("100"));
        request.setEffectiveDate(BUSINESS_DATE);

        ServiceException failure = assertThrows(ServiceException.class,
                () -> service.convertToCny(request));

        assertEquals("币种 USD 已停用，不允许用于新业务换算", failure.getMessage());
        verifyNoInteractions(rateMapper);
    }

    private MdCurrency currency(String code, int status)
    {
        MdCurrency currency = new MdCurrency();
        currency.setCurrencyCode(code);
        currency.setStatus(status);
        currency.setMinorUnit(2);
        return currency;
    }

    private MdExchangeRate rate()
    {
        MdExchangeRate rate = new MdExchangeRate();
        rate.setId(701L);
        rate.setCurrencyCode("USD");
        rate.setBaseCurrencyCode("CNY");
        rate.setRateType("DAILY");
        rate.setProviderCode("FRANKFURTER");
        rate.setEffectiveDate(BUSINESS_DATE);
        rate.setExchangeRate(new BigDecimal("7.10"));
        rate.setStatus(ExchangeRateConstants.FLAG_YES);
        return rate;
    }

    private static void inject(Object target, String fieldName, Object value) throws Exception
    {
        Field field = target.getClass().getDeclaredField(fieldName);
        field.setAccessible(true);
        field.set(target, value);
    }
}
