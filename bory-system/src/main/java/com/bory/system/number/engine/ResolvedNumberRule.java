package com.bory.system.number.engine;

import java.util.List;
import com.bory.system.number.domain.SysNumberRule;
import com.bory.system.number.domain.SysNumberRuleSegment;

/**
 * 已解析的编号规则（规则版本 + 片段快照）
 *
 * @author bory
 */
public class ResolvedNumberRule
{
    private final SysNumberRule rule;

    private final List<SysNumberRuleSegment> segments;

    public ResolvedNumberRule(SysNumberRule rule, List<SysNumberRuleSegment> segments)
    {
        this.rule = rule;
        this.segments = segments;
    }

    public SysNumberRule getRule() { return rule; }

    public List<SysNumberRuleSegment> getSegments() { return segments; }
}
