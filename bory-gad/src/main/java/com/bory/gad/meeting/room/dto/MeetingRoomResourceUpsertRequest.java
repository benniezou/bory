package com.bory.gad.meeting.room.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** 会议室办公资源配置新增/修改请求。 */
public class MeetingRoomResourceUpsertRequest {

    private Long id;

    private Long companyId;

    private Long roomId;

    /** GAD-03 办公资源ID */
    private Long resourceId;

    /** PROJECTOR/DISPLAY/VIDEO/AUDIO/MICROPHONE/COMPUTER/OTHER */
    private String resourceRole;

    /** 配置数量，默认 1，必须大于 0 */
    private BigDecimal quantity;

    /** 0/1，默认 0 */
    private Integer isRequired;

    /** 0/1，默认 1 */
    private Integer isPermanent;

    private LocalDateTime validFrom;

    private LocalDateTime validTo;

    private String remark;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getRoomId() { return roomId; }
    public void setRoomId(Long roomId) { this.roomId = roomId; }
    public Long getResourceId() { return resourceId; }
    public void setResourceId(Long resourceId) { this.resourceId = resourceId; }
    public String getResourceRole() { return resourceRole; }
    public void setResourceRole(String resourceRole) { this.resourceRole = resourceRole; }
    public BigDecimal getQuantity() { return quantity; }
    public void setQuantity(BigDecimal quantity) { this.quantity = quantity; }
    public Integer getIsRequired() { return isRequired; }
    public void setIsRequired(Integer isRequired) { this.isRequired = isRequired; }
    public Integer getIsPermanent() { return isPermanent; }
    public void setIsPermanent(Integer isPermanent) { this.isPermanent = isPermanent; }
    public LocalDateTime getValidFrom() { return validFrom; }
    public void setValidFrom(LocalDateTime validFrom) { this.validFrom = validFrom; }
    public LocalDateTime getValidTo() { return validTo; }
    public void setValidTo(LocalDateTime validTo) { this.validTo = validTo; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
}
