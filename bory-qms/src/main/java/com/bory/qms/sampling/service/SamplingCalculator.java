package com.bory.qms.sampling.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import com.bory.qms.constant.QualityStatus;
import com.bory.qms.sampling.domain.SamplingRule;

/**
 * 自定义抽样计算（纯逻辑，无 Spring 依赖，单测覆盖）
 * <p>
 * 规则集约束（设计 § 抽样规则）：
 * 1) 批量区间 [lot_qty_min, lot_qty_max] 闭区间，max 为空表示无上限；
 * 2) 同一方案内区间不允许重叠，且已封口区间之后不允许再出现规则；
 * 3) Re 必须大于 Ac；
 * 4) FULL=全检；FIXED=固定样本数；PERCENT=按百分比，结果夹在 [min_sample_qty, max_sample_qty] 与批量之间；
 * 5) 找不到匹配规则必须失败（不允许静默兜底）。
 * </p>
 *
 * @author bory
 * @date 2026-12-09
 */
public final class SamplingCalculator
{
    private SamplingCalculator()
    {
    }

    /**
     * 抽样计算结果
     */
    public record MatchResult(SamplingRule rule, int sampleQty)
    {
    }

    /**
     * 校验一个抽样方案下的规则集
     */
    public static void validateRuleSet(List<SamplingRule> rules)
    {
        if (rules == null || rules.isEmpty())
        {
            throw new IllegalArgumentException("抽样方案未配置任何抽样规则");
        }
        for (SamplingRule rule : rules)
        {
            String ruleNo = rule.getRuleNo() == null ? "?" : rule.getRuleNo();
            if (rule.getLotQtyMin() == null)
            {
                throw new IllegalArgumentException("规则 " + ruleNo + " 缺少批量下限");
            }
            if (rule.getLotQtyMin().signum() < 0)
            {
                throw new IllegalArgumentException("规则 " + ruleNo + " 的批量下限不能为负数");
            }
            if (rule.getLotQtyMax() != null && rule.getLotQtyMax().compareTo(rule.getLotQtyMin()) < 0)
            {
                throw new IllegalArgumentException("规则 " + ruleNo + " 的批量上限小于下限");
            }
            String mode = rule.getSampleSizeMode();
            if (QualityStatus.SamplingMode.FIXED.equals(mode))
            {
                if (rule.getSampleSizeValue() == null || rule.getSampleSizeValue().signum() <= 0)
                {
                    throw new IllegalArgumentException("规则 " + ruleNo + " 固定样本模式必须配置大于 0 的样本数");
                }
            }
            else if (QualityStatus.SamplingMode.PERCENT.equals(mode))
            {
                if (rule.getSampleSizeValue() == null || rule.getSampleSizeValue().signum() <= 0
                        || rule.getSampleSizeValue().compareTo(BigDecimal.valueOf(100)) > 0)
                {
                    throw new IllegalArgumentException("规则 " + ruleNo + " 百分比模式必须配置 (0,100] 的百分比");
                }
            }
            else if (!QualityStatus.SamplingMode.FULL.equals(mode))
            {
                throw new IllegalArgumentException("规则 " + ruleNo + " 的样本量模式非法：" + mode);
            }
            if (rule.getMinSampleQty() == null || rule.getMinSampleQty() < 1)
            {
                throw new IllegalArgumentException("规则 " + ruleNo + " 的最小样本数必须大于等于 1");
            }
            if (rule.getMaxSampleQty() != null && rule.getMaxSampleQty() < rule.getMinSampleQty())
            {
                throw new IllegalArgumentException("规则 " + ruleNo + " 的最大样本数小于最小样本数");
            }
            if (rule.getAcceptQty() == null || rule.getAcceptQty() < 0)
            {
                throw new IllegalArgumentException("规则 " + ruleNo + " 的允收数 Ac 不能为负数");
            }
            if (rule.getRejectQty() == null || rule.getRejectQty() <= rule.getAcceptQty())
            {
                throw new IllegalArgumentException("规则 " + ruleNo + " 的拒收数 Re 必须大于允收数 Ac");
            }
        }
        List<SamplingRule> sorted = new ArrayList<>(rules);
        sorted.sort(Comparator.comparing(SamplingRule::getLotQtyMin));
        for (int i = 0; i < sorted.size(); i++)
        {
            SamplingRule current = sorted.get(i);
            if (current.getLotQtyMax() == null && i < sorted.size() - 1)
            {
                throw new IllegalArgumentException("规则 " + current.getRuleNo() + " 无上限却仍有后续规则，区间必然重叠");
            }
            if (i > 0)
            {
                SamplingRule previous = sorted.get(i - 1);
                if (previous.getLotQtyMax() == null)
                {
                    throw new IllegalArgumentException("规则 " + previous.getRuleNo() + " 无上限，后续规则 " + current.getRuleNo() + " 无法匹配");
                }
                if (current.getLotQtyMin().compareTo(previous.getLotQtyMax()) <= 0)
                {
                    throw new IllegalArgumentException("规则 " + previous.getRuleNo() + " 与 " + current.getRuleNo() + " 的批量区间重叠");
                }
            }
        }
    }

