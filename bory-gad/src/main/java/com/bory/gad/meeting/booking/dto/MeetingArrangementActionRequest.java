package com.bory.gad.meeting.booking.dto;

/** 会议安排动作请求（确认/驳回）。 */
public class MeetingArrangementActionRequest {

    /** 确认/驳回意见（写入审核历史 review_comment，可空） */
    private String reason;

    /** 意见别名（兼容前端 changeReason 字段） */
    private String changeReason;

    private String remark;

    /** 审核附件关系ID（sys_file_relation），可空 */
    private Long attachmentRelationId;

    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
    public String getChangeReason() { return changeReason; }
    public void setChangeReason(String changeReason) { this.changeReason = changeReason; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    public Long getAttachmentRelationId() { return attachmentRelationId; }
    public void setAttachmentRelationId(Long attachmentRelationId) { this.attachmentRelationId = attachmentRelationId; }
}
