package com.bory.system.number.dto;

import java.util.List;
import com.bory.system.number.domain.SysNumberRule;
import com.bory.system.number.domain.SysNumberRuleSegment;

/**
 * 规则设计器提交载荷：规则头 + 片段组合（一个版本一个快照）
 * <p>
 * 草稿保存、发布校验、预览都收这一份结构；片段顺序以 segment_order 为准，
 * 前端拖拽结果必须回填该字段。
 *
 * @author bory
 */
public class NumberRuleDesign
{
    /** 规则头（新增时 id 为空，version/status 由服务端生成） */
    private SysNumberRule rule;

    /** 片段组合 */
    private List<SysNumberRuleSegment> segments;

    public SysNumberRule getRule() { return rule; }
    public void setRule(SysNumberRule rule) { this.rule = rule; }

    public List<SysNumberRuleSegment> getSegments() { return segments; }
    public void setSegments(List<SysNumberRuleSegment> segments) { this.segments = segments; }
}