    /**
     * 按批量匹配规则并计算样本数
     */
    public static MatchResult calculate(List<SamplingRule> rules, BigDecimal lotQty)
    {
        if (lotQty == null || lotQty.signum() <= 0)
        {
            throw new IllegalArgumentException("待检批量必须大于 0");
        }
        SamplingRule matched = matchRule(rules, lotQty);
        int sampleQty = calculateSampleQty(matched, lotQty);
        return new MatchResult(matched, sampleQty);
    }

    /**
     * 按批量匹配规则；找不到唯一规则时失败
     */
    public static SamplingRule matchRule(List<SamplingRule> rules, BigDecimal lotQty)
    {
        if (rules == null || rules.isEmpty())
        {
            throw new IllegalArgumentException("抽样方案未配置任何抽样规则");
        }
        List<SamplingRule> matches = new ArrayList<>();
        for (SamplingRule rule : rules)
        {
            if (rule.getLotQtyMin() == null)
            {
                continue;
            }
            boolean geMin = lotQty.compareTo(rule.getLotQtyMin()) >= 0;
            boolean leMax = rule.getLotQtyMax() == null || lotQty.compareTo(rule.getLotQtyMax()) <= 0;
            if (geMin && leMax)
            {
                matches.add(rule);
            }
        }
        if (matches.isEmpty())
        {
            throw new IllegalArgumentException("未找到批量 " + lotQty.stripTrailingZeros().toPlainString() + " 对应的抽样规则，请先补齐区间配置");
        }
        if (matches.size() > 1)
        {
            throw new IllegalArgumentException("批量 " + lotQty.stripTrailingZeros().toPlainString() + " 命中多条抽样规则，区间配置存在重叠");
        }
        return matches.get(0);
    }

    /**
     * 按规则与批量计算样本数
     */
    public static int calculateSampleQty(SamplingRule rule, BigDecimal lotQty)
    {
        if (lotQty == null || lotQty.signum() <= 0)
        {
            throw new IllegalArgumentException("待检批量必须大于 0");
        }
        int lotCeil = lotQty.setScale(0, RoundingMode.CEILING).intValue();
        if (lotCeil < 1)
        {
            lotCeil = 1;
        }
        int sample;
        String mode = rule.getSampleSizeMode();
        if (QualityStatus.SamplingMode.FULL.equals(mode))
        {
            sample = lotCeil;
        }
        else if (QualityStatus.SamplingMode.FIXED.equals(mode))
        {
            sample = rule.getSampleSizeValue().setScale(0, RoundingMode.CEILING).intValue();
        }
        else if (QualityStatus.SamplingMode.PERCENT.equals(mode))
        {
            BigDecimal pct = rule.getSampleSizeValue();
            sample = lotQty.multiply(pct).divide(BigDecimal.valueOf(100), 6, RoundingMode.HALF_UP)
                    .setScale(0, RoundingMode.CEILING).intValue();
        }
        else
        {
            throw new IllegalArgumentException("样本量模式非法：" + mode);
        }
        int minSample = rule.getMinSampleQty() == null ? 1 : rule.getMinSampleQty();
        if (sample < minSample)
        {
            sample = minSample;
        }
        if (rule.getMaxSampleQty() != null && sample > rule.getMaxSampleQty())
        {
            sample = rule.getMaxSampleQty();
        }
        if (sample > lotCeil)
        {
            sample = lotCeil;
        }
        return Math.max(sample, 1);
    }
}
