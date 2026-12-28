
package com.bory.weaver.pojo.yunqiao.res.vo;

import java.io.Serializable;

public class OaUserData
implements Serializable {
    private String corpKey;
    private String hrmUserKey;
    private String ebOutsysKey;
    private String outUserKey;
    private String outUserId;
    private String outEmployeeId;
    private String outUserName;
    private Integer dataOrigin;
    private String id;
    private String tenantKey;

    public String getId() {
        return this.id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getTenantKey() {
        return this.tenantKey;
    }

    public void setTenantKey(String tenantKey) {
        this.tenantKey = tenantKey;
    }

    public String getCorpKey() {
        return this.corpKey;
    }

    public void setCorpKey(String corpKey) {
        this.corpKey = corpKey;
    }

    public String getHrmUserKey() {
        return this.hrmUserKey;
    }

    public void setHrmUserKey(String hrmUserKey) {
        this.hrmUserKey = hrmUserKey;
    }

    public String getEbOutsysKey() {
        return this.ebOutsysKey;
    }

    public void setEbOutsysKey(String ebOutsysKey) {
        this.ebOutsysKey = ebOutsysKey;
    }

    public String getOutUserKey() {
        return this.outUserKey;
    }

    public void setOutUserKey(String outUserKey) {
        this.outUserKey = outUserKey;
    }

    public String getOutUserId() {
        return this.outUserId;
    }

    public void setOutUserId(String outUserId) {
        this.outUserId = outUserId;
    }

    public String getOutEmployeeId() {
        return this.outEmployeeId;
    }

    public void setOutEmployeeId(String outEmployeeId) {
        this.outEmployeeId = outEmployeeId;
    }

    public String getOutUserName() {
        return this.outUserName;
    }

    public void setOutUserName(String outUserName) {
        this.outUserName = outUserName;
    }

    public Integer getDataOrigin() {
        return this.dataOrigin;
    }

    public void setDataOrigin(Integer dataOrigin) {
        this.dataOrigin = dataOrigin;
    }
}

