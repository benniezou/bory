package com.bory.gad.visitor.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 访客敏感资料访问审计（表 gad_visitor_data_access_log，追加式）。
 */
@TableName("gad_visitor_data_access_log")
public class VisitorDataAccessLog implements Serializable {

    private static final long serialVersionUID = 1L;

    public static final String DATA_IDENTITY = "IDENTITY";

    public static final String DATA_MOBILE = "MOBILE";

    public static final String DATA_EMAIL = "EMAIL";

    public static final String DATA_ATTACHMENT = "ATTACHMENT";

    public static final String DATA_PROFILE = "PROFILE";

    public static final String ACTION_VIEW = "VIEW";

    public static final String ACTION_EXPORT = "EXPORT";

    public static final String ACTION_DOWNLOAD = "DOWNLOAD";

    public static final String ACTION_UPDATE = "UPDATE";

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @TableField("company_id")
    private Long companyId;

    @TableField("visitor_id")
    private Long visitorId;

    @TableField("data_type")
    private String dataType;

    @TableField("access_action")
    private String accessAction;

    @TableField("access_reason")
    private String accessReason;

    @TableField("operator_id")
    private Long operatorId;

    @TableField("access_result")
    private String accessResult;

    @TableField("accessed_at")
    private LocalDateTime accessedAt;

    @TableField("client_ip")
    private String clientIp;

    @TableField("created_at")
    private LocalDateTime createdAt;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getCompanyId() {
        return companyId;
    }

    public void setCompanyId(Long companyId) {
        this.companyId = companyId;
    }

    public Long getVisitorId() {
        return visitorId;
    }

    public void setVisitorId(Long visitorId) {
        this.visitorId = visitorId;
    }

    public String getDataType() {
        return dataType;
    }

    public void setDataType(String dataType) {
        this.dataType = dataType;
    }

    public String getAccessAction() {
        return accessAction;
    }

    public void setAccessAction(String accessAction) {
        this.accessAction = accessAction;
    }

    public String getAccessReason() {
        return accessReason;
    }

    public void setAccessReason(String accessReason) {
        this.accessReason = accessReason;
    }

    public Long getOperatorId() {
        return operatorId;
    }

    public void setOperatorId(Long operatorId) {
        this.operatorId = operatorId;
    }

    public String getAccessResult() {
        return accessResult;
    }

    public void setAccessResult(String accessResult) {
        this.accessResult = accessResult;
    }

    public LocalDateTime getAccessedAt() {
        return accessedAt;
    }

    public void setAccessedAt(LocalDateTime accessedAt) {
        this.accessedAt = accessedAt;
    }

    public String getClientIp() {
        return clientIp;
    }

    public void setClientIp(String clientIp) {
        this.clientIp = clientIp;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }
}
