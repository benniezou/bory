package com.bory.exchange.service.impl;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Date;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.stream.Collectors;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.StringUtils;
import com.bory.exchange.config.ExchangeRateProperties;
import com.bory.exchange.constant.ExchangeRateConstants;
import com.bory.exchange.domain.MdCurrency;
import com.bory.exchange.domain.MdExchangeRate;
import com.bory.exchange.domain.MdExchangeRateProvider;
import com.bory.exchange.domain.MdExchangeRateSync;
import com.bory.exchange.domain.MdExchangeRateSyncDetail;
import com.bory.exchange.domain.dto.ExchangeRateQuery;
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
import com.bory.exchange.service.IExchangeRateSyncService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * 汇率同步实现。
 * <p>
 * 并发控制分两层：Redis SETNX 锁拦住多实例同时触发；库内 RUNNING 批次兜底
 * （进程崩溃导致锁提前释放但批次未收敛时，超过阈值会被自动关闭后重新开始）。
 * </p>
 *
 * @author bory
 */
@Service
public class ExchangeRateSyncServiceImpl implements IExchangeRateSyncService
{
    private static final Logger log = LoggerFactory.getLogger(ExchangeRateSyncServiceImpl.class);

    /** RUNNING 批次超过该分钟数视为进程中断残留 */
    private static final int STALE_RUNNING_MINUTES = 15;

    private static final DateTimeFormatter BATCH_TIME_FORMAT = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");

    @Autowired
    private MdExchangeRateMapper exchangeRateMapper;

    @Autowired
    private MdExchangeRateSyncMapper syncMapper;

    @Autowired
    private MdExchangeRateSyncDetailMapper syncDetailMapper;

    @Autowired
    private MdExchangeRateProviderMapper providerMapper;

    @Autowired
    private ExchangeRateStore store;

    @Autowired
    private ExchangeRateNormalizer normalizer;

    @Autowired
    private ICurrencyService currencyService;

    @Autowired
    private IExchangeRateService exchangeRateService;

    @Autowired
    private ExchangeRateProperties properties;

    @Autowired
    private StringRedisTemplate stringRedisTemplate;

    @Autowired
    private PlatformTransactionManager transactionManager;

    /** Spring 会把所有 ExchangeRateProvider 实现注入进来 */
    @Autowired
    private List<ExchangeRateProvider> providers = new ArrayList<>();

    @Override
    public MdExchangeRateSync sync(String triggerType)
    {
        String token = UUID.randomUUID().toString();
        if (!tryAcquireLock(token))
        {
            throw new ServiceException("汇率同步正在进行中，请稍后再试");
        }
        try
        {
            // 锁覆盖整个同步过程：外部拉取与落库都在锁内，每次落库即时提交，锁释放时状态已收敛
            return doSync(triggerType);
        }
        finally
        {
            releaseLock(token);
        }
    }

