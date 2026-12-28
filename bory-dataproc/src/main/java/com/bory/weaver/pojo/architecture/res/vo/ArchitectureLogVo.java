
package com.bory.weaver.pojo.architecture.res.vo;

import java.io.Serializable;
import java.util.List;

public class ArchitectureLogVo
implements Serializable {
    private String traceid;
    private String from;
    private String clientIp;
    private String serverIp;
    private String startTime;
    private String endTime;
    private String mesl;
    private String result;
    private String module_type;
    private String servicename;
    private String exception;
    private String type;
    private String requestUri;
    private String uid;
    private String tenantId;
    private List<ChildList> childList;

    public String getTraceid() {
        return this.traceid;
    }

    public void setTraceid(String traceid) {
        this.traceid = traceid;
    }

    public String getFrom() {
        return this.from;
    }

    public void setFrom(String from) {
        this.from = from;
    }

    public String getClientIp() {
        return this.clientIp;
    }

    public void setClientIp(String clientIp) {
        this.clientIp = clientIp;
    }

    public String getServerIp() {
        return this.serverIp;
    }

    public void setServerIp(String serverIp) {
        this.serverIp = serverIp;
    }

    public String getStartTime() {
        return this.startTime;
    }

    public void setStartTime(String startTime) {
        this.startTime = startTime;
    }

    public String getEndTime() {
        return this.endTime;
    }

    public void setEndTime(String endTime) {
        this.endTime = endTime;
    }

    public String getMesl() {
        return this.mesl;
    }

    public void setMesl(String mesl) {
        this.mesl = mesl;
    }

    public String getResult() {
        return this.result;
    }

    public void setResult(String result) {
        this.result = result;
    }

    public String getModule_type() {
        return this.module_type;
    }

    public void setModule_type(String module_type) {
        this.module_type = module_type;
    }

    public String getServicename() {
        return this.servicename;
    }

    public void setServicename(String servicename) {
        this.servicename = servicename;
    }

    public String getException() {
        return this.exception;
    }

    public void setException(String exception) {
        this.exception = exception;
    }

    public String getType() {
        return this.type;
    }

    public void setType(String type) {
        this.type = type;
    }

    public String getRequestUri() {
        return this.requestUri;
    }

    public void setRequestUri(String requestUri) {
        this.requestUri = requestUri;
    }

    public String getUid() {
        return this.uid;
    }

    public void setUid(String uid) {
        this.uid = uid;
    }

    public String getTenantId() {
        return this.tenantId;
    }

    public void setTenantId(String tenantId) {
        this.tenantId = tenantId;
    }

    public List<ChildList> getChildList() {
        return this.childList;
    }

    public void setChildList(List<ChildList> childList) {
        this.childList = childList;
    }
}

