package com.bory.fms.asset.task;

import java.util.Date;
import java.util.List;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.bory.fms.asset.domain.AssetDepreciation;
import com.bory.fms.asset.mapper.AssetDepreciationMapper;
import com.bory.fms.asset.service.impl.support.AssetDepreciationReversalService;
import com.bory.system.service.IConfigService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * 折旧批次看门狗（Quartz 任务 Bean：assetDepreciationWatchdogTask.recoverStaleRuns()）
 * <p>
 * 收两类残留：
 * <ol>
 *   <li><b>RUNNING 超时</b>：进程崩溃后批次永远停在 RUNNING，{@code period_active_key} 一直占着账期，
 *       重跑会被 {@code uk_depreciation_active_period} 挡住。</li>
 *   <li><b>FAILED 未冲销</b>：正向执行失败后的自动冲销也可能失败（如数据库连接中断），
 *       此时账期已释放但已提交页的累计折旧没回滚，不补做就会在重跑时重复计提。</li>
 * </ol>
 * 两类都通过 {@link AssetDepreciationReversalService#reverse} 处理：它内部会先写负额明细，
 * 最后才把原批置 FAILED，中途失败则整个事务回滚、账期继续被占住，下一轮再试。
 * </p>
 * <p><b>job_id 恒为 NULL 是预期行为</b>：Quartz 走 {@code invoke_target} 无参反射，拿不到 job 上下文，
 * 批次来源靠 {@code trigger_source} 区分。</p>
 *
 * @author bory
 * @date 2026-12-04
 */
@Component("assetDepreciationWatchdogTask")
public class AssetDepreciationWatchdogTask
{
    private static final Logger log = LoggerFactory.getLogger(AssetDepreciationWatchdogTask.class);

    private static final String BATCH_NORMAL = "NORMAL";

    private static final String STATUS_RUNNING = "RUNNING";

    private static final String STATUS_FAILED = "FAILED";

    /** 超过该分钟数仍未收尾视为残留：配置缺失或非法时回落（单批 200 条一页，万级资产也在一分钟内跑完） */
    private static final int DEFAULT_STALE_MINUTES = 30;

    /** 超时阈值配置键（spec §4.8.3） */
    private static final String STALE_MINUTES_CONFIG_KEY = "asset.depreciation.staleMinutes";

    @Autowired
    private AssetDepreciationMapper depreciationMapper;

    @Autowired
    private AssetDepreciationReversalService reversalService;

    @Autowired
    private IConfigService configService;

    /**
     * 扫描并补偿残留批次，返回本轮成功处理的数量。
     */
    public int recoverStaleRuns()
    {
        int recovered = 0;
        try
        {
            int staleMinutes = staleMinutes();
            Date deadline = new Date(System.currentTimeMillis() - staleMinutes * 60_000L);
            List<AssetDepreciation> stale = depreciationMapper.selectList(new LambdaQueryWrapper<AssetDepreciation>()
                    .eq(AssetDepreciation::getBatchType, BATCH_NORMAL)
                    .eq(AssetDepreciation::getBatchStatus, STATUS_RUNNING)
                    .isNotNull(AssetDepreciation::getStartTime)
                    .lt(AssetDepreciation::getStartTime, deadline));
            for (AssetDepreciation batch : stale)
            {
                recovered += compensate(batch, "看门狗：计提超过 " + staleMinutes + " 分钟仍未收尾，已自动冲销");
            }

            List<AssetDepreciation> orphans = depreciationMapper.selectList(new LambdaQueryWrapper<AssetDepreciation>()
                    .eq(AssetDepreciation::getBatchType, BATCH_NORMAL)
                    .eq(AssetDepreciation::getBatchStatus, STATUS_FAILED)
                    .isNull(AssetDepreciation::getReversedById));
            for (AssetDepreciation batch : orphans)
            {
                recovered += compensate(batch, "看门狗：失败批次补做冲销");
            }
            int scanned = stale.size() + orphans.size();
            log.info("折旧看门狗：scanned={}, recovered={}, failed={}", scanned, recovered, scanned - recovered);
        }
        catch (Exception e)
        {
            // 入口吞异常记 log（spec §8，与 prodInspScheduleTask 同风格），下一轮 5 分钟后再试
            log.error("折旧看门狗执行失败：recovered={}", recovered, e);
        }
        return recovered;
    }

    /**
     * 读超时阈值：缺失、非数字、非正都回落 {@value #DEFAULT_STALE_MINUTES} 分钟。
     */
    private int staleMinutes()
    {
        String value;
        try
        {
            value = configService.selectConfigByKey(STALE_MINUTES_CONFIG_KEY);
        }
        catch (RuntimeException e)
        {
            // 参数服务（Redis/DB）故障不应拖垮整轮扫描，本轮回落默认值
            log.warn("读取配置 {} 失败，本轮回落 {} 分钟", STALE_MINUTES_CONFIG_KEY, DEFAULT_STALE_MINUTES, e);
            return DEFAULT_STALE_MINUTES;
        }
        try
        {
            int minutes = Integer.parseInt(value == null ? "" : value.trim());
            return minutes > 0 ? minutes : DEFAULT_STALE_MINUTES;
        }
        catch (NumberFormatException e)
        {
            log.warn("折旧看门狗超时阈值配置非数字，回落默认值: key={}, defaultValue={}",
                    STALE_MINUTES_CONFIG_KEY, DEFAULT_STALE_MINUTES, e);
            return DEFAULT_STALE_MINUTES;
        }
    }

    private int compensate(AssetDepreciation batch, String reason)
    {
        try
        {
            reversalService.reverse(batch.getId(), STATUS_FAILED, reason);
            log.warn("折旧残留批次已冲销：batchId={}, batchNo={}, fromStatus={}",
                    batch.getId(), batch.getBatchNo(), batch.getBatchStatus());
            return 1;
        }
        catch (Exception e)
        {
            // 单条失败不影响其它批次，下一轮再试
            log.warn("折旧残留批次冲销失败：batchId={}, err={}", batch.getId(), e.getMessage(), e);
            return 0;
        }
    }
}
