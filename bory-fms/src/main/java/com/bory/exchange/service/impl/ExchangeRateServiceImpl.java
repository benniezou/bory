package com.bory.exchange.service.impl;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;
import java.util.concurrent.TimeUnit;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.core.redis.RedisCache;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.StringUtils;
import com.bory.exchange.config.ExchangeRateProperties;
import com.bory.exchange.constant.ExchangeRateConstants;
import com.bory.exchange.domain.MdCurrency;
import com.bory.exchange.domain.MdExchangeRate;
import com.bory.exchange.domain.dto.ExchangeRateConvertRequest;
import com.bory.exchange.domain.dto.ExchangeRateQuery;
import com.bory.exchange.domain.vo.ExchangeRateConvertResult;
import com.bory.exchange.domain.vo.ExchangeRateVO;
import com.bory.exchange.mapper.MdExchangeRateMapper;
import com.bory.exchange.service.ICurrencyService;
import com.bory.exchange.service.IExchangeRateService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

/**
 * 汇率查询与人民币换算实现。
 * <p>
 * 缓存策略：key 里带全局版本号，同步成功后版本号换成时间戳，
 * 旧版本缓存自然失效，无需 keys 扫描（生产环境 keys 有阻塞风险）。
 * 缓存值存十进制字符串而非对象，避免 JSON 反序列化改变数值精度。
 * </p>
 *
 * @author bory
 */
@Service
public class ExchangeRateServiceImpl implements IExchangeRateService
{
    private static final Logger log = LoggerFactory.getLogger(ExchangeRateServiceImpl.class);

    @Autowired
    private MdExchangeRateMapper exchangeRateMapper;

    @Autowired
    private ICurrencyService currencyService;

    @Autowired
    private ExchangeRateProperties properties;

    @Autowired
    private RedisCache redisCache;

    @Override
    public BigDecimal getRate(String currencyCode, String baseCurrencyCode, String rateType,
                              LocalDate effectiveDate, String providerCode)
    {
        String currency = normalizeCurrency(currencyCode);
        String base = defaultIfEmpty(baseCurrencyCode, properties.getBaseCurrency());
        String type = defaultIfEmpty(rateType, properties.getRateType());
        LocalDate date = requireNotFuture(effectiveDate);

        if (currency.equals(base))
        {
            return BigDecimal.ONE.setScale(2, RoundingMode.HALF_UP);
        }

        String cacheKey = buildCacheKey(currency, base, type, date, providerCode);
        String cached = redisCache.getCacheObject(cacheKey);
        if (StringUtils.isNotEmpty(cached))
        {
            try
            {
                return new BigDecimal(cached);
            }
            catch (NumberFormatException e)
            {
                log.warn("汇率缓存值异常，回源数据库：key={}, value={}", cacheKey, cached, e);
            }
        }

        MdExchangeRate rate = selectEffectiveRate(currency, base, type, date, providerCode);
        if (rate == null)
        {
            throw new ServiceException("未找到 " + currency + " 在 " + date + "（含此前）的汇率，请先同步汇率数据");
        }
        if (!properties.isFallbackToPreviousDate() && !date.equals(rate.getEffectiveDate()))
        {
            throw new ServiceException(currency + " 在 " + date + " 无当日汇率（当前仅允许使用当日汇率）");
        }

        redisCache.setCacheObject(cacheKey, rate.getExchangeRate().toPlainString(),
                ExchangeRateConstants.RATE_CACHE_TTL_SECONDS, TimeUnit.SECONDS);
        return rate.getExchangeRate();
    }