    private MdExchangeRateSync doSync(String triggerType)
    {
        String base = properties.getBaseCurrency();
        String type = properties.getRateType();

        closeStaleRunningBatch();

        MdExchangeRateProvider providerConfig = resolveProviderConfig();
        ExchangeRateProvider adapter = resolveAdapter(providerConfig.getProviderCode());

        List<MdCurrency> currencies = currencyService.selectEnabledList().stream()
                .filter(currency -> !base.equalsIgnoreCase(currency.getCurrencyCode()))
                .collect(Collectors.toList());
        if (currencies.isEmpty())
        {
            throw new ServiceException("没有启用的外币币种，无法同步");
        }

        // 报价集合含本位币：交叉汇率标准化需要 rates[CNY]
        Set<String> requestCurrencies = new LinkedHashSet<>();
        for (MdCurrency currency : currencies)
        {
            requestCurrencies.add(currency.getCurrencyCode());
        }
        requestCurrencies.add(base);

        MdExchangeRateSync batch = new MdExchangeRateSync();
        batch.setBatchNo(generateBatchNo());
        batch.setProviderCode(providerConfig.getProviderCode());
        batch.setBaseCurrencyCode(base);
        batch.setRateType(type);
        batch.setSyncDate(LocalDate.now());
        batch.setStartTime(new Date());
        batch.setTotalCount(currencies.size());
        batch.setSuccessCount(0);
        batch.setFailureCount(0);
        batch.setSyncStatus(ExchangeRateConstants.SYNC_RUNNING);
        // RUNNING 批次单独提交：拉取报价期间其他实例与状态查询都能看到「同步中」，
        // 进程中断留下的残留批次由 closeStaleRunningBatch 按阈值关闭
        inTransaction(() -> syncMapper.insert(batch));

        log.info("汇率同步开始：batchNo={}, trigger={}, provider={}, currencyCount={}",
                batch.getBatchNo(), triggerType, providerConfig.getProviderCode(), currencies.size());

        ExchangeRateApiResult apiResult;
        try
        {
            // 外部 HTTP 调用必须留在事务外：它耗时长，占着事务会拖住连接池
            apiResult = adapter.fetchLatest(providerConfig, requestCurrencies);
        }
        catch (Exception e)
        {
            String message = errorMessage(e);
            inTransaction(() -> {
                for (MdCurrency currency : currencies)
                {
                    store.insertDetail(buildDetail(batch.getId(), currency.getCurrencyCode(),
                            ExchangeRateConstants.RESULT_FAILED, null, null, null, "数据源调用失败：" + message));
                }
                batch.setFailureCount(currencies.size());
                batch.setSyncStatus(ExchangeRateConstants.SYNC_FAILED);
                batch.setErrorMessage("数据源调用失败：" + message);
                batch.setEndTime(new Date());
                syncMapper.updateById(batch);
            });
            log.error("汇率同步失败：batchNo={}, provider={}", batch.getBatchNo(),
                    providerConfig.getProviderCode(), e);
            return batch;
        }

        // 逐币种写入由 ExchangeRateStore 自带事务完成，单个币种失败不会拖垮整批
        int success = 0;
        int failure = 0;
        int skipped = 0;
        List<String> failureSummary = new ArrayList<>();
        for (MdCurrency currency : currencies)
        {
            String code = currency.getCurrencyCode();
            MdExchangeRateSyncDetail detail = buildDetail(batch.getId(), code,
                    ExchangeRateConstants.RESULT_SUCCESS, null, null, apiResult.getEffectiveDate(), null);
            try
            {
                BigDecimal normalized = normalizer.normalize(apiResult.getBaseCurrency(), code, base,
                        apiResult.getRates());
                detail.setSourceRate(apiResult.getRates().get(code));
                detail.setNormalizedRate(normalized);
                detail.setEffectiveDate(apiResult.getEffectiveDate());

                MdExchangeRate existing = findExisting(code, base, type,
                        apiResult.getEffectiveDate(), providerConfig.getProviderCode());
                if (existing != null)
                {
                    detail.setResultStatus(ExchangeRateConstants.RESULT_SKIPPED);
                    detail.setErrorMessage("该日期汇率已存在，按幂等跳过");
                    store.refreshLatestWithDetail(existing, detail);
                    skipped++;
                    continue;
                }

                MdExchangeRate rate = new MdExchangeRate();
                rate.setCurrencyCode(code);
                rate.setBaseCurrencyCode(base);
                rate.setRateType(type);
                rate.setExchangeRate(normalized);
                rate.setEffectiveDate(apiResult.getEffectiveDate());
                rate.setProviderCode(providerConfig.getProviderCode());
                rate.setSourceRate(apiResult.getRates().get(code));
                rate.setSourceBaseCurrency(apiResult.getBaseCurrency());
                rate.setFetchedAt(apiResult.getFetchedAt());
                rate.setStatus(ExchangeRateConstants.FLAG_YES);
                rate.setIsLatest(ExchangeRateConstants.FLAG_YES);
                rate.setRemark("汇率同步入库（" + triggerType + "）");

                store.insertRateWithDetail(rate, detail);
                success++;
            }
            catch (Exception e)
            {
                log.warn("汇率同步币种处理失败：batchNo={}, currency={}", batch.getBatchNo(), code, e);
                String message = errorMessage(e);
                detail.setExchangeRateId(null);
                detail.setResultStatus(ExchangeRateConstants.RESULT_FAILED);
                detail.setErrorMessage(message);
                try
                {
                    store.insertDetail(detail);
                }
                catch (Exception insertError)
                {
                    log.error("写入失败明细出错：batchNo={}, currency={}", batch.getBatchNo(), code, insertError);
                }
                failure++;
                if (failureSummary.size() < 10)
                {
                    failureSummary.add(code + "：" + message);
                }
            }
        }

        // 幂等跳过计入成功处理数，保证 totalCount = successCount + failureCount
        batch.setSuccessCount(success + skipped);
        batch.setFailureCount(failure);
        if (failure == 0)
        {
            batch.setSyncStatus(ExchangeRateConstants.SYNC_SUCCESS);
        }
        else if (success + skipped == 0)
        {
            batch.setSyncStatus(ExchangeRateConstants.SYNC_FAILED);
            batch.setErrorMessage("全部币种处理失败：" + String.join("；", failureSummary));
        }
        else
        {
            batch.setSyncStatus(ExchangeRateConstants.SYNC_PARTIAL);
            batch.setErrorMessage("部分币种处理失败：" + String.join("；", failureSummary));
        }
        batch.setEndTime(new Date());
        inTransaction(() -> syncMapper.updateById(batch));

        if (success > 0)
        {
            // 只有真正写入新汇率才需要刷新缓存版本；全部幂等跳过不触发缓存重灌
            exchangeRateService.evictCache();
        }

        log.info("汇率同步结束：batchNo={}, status={}, 新增={}, 跳过={}, 失败={}, 生效日期={}",
                batch.getBatchNo(), batch.getSyncStatus(), success, skipped, failure,
                apiResult.getEffectiveDate());
        return batch;
    }

