package com.bory.exchange.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.lang.reflect.Field;

import com.bory.exchange.constant.ExchangeRateConstants;
import com.bory.exchange.domain.MdCurrency;
import com.bory.exchange.mapper.MdCurrencyMapper;
import com.bory.exchange.service.IExchangeRateService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;

/**
 * N-222：币种状态变更成功后必须使汇率缓存失效，避免停用币种继续命中旧缓存。
 */
class CurrencyServiceCacheEvictionTest
{
    private MdCurrencyMapper currencyMapper;

    private IExchangeRateService exchangeRateService;

    private CurrencyServiceImpl service;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() throws Exception
    {
        currencyMapper = mock(MdCurrencyMapper.class);
        exchangeRateService = mock(IExchangeRateService.class);
        ObjectProvider<IExchangeRateService> provider = mock(ObjectProvider.class);
        when(provider.getIfAvailable()).thenReturn(exchangeRateService);

        service = new CurrencyServiceImpl();
        inject(service, "currencyMapper", currencyMapper);
        inject(service, "exchangeRateServiceProvider", provider);
    }

    @Test
    @DisplayName("币种状态变更成功后刷新汇率缓存版本")
    void statusChangeEvictsExchangeRateCache()
    {
        MdCurrency existing = existingCurrency();
        when(currencyMapper.selectById(1L)).thenReturn(existing);
        MdCurrency update = new MdCurrency();
        update.setId(1L);
        update.setStatus(ExchangeRateConstants.FLAG_NO);

        service.updateCurrency(update);

        assertEquals(ExchangeRateConstants.FLAG_NO, existing.getStatus());
        verify(currencyMapper).updateById(existing);
        verify(exchangeRateService).evictCache();
    }

    @Test
    @DisplayName("仅修改备注不刷新汇率缓存")
    void remarkOnlyUpdateDoesNotEvictExchangeRateCache()
    {
        MdCurrency existing = existingCurrency();
        when(currencyMapper.selectById(1L)).thenReturn(existing);
        MdCurrency update = new MdCurrency();
        update.setId(1L);
        update.setRemark("仅改备注");

        service.updateCurrency(update);

        verify(currencyMapper).updateById(existing);
        verify(exchangeRateService, never()).evictCache();
    }

    @Test
    @DisplayName("提交相同状态值不刷新汇率缓存")
    void sameStatusUpdateDoesNotEvictExchangeRateCache()
    {
        MdCurrency existing = existingCurrency();
        when(currencyMapper.selectById(1L)).thenReturn(existing);
        MdCurrency update = new MdCurrency();
        update.setId(1L);
        update.setStatus(ExchangeRateConstants.FLAG_YES);

        service.updateCurrency(update);

        verify(currencyMapper).updateById(existing);
        verify(exchangeRateService, never()).evictCache();
    }

    private MdCurrency existingCurrency()
    {
        MdCurrency existing = new MdCurrency();
        existing.setId(1L);
        existing.setCurrencyCode("USD");
        existing.setStatus(ExchangeRateConstants.FLAG_YES);
        return existing;
    }

    private static void inject(Object target, String fieldName, Object value) throws Exception
    {
        Field field = target.getClass().getDeclaredField(fieldName);
        field.setAccessible(true);
        field.set(target, value);
    }
}