    @Override
    public ExchangeRateConvertResult convertToCny(ExchangeRateConvertRequest request)
    {
        if (request == null)
        {
            throw new ServiceException("换算参数不能为空");
        }
        String currency = normalizeCurrency(request.getCurrencyCode());
        String base = defaultIfEmpty(request.getBaseCurrencyCode(), properties.getBaseCurrency());
        String type = defaultIfEmpty(request.getRateType(), properties.getRateType());
        LocalDate date = requireNotFuture(request.getEffectiveDate());
        BigDecimal amount = requireNonNegative(request.getAmount());

        MdCurrency currencyEntity = requireEnabledCurrency(currency);

        ExchangeRateConvertResult result = new ExchangeRateConvertResult();
        result.setCurrencyCode(currency);
        result.setCurrencyNameCn(currencyEntity.getCurrencyNameCn());
        result.setBaseCurrencyCode(base);
        result.setAmount(amount);
        result.setRateType(type);
        result.setEffectiveDate(date);

        if (currency.equals(base))
        {
            result.setExchangeRate(BigDecimal.ONE);
            result.setConvertedAmount(amount.setScale(minorUnit(currencyEntity), RoundingMode.HALF_UP));
            result.setRateDate(date);
            return result;
        }

        MdExchangeRate rate = selectEffectiveRate(currency, base, type, date, null);
        if (rate == null)
        {
            throw new ServiceException("未找到 " + currency + " 在 " + date + "（含此前）的汇率，请先同步汇率数据");
        }
        if (!properties.isFallbackToPreviousDate() && !date.equals(rate.getEffectiveDate()))
        {
            throw new ServiceException(currency + " 在 " + date + " 无当日汇率（当前仅允许使用当日汇率）");
        }

        int scale = minorUnit(currencyEntity);
        result.setExchangeRate(rate.getExchangeRate());
        result.setConvertedAmount(amount.multiply(rate.getExchangeRate()).setScale(scale, RoundingMode.HALF_UP));
        result.setRateDate(rate.getEffectiveDate());
        result.setProviderCode(rate.getProviderCode());
        return result;
    }

    @Override
    public BigDecimal convertFromCny(String currencyCode, BigDecimal amount, LocalDate effectiveDate, String rateType)
    {
        String currency = normalizeCurrency(currencyCode);
        LocalDate date = requireNotFuture(effectiveDate);
        BigDecimal cnyAmount = requireNonNegative(amount);
        String base = properties.getBaseCurrency();
        String type = defaultIfEmpty(rateType, properties.getRateType());

        MdCurrency currencyEntity = currencyService.requireByCode(currency);
        int scale = minorUnit(currencyEntity);
        if (currency.equals(base))
        {
            return cnyAmount.setScale(scale, RoundingMode.HALF_UP);
        }

        BigDecimal rate = getRate(currency, base, type, date, null);
        if (rate.compareTo(BigDecimal.ZERO) <= 0)
        {
            throw new ServiceException("汇率非正数，无法换算：" + currency);
        }
        return cnyAmount.divide(rate, scale, RoundingMode.HALF_UP);
    }

    @Override
    public MdExchangeRate selectEffectiveRate(String currencyCode, String baseCurrencyCode, String rateType,
                                              LocalDate effectiveDate, String providerCode)
    {
        requireEnabledCurrency(currencyCode);
        return exchangeRateMapper.selectEffectiveRate(currencyCode, baseCurrencyCode, rateType,
                effectiveDate, providerCode);
    }

    @Override
    public ExchangeRateVO getLatestRate(String currencyCode, String rateType, String providerCode)
    {
        String currency = normalizeCurrency(currencyCode);
        String type = defaultIfEmpty(rateType, properties.getRateType());
        MdExchangeRate rate = exchangeRateMapper.selectOne(new LambdaQueryWrapper<MdExchangeRate>()
                .eq(MdExchangeRate::getCurrencyCode, currency)
                .eq(MdExchangeRate::getRateType, type)
                .eq(MdExchangeRate::getStatus, ExchangeRateConstants.FLAG_YES)
                .eq(MdExchangeRate::getIsLatest, ExchangeRateConstants.FLAG_YES)
                .eq(StringUtils.isNotEmpty(providerCode), MdExchangeRate::getProviderCode, providerCode)
                .orderByDesc(MdExchangeRate::getEffectiveDate)
                .last("LIMIT 1"));
        return rate == null ? null : toVO(rate);
    }