    @Override
    public SyncStatusVO getStatus()
    {
        SyncStatusVO vo = new SyncStatusVO();
        MdExchangeRateSync latest = syncMapper.selectLatestBatch();
        vo.setLatestBatch(latest);
        List<MdExchangeRateSyncDetail> latestDetails =
                latest == null ? null : syncDetailMapper.selectBySyncId(latest.getId());
        vo.setLatestDetails(latestDetails);
        vo.setRunning(isBatchFresh(latest) && ExchangeRateConstants.SYNC_RUNNING.equals(latest.getSyncStatus()));
        vo.setSkippedOnly(isSkippedOnly(latest, latestDetails));
        String providerCode = resolveProviderCodeQuietly();
        vo.setProviderCode(providerCode);
        vo.setLastSuccess(providerCode == null ? null : syncMapper.selectLastFinishedBatch(providerCode));
        vo.setLastWrittenDate(exchangeRateMapper.selectMaxEffectiveDate());
        vo.setCurrencyCount(currencyService.selectEnabledList().size());
        return vo;
    }

    @Override
    public IPage<MdExchangeRateSync> selectSyncPage(Page<MdExchangeRateSync> page, ExchangeRateQuery query)
    {
        return syncMapper.selectSyncPage(page, query == null ? new ExchangeRateQuery() : query);
    }

    @Override
    public List<MdExchangeRateSyncDetail> selectDetails(Long syncId)
    {
        return syncDetailMapper.selectBySyncId(syncId);
    }

    /** 最近批次是否全部币种均因已存在跳过：批次已收敛、明细非空且逐项 SKIPPED */
    private boolean isSkippedOnly(MdExchangeRateSync latest, List<MdExchangeRateSyncDetail> details)
    {
        if (latest == null || details == null || details.isEmpty()
                || ExchangeRateConstants.SYNC_RUNNING.equals(latest.getSyncStatus()))
        {
            return false;
        }
        return details.stream().allMatch(detail ->
                ExchangeRateConstants.RESULT_SKIPPED.equals(detail.getResultStatus()));
    }

    /** 幂等检查：同 (币种,本位币,类型,生效日期,数据源) 唯一 */
    private MdExchangeRate findExisting(String currencyCode, String base, String type,
                                        LocalDate effectiveDate, String providerCode)
    {
        return exchangeRateMapper.selectOne(new LambdaQueryWrapper<MdExchangeRate>()
                .eq(MdExchangeRate::getCurrencyCode, currencyCode)
                .eq(MdExchangeRate::getBaseCurrencyCode, base)
                .eq(MdExchangeRate::getRateType, type)
                .eq(MdExchangeRate::getEffectiveDate, effectiveDate)
                .eq(MdExchangeRate::getProviderCode, providerCode)
                .last("LIMIT 1"));
    }

