package com.bory.pmc.domain.dto;

import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

/**
 * 计划变更单新建/修改入参（新建与 DRAFT 修改共用）。
 * <p>
 * 入参刻意不收的东西：changeNo（编码中心 PMC_CHANGE 发号）、sourceDocNo 与行上的
 * bizNo/oldValue（服务端按 bizType+bizId 查库回填，不信前端）、lineNo（服务端按 10 步进重排）、
 * 审核/生效状态列（走独立动作接口）。行只收「字段名 + 新值」，字段名必须在
 * {@code GET /pmc/change/fields} 白名单内，新值由服务端解析、规范化并做范围校验。
 * </p>
 *
 * @author bory
 * @date 2026-12-09
 */
public class PmcChangeSaveRequest
{
    /** 主键ID（修改必填，新建为空） */
    private Long id;

    /** 被变更对象类型：MPS_LINE/SCHEDULE_TASK */
    @NotBlank(message = "被变更对象类型与ID不能为空")
    @Pattern(regexp = "\\s*(MPS_LINE|SCHEDULE_TASK)\\s*", message = "不支持的被变更对象类型")
    private String bizType;

    /** 被变更对象ID（整单锁定一个目标对象，行全部作用于它） */
    @NotNull(message = "被变更对象类型与ID不能为空")
    private Long bizId;

    /** 变更类型：MPS/SCHEDULE/QTY/DATE/CANCEL（字典 erp_pmc_change_type） */
    @NotBlank(message = "变更类型不合法（字典 erp_pmc_change_type：MPS/SCHEDULE/QTY/DATE/CANCEL）")
    @Pattern(regexp = "\\s*(MPS|SCHEDULE|QTY|DATE|CANCEL)\\s*", message = "变更类型不合法（字典 erp_pmc_change_type：MPS/SCHEDULE/QTY/DATE/CANCEL）")
    private String changeType;

    /** 变更原因（必填，≤500 字） */
    @NotBlank(message = "变更原因不能为空")
    private String changeReason;

    /** 单据备注 */
    private String remark;

    /** 变更行 */
    private List<@Valid Line> lines;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getBizType() { return bizType; }
    public void setBizType(String bizType) { this.bizType = bizType; }

    public Long getBizId() { return bizId; }
    public void setBizId(Long bizId) { this.bizId = bizId; }

    public String getChangeType() { return changeType; }
    public void setChangeType(String changeType) { this.changeType = changeType; }

    public String getChangeReason() { return changeReason; }
    public void setChangeReason(String changeReason) { this.changeReason = changeReason; }

    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }

    public List<Line> getLines() { return lines; }
    public void setLines(List<Line> lines) { this.lines = lines; }

    /** 变更行入参：字段名 + 变更后值（文本），old 值与行号由服务端生成 */
    public static class Line
    {
        /** 变更字段名（实体属性名，须在白名单内，如 planQty / planStartDate） */
        @NotBlank(message = "明细行字段名不能为空")
        private String fieldName;

        /** 变更后值（文本；数字/日期由服务端解析并规范化） */
        private String newValue;

        public String getFieldName() { return fieldName; }
        public void setFieldName(String fieldName) { this.fieldName = fieldName; }

        public String getNewValue() { return newValue; }
        public void setNewValue(String newValue) { this.newValue = newValue; }
    }

    /**
     * 审核入参（PUT /pmc/change/{id}/audit）。
     * <p>
     * approved=true 通过（APPROVED，等待生效）；false 驳回（REJECTED，记录意见）。
     * 驳回不自动释放目标对象——驳回后可改单重提（先退回 DRAFT 的编辑动作本期未开放，改单需新建）。
     * </p>
     */
    public static class AuditRequest
    {
        /** 是否通过 */
        @NotNull(message = "审核结论（approved）不能为空")
        private Boolean approved;

        /** 审核意见 */
        private String auditRemark;

        public Boolean getApproved() { return approved; }
        public void setApproved(Boolean approved) { this.approved = approved; }

        public String getAuditRemark() { return auditRemark; }
        public void setAuditRemark(String auditRemark) { this.auditRemark = auditRemark; }
    }
}
