package com.bory.gad.visitor.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 访客通行事件（表 gad_visitor_access_event，追加式，仅 created_at）。
 */
@TableName("gad_visitor_access_event")
public class VisitorAccessEvent implements Serializable {

    private static final long serialVersionUID = 1L;

    public static final String DIRECTION_IN = "IN";

    public static final String DIRECTION_OUT = "OUT";

    public static final String RESULT_ALLOWED = "ALLOWED";

    public static final String RESULT_DENIED = "DENIED";

    public static final String RESULT_ERROR = "ERROR";

    public static final String NUMBER_BUSINESS_TYPE = "GAD_VISITOR_ACCESS_EVENT";

    public static final String SOURCE_MANUAL = "MANUAL";

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @TableField("company_id")
    private Long companyId;

    @TableField("event_no")
    private String eventNo;

    @TableField("checkin_id")
    private Long checkinId;

    @TableField("pass_id")
    private Long passId;

    @TableField("visitor_id")
    private Long visitorId;

    @TableField("pass_card_no")
    private String passCardNo;

    @TableField("location_id")
    private Long locationId;

    @TableField("gate_name")
    private String gateName;

    @TableField("direction")
    private String direction;

    @TableField("event_at")
    private LocalDateTime eventAt;

    @TableField("event_source")
    private String eventSource;

    @TableField("access_result")
    private String accessResult;

    @TableField("deny_reason")
    private String denyReason;

    @TableField("device_event_id")
    private String deviceEventId;

    @TableField("operator_id")
    private Long operatorId;

    @TableField("raw_event_snapshot")
    private String rawEventSnapshot;

    @TableField("created_at")
    private LocalDateTime createdAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public String getEventNo() { return eventNo; }
    public void setEventNo(String eventNo) { this.eventNo = eventNo; }
    public Long getCheckinId() { return checkinId; }
    public void setCheckinId(Long checkinId) { this.checkinId = checkinId; }
    public Long getPassId() { return passId; }
    public void setPassId(Long passId) { this.passId = passId; }
    public Long getVisitorId() { return visitorId; }
    public void setVisitorId(Long visitorId) { this.visitorId = visitorId; }
    public String getPassCardNo() { return passCardNo; }
    public void setPassCardNo(String passCardNo) { this.passCardNo = passCardNo; }
    public Long getLocationId() { return locationId; }
    public void setLocationId(Long locationId) { this.locationId = locationId; }
    public String getGateName() { return gateName; }
    public void setGateName(String gateName) { this.gateName = gateName; }
    public String getDirection() { return direction; }
    public void setDirection(String direction) { this.direction = direction; }
    public LocalDateTime getEventAt() { return eventAt; }
    public void setEventAt(LocalDateTime eventAt) { this.eventAt = eventAt; }
    public String getEventSource() { return eventSource; }
    public void setEventSource(String eventSource) { this.eventSource = eventSource; }
    public String getAccessResult() { return accessResult; }
    public void setAccessResult(String accessResult) { this.accessResult = accessResult; }
    public String getDenyReason() { return denyReason; }
    public void setDenyReason(String denyReason) { this.denyReason = denyReason; }
    public String getDeviceEventId() { return deviceEventId; }
    public void setDeviceEventId(String deviceEventId) { this.deviceEventId = deviceEventId; }
    public Long getOperatorId() { return operatorId; }
    public void setOperatorId(Long operatorId) { this.operatorId = operatorId; }
    public String getRawEventSnapshot() { return rawEventSnapshot; }
    public void setRawEventSnapshot(String rawEventSnapshot) { this.rawEventSnapshot = rawEventSnapshot; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
