
package com.bory.weaver.pojo.flow.res.vo;

import java.io.Serializable;

public class NodeOperator
implements Serializable {
    private String userId;
    private String departMentId;
    private Integer deleteType;
    private String avatarUrl;
    private String userName;
    private boolean admin;
    private Integer secLevel;
    private String tenantKey;
    private String status;
    private String sex;
    private String type;
    private Long mainUserId;
    private Integer orders;
    private Integer selectOrder;
    private Long create_date;
    private boolean detachAdmin;
    private String tenantKeyLower;
    private boolean resignationStatus;

    public String getUserId() {
        return this.userId;
    }

    public void setUserId(String userId) {
        this.userId = userId;
    }

    public String getDepartMentId() {
        return this.departMentId;
    }

    public void setDepartMentId(String departMentId) {
        this.departMentId = departMentId;
    }

    public Integer getDeleteType() {
        return this.deleteType;
    }

    public void setDeleteType(Integer deleteType) {
        this.deleteType = deleteType;
    }

    public String getAvatarUrl() {
        return this.avatarUrl;
    }

    public void setAvatarUrl(String avatarUrl) {
        this.avatarUrl = avatarUrl;
    }

    public String getUserName() {
        return this.userName;
    }

    public void setUserName(String userName) {
        this.userName = userName;
    }

    public boolean isAdmin() {
        return this.admin;
    }

    public void setAdmin(boolean admin) {
        this.admin = admin;
    }

    public Integer getSecLevel() {
        return this.secLevel;
    }

    public void setSecLevel(Integer secLevel) {
        this.secLevel = secLevel;
    }

    public String getTenantKey() {
        return this.tenantKey;
    }

    public void setTenantKey(String tenantKey) {
        this.tenantKey = tenantKey;
    }

    public String getStatus() {
        return this.status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String getSex() {
        return this.sex;
    }

    public void setSex(String sex) {
        this.sex = sex;
    }

    public String getType() {
        return this.type;
    }

    public void setType(String type) {
        this.type = type;
    }

    public Long getMainUserId() {
        return this.mainUserId;
    }

    public void setMainUserId(Long mainUserId) {
        this.mainUserId = mainUserId;
    }

    public Integer getOrders() {
        return this.orders;
    }

    public void setOrders(Integer orders) {
        this.orders = orders;
    }

    public Integer getSelectOrder() {
        return this.selectOrder;
    }

    public void setSelectOrder(Integer selectOrder) {
        this.selectOrder = selectOrder;
    }

    public Long getCreate_date() {
        return this.create_date;
    }

    public void setCreate_date(Long create_date) {
        this.create_date = create_date;
    }

    public boolean isDetachAdmin() {
        return this.detachAdmin;
    }

    public void setDetachAdmin(boolean detachAdmin) {
        this.detachAdmin = detachAdmin;
    }

    public String getTenantKeyLower() {
        return this.tenantKeyLower;
    }

    public void setTenantKeyLower(String tenantKeyLower) {
        this.tenantKeyLower = tenantKeyLower;
    }

    public boolean isResignationStatus() {
        return this.resignationStatus;
    }

    public void setResignationStatus(boolean resignationStatus) {
        this.resignationStatus = resignationStatus;
    }
}

