package com.bory.pm.domain.dto;

import jakarta.validation.constraints.NotNull;

/**
 * 任务-SOP 绑定请求（pm-spec §8.3 POST /pm/task/{taskId}/sop-bindings，写 binding_* 五要素）
 *
 * @author bory
 * @date 2026-12-27
 */
public class TaskSopBindDTO
{
    /** SOP 主档ID（必填；引用有效性走 SopReferenceReader，悬空登记不阻断） */
    @NotNull(message = "SOP ID不能为空")
    private Long sopId;
    /** 锁定的 SOP 版本行ID；锁版时机=基线冻结，绑定期建议留空 */
    private Long sopVersionId;
    /** 绑定用途（缺省 EXECUTE） */
    private String bindingPurpose;
    /** 是否必须执行前确认，缺省 1 */
    private Integer requiredFlag;
    /** 是否需要执行人确认 ack，缺省 0 */
    private Integer ackRequired;
    /** 绑定原因 */
    private String bindingReason;

    public Long getSopId() { return sopId; }
    public void setSopId(Long sopId) { this.sopId = sopId; }
    public Long getSopVersionId() { return sopVersionId; }
    public void setSopVersionId(Long sopVersionId) { this.sopVersionId = sopVersionId; }
    public String getBindingPurpose() { return bindingPurpose; }
    public void setBindingPurpose(String bindingPurpose) { this.bindingPurpose = bindingPurpose; }
    public Integer getRequiredFlag() { return requiredFlag; }
    public void setRequiredFlag(Integer requiredFlag) { this.requiredFlag = requiredFlag; }
    public Integer getAckRequired() { return ackRequired; }
    public void setAckRequired(Integer ackRequired) { this.ackRequired = ackRequired; }
    public String getBindingReason() { return bindingReason; }
    public void setBindingReason(String bindingReason) { this.bindingReason = bindingReason; }
}
