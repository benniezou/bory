package com.bory.system.number.engine;

import java.util.List;
import com.bory.system.number.domain.NumberRule;
import com.bory.system.number.domain.NumberRuleSegment;

/**
 * 已解析的编号规则（规则版本 + 片段快照）
 *
 * @author bory
 */
public class ResolvedNumberRule
{
    private final NumberRule rule;

    private final List<NumberRuleSegment> segments;

    public ResolvedNumberRule(NumberRule rule, List<NumberRuleSegment> segments)
    {
        this.rule = rule;
        this.segments = segments;
    }

    public NumberRule getRule() { return rule; }

    public List<NumberRuleSegment> getSegments() { return segments; }
}
