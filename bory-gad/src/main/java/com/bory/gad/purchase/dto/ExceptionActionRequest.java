package com.bory.gad.purchase.dto;

import java.time.LocalDate;
import java.util.List;

/**
 * 异常工单动作入参（GAD-02.1.10 §7 动作矩阵）。
 *
 * <p>动作码由端点决定，不由前端传：assign / process / resolve / review / close / reopen / cancel。
 * 每个动作都要落 gad_exception_action + 状态日志，重开同时累加 reopen_count。
 */
public class ExceptionActionRequest {

    private Long companyId;

    /** 工单主键。 */
    private Long id;

    /** 乐观锁版本，必填。 */
    private Integer version;

    /** 动作说明：驳回、重开、取消必填。 */
    private String note;

    /** 分派 / 改派目标处理人。 */
    private Long assignedTo;

    private Long orgId;

    /** 处理结论（resolve 必填）。 */
    private String resolution;

    /** CORRECTED / REVERSED / WAIVED / CLOSED_WITH_NOTE / OTHER。 */
    private String resolutionType;

    /** 调整后期限。 */
    private LocalDate dueDate;

    private List<String> attachmentRefs;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Integer getVersion() { return version; }
    public void setVersion(Integer version) { this.version = version; }
    public String getNote() { return note; }
    public void setNote(String note) { this.note = note; }
    public Long getAssignedTo() { return assignedTo; }
    public void setAssignedTo(Long assignedTo) { this.assignedTo = assignedTo; }
    public Long getOrgId() { return orgId; }
    public void setOrgId(Long orgId) { this.orgId = orgId; }
    public String getResolution() { return resolution; }
    public void setResolution(String resolution) { this.resolution = resolution; }
    public String getResolutionType() { return resolutionType; }
    public void setResolutionType(String resolutionType) { this.resolutionType = resolutionType; }
    public LocalDate getDueDate() { return dueDate; }
    public void setDueDate(LocalDate dueDate) { this.dueDate = dueDate; }
    public List<String> getAttachmentRefs() { return attachmentRefs; }
    public void setAttachmentRefs(List<String> attachmentRefs) { this.attachmentRefs = attachmentRefs; }
}
