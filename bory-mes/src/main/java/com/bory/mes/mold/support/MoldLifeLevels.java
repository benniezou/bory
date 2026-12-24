package com.bory.mes.mold.support;

import java.math.BigDecimal;
import java.math.RoundingMode;

import com.bory.mes.mold.domain.MoldTypeConfig;

/**
 * 模具寿命口径工具（design §4.2.1 / §5.4 / §9）：寿命比例与预警等级的唯一计算入口。
 * <p>
 * 下模结算（006）、寿命调整与预警刷新（007）共用同一套口径，避免两处阈值漂移：
 * life_rate = current_life / design_life × 100（scale=4）；等级按类型配置
 * warning_rate/alarm_rate/critical_rate 升档，缺失时按种子 70/85/95 兜底。
 * </p>
 *
 * @author bory
 * @date 2026-12-05
 */
public final class MoldLifeLevels
{
    /** 预警等级（字典 erp_mold_warning_level） */
    public static final String NONE = "NONE";
    public static final String WARNING = "WARNING";
    public static final String ALARM = "ALARM";
    public static final String CRITICAL = "CRITICAL";

    /** 类型配置未维护阈值时的兜底比例（与种子一致） */
    private static final BigDecimal DEFAULT_WARNING_RATE = BigDecimal.valueOf(70);
    private static final BigDecimal DEFAULT_ALARM_RATE = BigDecimal.valueOf(85);
    private static final BigDecimal DEFAULT_CRITICAL_RATE = BigDecimal.valueOf(95);

    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    private MoldLifeLevels()
    {
    }

    /**
     * 寿命使用比例(%)：设计寿命为空或 ≤0 时返回 0（分母保护），保留 4 位小数。
     */
    public static BigDecimal rate(BigDecimal currentLife, BigDecimal designLife)
    {
        if (designLife == null || designLife.signum() <= 0)
        {
            return BigDecimal.ZERO;
        }
        BigDecimal current = currentLife == null ? BigDecimal.ZERO : currentLife;
        return current.multiply(HUNDRED).divide(designLife, 4, RoundingMode.HALF_UP);
    }

    /**
     * 提醒寿命值（design §4.2.1）：design_life × warning_rate / 100，保留 3 位小数。
     * 设计寿命变更后按新基线重算，与建档口径一致。
     */
    public static BigDecimal warningLife(BigDecimal designLife, MoldTypeConfig typeConfig)
    {
        BigDecimal design = designLife == null ? BigDecimal.ZERO : designLife;
        BigDecimal rate = typeConfig == null || typeConfig.getWarningRate() == null
                ? DEFAULT_WARNING_RATE : typeConfig.getWarningRate();
        return design.multiply(rate).divide(HUNDRED, 3, RoundingMode.HALF_UP);
    }

    /**
     * 预警等级：life_rate 达 critical/alarm/warning 阈值依次升级，否则 NONE。
     *
     * @param typeConfig 模具类型配置（可空，空时按 70/85/95 兜底）
     * @param lifeRate   寿命使用比例(%)
     */
    public static String resolve(MoldTypeConfig typeConfig, BigDecimal lifeRate)
    {
        BigDecimal rate = lifeRate == null ? BigDecimal.ZERO : lifeRate;
        BigDecimal warning = typeConfig == null || typeConfig.getWarningRate() == null
                ? DEFAULT_WARNING_RATE : typeConfig.getWarningRate();
        BigDecimal alarm = typeConfig == null || typeConfig.getAlarmRate() == null
                ? DEFAULT_ALARM_RATE : typeConfig.getAlarmRate();
        BigDecimal critical = typeConfig == null || typeConfig.getCriticalRate() == null
                ? DEFAULT_CRITICAL_RATE : typeConfig.getCriticalRate();
        if (rate.compareTo(critical) >= 0)
        {
            return CRITICAL;
        }
        if (rate.compareTo(alarm) >= 0)
        {
            return ALARM;
        }
        if (rate.compareTo(warning) >= 0)
        {
            return WARNING;
        }
        return NONE;
    }
}
