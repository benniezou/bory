
package com.bory.weaver.pojo.architecture.res.vo;

import java.io.Serializable;
import java.util.List;

public class ChildList
implements Serializable {
    private String from;
    private String serverIp;
    private String startTime;
    private String endTime;
    private String mesl;
    private String result;
    private String module_type;
    private String servicename;
    private String exception;
    private String type;
    private String context;
    private List<String> childList;

    public String getFrom() {
        return this.from;
    }

    public void setFrom(String from) {
        this.from = from;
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

    public String getContext() {
        return this.context;
    }

    public void setContext(String context) {
        this.context = context;
    }

    public List<String> getChildList() {
        return this.childList;
    }

    public void setChildList(List<String> childList) {
        this.childList = childList;
    }
}

