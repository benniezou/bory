package com.bory.exchange.service.impl;

import java.util.List;
import java.util.Objects;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.SecurityUtils;
import com.bory.common.utils.StringUtils;
import com.bory.exchange.constant.ExchangeRateConstants;
import com.bory.exchange.domain.MdCurrency;
import com.bory.exchange.mapper.MdCurrencyMapper;
import com.bory.exchange.service.ICurrencyService;
import com.bory.exchange.service.IExchangeRateService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

/**
 * 币种档案服务实现。
 *
 * @author bory
 */
@Service
public class CurrencyServiceImpl implements ICurrencyService
{
    private static final Logger log = LoggerFactory.getLogger(CurrencyServiceImpl.class);

    @Autowired
    private MdCurrencyMapper currencyMapper;

    @Autowired
    private ObjectProvider<IExchangeRateService> exchangeRateServiceProvider;

    @Override
    public List<MdCurrency> selectEnabledList()
    {
        return currencyMapper.selectEnabledList();
    }

    @Override
    public IPage<MdCurrency> selectCurrencyPage(Page<MdCurrency> page, MdCurrency query)
    {
        LambdaQueryWrapper<MdCurrency> wrapper = new LambdaQueryWrapper<>();
        if (query != null)
        {
            if (StringUtils.isNotEmpty(query.getCurrencyCode()))
            {
                wrapper.like(MdCurrency::getCurrencyCode, query.getCurrencyCode().trim().toUpperCase());
            }
            if (StringUtils.isNotEmpty(query.getCurrencyNameCn()))
            {
                wrapper.like(MdCurrency::getCurrencyNameCn, query.getCurrencyNameCn().trim());
            }
            if (query.getStatus() != null)
            {
                wrapper.eq(MdCurrency::getStatus, query.getStatus());
            }
            if (query.getIsBaseCurrency() != null)
            {
                wrapper.eq(MdCurrency::getIsBaseCurrency, query.getIsBaseCurrency());
            }
        }
        wrapper.orderByAsc(MdCurrency::getSortOrder).orderByAsc(MdCurrency::getCurrencyCode);
        return currencyMapper.selectPage(page, wrapper);
    }

    @Override
    public MdCurrency selectByCode(String currencyCode)
    {
        if (StringUtils.isEmpty(currencyCode))
        {
            return null;
        }
        return currencyMapper.selectByCode(currencyCode.trim().toUpperCase());
    }

    @Override
    public MdCurrency requireByCode(String currencyCode)
    {
        MdCurrency currency = selectByCode(currencyCode);
        if (currency == null)
        {
            throw new ServiceException("币种不存在：" + currencyCode);
        }
        return currency;
    }

    @Override
    public void updateCurrency(MdCurrency currency)
    {
        if (currency == null || currency.getId() == null)
        {
            throw new ServiceException("币种ID不能为空");
        }
        MdCurrency existing = currencyMapper.selectById(currency.getId());
        if (existing == null)
        {
            throw new ServiceException("币种记录不存在：" + currency.getId());
        }

        boolean statusChanged = false;
        if (currency.getStatus() != null && !Objects.equals(existing.getStatus(), currency.getStatus()))
        {
            if (Objects.equals(existing.getIsBaseCurrency(), ExchangeRateConstants.FLAG_YES)
                    && Objects.equals(currency.getStatus(), ExchangeRateConstants.FLAG_NO))
            {
                throw new ServiceException("本位币 " + existing.getCurrencyCode() + " 不允许停用");
            }
            if (currency.getStatus() != ExchangeRateConstants.FLAG_YES
                    && currency.getStatus() != ExchangeRateConstants.FLAG_NO)
            {
                throw new ServiceException("状态值不合法，只能是 1（启用）或 0（停用）");
            }
            existing.setStatus(currency.getStatus());
            statusChanged = true;
        }
        if (currency.getSortOrder() != null)
        {
            existing.setSortOrder(currency.getSortOrder());
        }
        existing.setRemark(currency.getRemark());
        existing.setUpdateBy(currentOperator());
        currencyMapper.updateById(existing);
        if (statusChanged)
        {
            IExchangeRateService exchangeRateService = exchangeRateServiceProvider.getIfAvailable();
            if (exchangeRateService != null)
            {
                exchangeRateService.evictCache();
            }
        }
    }

    private String currentOperator()
    {
        try
        {
            return SecurityUtils.getUsername();
        }
        catch (Exception e)
        {
            log.warn("获取当前登录账号失败，币种更新审计人回退为 SYSTEM", e);
            return "SYSTEM";
        }
    }
}
