package com.bory.system.number.engine;

import java.util.Date;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.StringUtils;
import com.bory.system.number.domain.SysNumberRule;
import com.bory.system.number.domain.SysNumberRuleSegment;
import com.bory.system.number.enums.NumberRuleStatus;
import com.bory.system.number.mapper.SysNumberRuleMapper;
import com.bory.system.number.mapper.SysNumberRuleSegmentMapper;

/**
 * 规则解析器（§6.3 第 2 步）
 * <p>
 * 按业务类型取启用且在生效期内的规则 → 条件匹配 → 优先级升序取唯一；
 * 同优先级出现多条不同规则的匹配 → 判定配置冲突并拒绝发号，绝不随机选择。
 *
 * @author bory
 */
@Component
public class NumberRuleResolver
{
    @Autowired
    private SysNumberRuleMapper ruleMapper;

    @Autowired
    private SysNumberRuleSegmentMapper segmentMapper;

    @Autowired
    private NumberConditionEvaluator conditionEvaluator;

    /**
     * 按业务类型 + 上下文解析规则
     */
    public ResolvedNumberRule resolve(String businessType, Map<String, Object> context)
    {
        if (StringUtils.isBlank(businessType))
        {
            throw new ServiceException("业务类型不能为空");
        }
        List<SysNumberRule> candidates = ruleMapper.selectEnabledByBusinessType(businessType.trim(), new Date());
        SysNumberRule matched = null;
        for (SysNumberRule candidate : candidates)
        {
            if (!conditionEvaluator.matches(candidate.getConditionConfig(), context))
            {
                continue;
            }
            if (matched == null)
            {
                matched = candidate;
                continue;
            }
            // 查询已按 priority asc 排序：出现相同优先级即冲突；同 rule_code 的不同版本取较新版本
            int diff = candidate.getPriority().compareTo(matched.getPriority());
            if (diff == 0 && !candidate.getRuleCode().equals(matched.getRuleCode()))
            {
                throw new ServiceException(String.format(
                        "业务类型【%s】存在同优先级的多个匹配规则【%s】/【%s】，请调整 priority 消除冲突",
                        businessType, matched.getRuleCode(), candidate.getRuleCode()));
            }
            if (diff < 0)
            {
                matched = candidate;
            }
        }
        if (matched == null)
        {
            throw new ServiceException(String.format("业务类型【%s】没有可用的编码规则（未配置、未生效或条件不匹配）",
                    businessType));
        }
        return new ResolvedNumberRule(matched, loadSegments(matched));
    }

    /**
     * 按规则标识解析当前启用版本（预览用；草稿与停用版本不可预览发号语义）
     */
    public ResolvedNumberRule resolveEnabledByRuleCode(String ruleCode)
    {
        if (StringUtils.isBlank(ruleCode))
        {
            throw new ServiceException("规则标识不能为空");
        }
        // 复用业务类型查询不可行（预览只有 ruleCode），走版本页查询后筛选
        Integer maxVersion = ruleMapper.selectMaxVersion(ruleCode.trim());
        if (maxVersion == null)
        {
            throw new ServiceException(String.format("编码规则【%s】不存在", ruleCode));
        }
        for (int version = maxVersion; version >= 1; version--)
        {
            SysNumberRule rule = ruleMapper.selectByRuleCodeAndVersion(ruleCode.trim(), version);
            if (rule == null || !NumberRuleStatus.ENABLED.getCode().equals(rule.getStatus()))
            {
                continue;
            }
            return new ResolvedNumberRule(rule, loadSegments(rule));
        }
        throw new ServiceException(String.format("编码规则【%s】没有启用中的版本", ruleCode));
    }

    /**
     * 预览专用解析：优先最高版本的启用版本；若全部未启用则回落到最新版本（草稿/停用），
     * 让管理员在发布前也能预览编码骨架。预览不消耗流水，放宽状态不产生副作用。
     */
    public ResolvedNumberRule resolveForPreview(String ruleCode)
    {
        if (StringUtils.isBlank(ruleCode))
        {
            throw new ServiceException("规则标识不能为空");
        }
        Integer maxVersion = ruleMapper.selectMaxVersion(ruleCode.trim());
        if (maxVersion == null)
        {
            throw new ServiceException(String.format("编码规则【%s】不存在", ruleCode));
        }
        SysNumberRule latest = null;
        for (int version = maxVersion; version >= 1; version--)
        {
            SysNumberRule rule = ruleMapper.selectByRuleCodeAndVersion(ruleCode.trim(), version);
            if (rule == null)
            {
                continue;
            }
            if (latest == null)
            {
                latest = rule;
            }
            if (NumberRuleStatus.ENABLED.getCode().equals(rule.getStatus()))
            {
                return new ResolvedNumberRule(rule, loadSegments(rule));
            }
        }
        return new ResolvedNumberRule(latest, loadSegments(latest));
    }

    private List<SysNumberRuleSegment> loadSegments(SysNumberRule rule)
    {
        List<SysNumberRuleSegment> segments = segmentMapper.selectByRuleId(rule.getId());
        List<SysNumberRuleSegment> enabled = segments.stream()
                .filter(segment -> segment.getEnabled() == null || segment.getEnabled().intValue() == 1)
                .toList();
        if (enabled.isEmpty())
        {
            throw new ServiceException(String.format("编码规则【%s】V%d 没有启用的编码片段",
                    rule.getRuleCode(), rule.getVersion()));
        }
        return enabled;
    }
}
