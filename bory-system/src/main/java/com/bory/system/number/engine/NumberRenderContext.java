package com.bory.system.number.engine;

import java.time.LocalDate;
import java.util.Map;
import com.bory.system.number.domain.SysNumberRule;

/**
 * 片段渲染上下文
 * <p>
 * 由引擎在分配流水后组装：业务上下文 + 业务日 + 本次流水值与周期。
 * 片段处理器只读取本对象，不访问数据库、不持有状态。
 *
 * @author bory
 */
public class NumberRenderContext
{
    /** 命中的规则（含版本） */
    private final SysNumberRule rule;

    /** 业务上下文（字段目录内取值） */
    private final Map<String, Object> context;

    /** 业务日（重置周期与日期片段共用同一日期，避免跨午夜不一致） */
    private final LocalDate businessDate;

    /** 本次分配的流水值 */
    private Long sequenceValue;

    /** 流水范围键 */
    private String sequenceKey;

    /** 流水周期键 */
    private String periodKey;

    /** 已格式化（补零后）的流水串 */
    private String formattedSequence;

    /**
     * 预览模式：缺失的业务字段渲染为 [field] 占位符而不是报错，
     * 让管理员在条件未填全时也能看到编码骨架；正式生成永远是 false。
     */
    private boolean previewMode;

    public NumberRenderContext(SysNumberRule rule, Map<String, Object> context, LocalDate businessDate)
    {
        this.rule = rule;
        this.context = context;
        this.businessDate = businessDate;
    }

    public SysNumberRule getRule() { return rule; }

    public Map<String, Object> getContext() { return context; }

    public LocalDate getBusinessDate() { return businessDate; }

    public Long getSequenceValue() { return sequenceValue; }
    public void setSequenceValue(Long sequenceValue) { this.sequenceValue = sequenceValue; }

    public String getSequenceKey() { return sequenceKey; }
    public void setSequenceKey(String sequenceKey) { this.sequenceKey = sequenceKey; }

    public String getPeriodKey() { return periodKey; }
    public void setPeriodKey(String periodKey) { this.periodKey = periodKey; }

    public String getFormattedSequence() { return formattedSequence; }
    public void setFormattedSequence(String formattedSequence) { this.formattedSequence = formattedSequence; }

    public boolean isPreviewMode() { return previewMode; }
    public void setPreviewMode(boolean previewMode) { this.previewMode = previewMode; }
}
