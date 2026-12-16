package com.bory.gad.visitor.dto;

/** 携带物品出入核对请求（ENTRY 入厂 / EXIT 离厂）。 */
public class BelongingCheckRequest {

    private Long companyId;

    /** 乐观锁版本（必填，取详情返回值） */
    private Integer version;

    /** ENTRY/EXIT */
    private String eventType;

    /** 本次核对数量（字符串，可空默认 1，须大于 0） */
    private String quantity;

    /** MATCHED/DIFFERENT/EXCEPTION */
    private String checkResult;

    private String differenceNote;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Integer getVersion() { return version; }
    public void setVersion(Integer version) { this.version = version; }
    public String getEventType() { return eventType; }
    public void setEventType(String eventType) { this.eventType = eventType; }
    public String getQuantity() { return quantity; }
    public void setQuantity(String quantity) { this.quantity = quantity; }
    public String getCheckResult() { return checkResult; }
    public void setCheckResult(String checkResult) { this.checkResult = checkResult; }
    public String getDifferenceNote() { return differenceNote; }
    public void setDifferenceNote(String differenceNote) { this.differenceNote = differenceNote; }
}