    /** 关闭超时未收敛的 RUNNING 批次；批次仍在阈值内则拒绝本次触发 */
    private void closeStaleRunningBatch()
    {
        MdExchangeRateSync running = syncMapper.selectRunningBatch();
        if (running == null)
        {
            return;
        }
        if (isBatchFresh(running))
        {
            throw new ServiceException("汇率同步正在进行中（批次 " + running.getBatchNo() + "），请稍后再试");
        }
        running.setSyncStatus(ExchangeRateConstants.SYNC_FAILED);
        running.setErrorMessage("同步超过 " + STALE_RUNNING_MINUTES + " 分钟未结束（进程可能中断），系统自动关闭该批次");
        running.setEndTime(new Date());
        syncMapper.updateById(running);
        log.warn("关闭残留的同步批次：batchNo={}", running.getBatchNo());
    }

    private boolean isBatchFresh(MdExchangeRateSync batch)
    {
        if (batch == null || batch.getStartTime() == null)
        {
            return false;
        }
        Instant start = batch.getStartTime().toInstant();
        return ChronoUnit.MINUTES.between(start, Instant.now()) < STALE_RUNNING_MINUTES;
    }

    /** 优先使用配置指定的数据源，未配置或已停用时回退到优先级最高的启用数据源 */
    private MdExchangeRateProvider resolveProviderConfig()
    {
        String preferred = properties.getProviderCode();
        if (StringUtils.isNotEmpty(preferred))
        {
            MdExchangeRateProvider config = providerMapper.selectByCode(preferred.trim().toUpperCase());
            if (config != null && Integer.valueOf(ExchangeRateConstants.FLAG_YES).equals(config.getEnabled()))
            {
                return config;
            }
            log.warn("配置的数据源 {} 不存在或已停用，回退到启用列表", preferred);
        }
        List<MdExchangeRateProvider> enabled = providerMapper.selectEnabledProviders();
        if (enabled.isEmpty())
        {
            throw new ServiceException("没有启用的汇率数据源，请先配置 md_exchange_rate_provider");
        }
        return enabled.get(0);
    }

    private ExchangeRateProvider resolveAdapter(String providerCode)
    {
        for (ExchangeRateProvider provider : providers)
        {
            if (provider.getCode().equalsIgnoreCase(providerCode))
            {
                return provider;
            }
        }
        throw new ServiceException("数据源 " + providerCode + " 没有对应的适配器实现");
    }

    private String resolveProviderCodeQuietly()
    {
        try
        {
            return resolveProviderConfig().getProviderCode();
        }
        catch (Exception e)
        {
            log.warn("解析汇率数据源配置失败，同步状态回退为空数据源", e);
            return null;
        }
    }

    private MdExchangeRateSyncDetail buildDetail(Long syncId, String currencyCode, String resultStatus,
                                                 BigDecimal sourceRate, BigDecimal normalizedRate,
                                                 LocalDate effectiveDate, String errorMessage)
    {
        MdExchangeRateSyncDetail detail = new MdExchangeRateSyncDetail();
        detail.setSyncId(syncId);
        detail.setCurrencyCode(currencyCode);
        detail.setSourceRate(sourceRate);
        detail.setNormalizedRate(normalizedRate);
        detail.setEffectiveDate(effectiveDate);
        detail.setResultStatus(resultStatus);
        detail.setErrorMessage(errorMessage);
        return detail;
    }

    private String generateBatchNo()
    {
        int random = ThreadLocalRandom.current().nextInt(1000);
        return "EXR" + LocalDateTime.now().format(BATCH_TIME_FORMAT) + String.format("%03d", random);
    }

    private boolean tryAcquireLock(String token)
    {
        Boolean acquired = stringRedisTemplate.opsForValue().setIfAbsent(
                ExchangeRateConstants.SYNC_LOCK_KEY, token,
                Duration.ofSeconds(ExchangeRateConstants.SYNC_LOCK_TTL_SECONDS));
        return Boolean.TRUE.equals(acquired);
    }

    private void releaseLock(String token)
    {
        try
        {
            String current = stringRedisTemplate.opsForValue().get(ExchangeRateConstants.SYNC_LOCK_KEY);
            if (token.equals(current))
            {
                stringRedisTemplate.delete(ExchangeRateConstants.SYNC_LOCK_KEY);
            }
        }
        catch (Exception e)
        {
            log.warn("释放汇率同步锁失败（将由 TTL 兜底过期）", e);
        }
    }

    private void inTransaction(Runnable action)
    {
        new TransactionTemplate(transactionManager).execute(status -> {
            action.run();
            return null;
        });
    }

    private String errorMessage(Exception e)
    {
        return StringUtils.isEmpty(e.getMessage()) ? e.getClass().getSimpleName() : e.getMessage();
    }
}