    @Override
    public List<ExchangeRateVO> getHistory(String currencyCode, String rateType, String providerCode,
                                           LocalDate startDate, LocalDate endDate)
    {
        String currency = normalizeCurrency(currencyCode);
        String type = defaultIfEmpty(rateType, properties.getRateType());
        return exchangeRateMapper.selectHistory(currency, type, providerCode, startDate, endDate);
    }

    @Override
    public IPage<ExchangeRateVO> selectRatePage(Page<ExchangeRateVO> page, ExchangeRateQuery query)
    {
        return exchangeRateMapper.selectRatePage(page, query == null ? new ExchangeRateQuery() : query);
    }

    @Override
    public List<ExchangeRateVO> selectLatestList(String rateType, String providerCode)
    {
        String type = defaultIfEmpty(rateType, properties.getRateType());
        return exchangeRateMapper.selectLatestList(type, providerCode);
    }

    @Override
    public void evictCache()
    {
        // 版本号换成时间戳：旧 key 前缀不再被读取，新写入的旧版本缓存也会在下次同步后失效
        redisCache.setCacheObject(ExchangeRateConstants.CACHE_VERSION_KEY,
                String.valueOf(System.currentTimeMillis()), 30, TimeUnit.DAYS);
    }

    /** 缓存 key 前缀带版本号 */
    private String buildCacheKey(String currency, String base, String type, LocalDate date, String providerCode)
    {
        Object version = redisCache.getCacheObject(ExchangeRateConstants.CACHE_VERSION_KEY);
        String versionText = version == null ? "0" : String.valueOf(version);
        String provider = StringUtils.isEmpty(providerCode) ? "-" : providerCode.trim().toUpperCase();
        return ExchangeRateConstants.RATE_CACHE_PREFIX + "v" + versionText + ":" + currency + ":" + base
                + ":" + type + ":" + provider + ":" + date;
    }

    /** 汇率实体转展示对象，补币种中文名与符号 */
    private ExchangeRateVO toVO(MdExchangeRate rate)
    {
        ExchangeRateVO vo = new ExchangeRateVO();
        BeanUtils.copyProperties(rate, vo);
        MdCurrency currency = currencyService.selectByCode(rate.getCurrencyCode());
        if (currency != null)
        {
            vo.setCurrencyNameCn(currency.getCurrencyNameCn());
            vo.setCurrencySymbol(currency.getCurrencySymbol());
        }
        return vo;
    }

    /** 校验币种存在且处于启用状态，停用币种不允许进入取数/换算 */
    private MdCurrency requireEnabledCurrency(String currencyCode)
    {
        MdCurrency currencyEntity = currencyService.requireByCode(currencyCode);
        if (!Integer.valueOf(ExchangeRateConstants.FLAG_YES).equals(currencyEntity.getStatus()))
        {
            throw new ServiceException("币种 " + currencyEntity.getCurrencyCode() + " 已停用，不允许用于新业务换算");
        }
        return currencyEntity;
    }

    private int minorUnit(MdCurrency currency)
    {
        Integer minorUnit = currency.getMinorUnit();
        if (minorUnit == null || minorUnit < 0 || minorUnit > 4)
        {
            return 2;
        }
        return minorUnit;
    }

    private String normalizeCurrency(String currencyCode)
    {
        if (StringUtils.isEmpty(currencyCode))
        {
            throw new ServiceException("币种不能为空");
        }
        return currencyCode.trim().toUpperCase();
    }

    private String defaultIfEmpty(String value, String defaultValue)
    {
        return StringUtils.isEmpty(value) ? defaultValue : value.trim().toUpperCase();
    }

    private LocalDate requireNotFuture(LocalDate date)
    {
        if (date == null)
        {
            throw new ServiceException("业务日期不能为空");
        }
        if (date.isAfter(LocalDate.now()))
        {
            throw new ServiceException("业务日期不能是未来日期：" + date);
        }
        return date;
    }

    private BigDecimal requireNonNegative(BigDecimal amount)
    {
        if (amount == null)
        {
            throw new ServiceException("金额不能为空");
        }
        if (amount.compareTo(BigDecimal.ZERO) < 0)
        {
            throw new ServiceException("金额不能为负数");
        }
        return amount;
    }
}
