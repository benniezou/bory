package com.bory.system.number.dto;

import java.util.List;
import java.util.Map;
import com.bory.system.number.domain.SysNumberRule;
import com.bory.system.number.domain.SysNumberRuleSegment;

/**
 * 编码预览请求
 * <p>
 * 两种用法：
 * 1. 设计器未保存预览：带 rule + segments（优先采用，支持未落库的修改）；
 * 2. 已保存规则预览：只带 ruleCode，服务端解析启用版本。
 * context 为模拟业务上下文，缺失字段在结果中显示为 [field] 占位符。
 *
 * @author bory
 */
public class NumberPreviewRequest
{
    /** 已保存规则预览 */
    private String ruleCode;

    /** 设计器未保存规则预览（优先于 ruleCode） */
    private SysNumberRule rule;

    /** 设计器未保存片段组合 */
    private List<SysNumberRuleSegment> segments;

    /** 模拟业务上下文 */
    private Map<String, Object> context;

    public String getRuleCode() { return ruleCode; }
    public void setRuleCode(String ruleCode) { this.ruleCode = ruleCode; }

    public SysNumberRule getRule() { return rule; }
    public void setRule(SysNumberRule rule) { this.rule = rule; }

    public List<SysNumberRuleSegment> getSegments() { return segments; }
    public void setSegments(List<SysNumberRuleSegment> segments) { this.segments = segments; }

    public Map<String, Object> getContext() { return context; }
    public void setContext(Map<String, Object> context) { this.context = context; }
}
