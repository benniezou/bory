package com.bory.gad.visitor.vo;

/**
 * 访客敏感资料访问日志出参。
 */
public class VisitorDataAccessLogVO {

    private String id;

    private String companyId;

    private String visitorId;

    private String dataType;

    private String accessAction;

    private String accessReason;

    private String operatorId;

    private String accessResult;

    private String accessedAt;

    private String clientIp;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getCompanyId() { return companyId; }
    public void setCompanyId(String companyId) { this.companyId = companyId; }
    public String getVisitorId() { return visitorId; }
    public void setVisitorId(String visitorId) { this.visitorId = visitorId; }
    public String getDataType() { return dataType; }
    public void setDataType(String dataType) { this.dataType = dataType; }
    public String getAccessAction() { return accessAction; }
    public void setAccessAction(String accessAction) { this.accessAction = accessAction; }
    public String getAccessReason() { return accessReason; }
    public void setAccessReason(String accessReason) { this.accessReason = accessReason; }
    public String getOperatorId() { return operatorId; }
    public void setOperatorId(String operatorId) { this.operatorId = operatorId; }
    public String getAccessResult() { return accessResult; }
    public void setAccessResult(String accessResult) { this.accessResult = accessResult; }
    public String getAccessedAt() { return accessedAt; }
    public void setAccessedAt(String accessedAt) { this.accessedAt = accessedAt; }
    public String getClientIp() { return clientIp; }
    public void setClientIp(String clientIp) { this.clientIp = clientIp; }
}
