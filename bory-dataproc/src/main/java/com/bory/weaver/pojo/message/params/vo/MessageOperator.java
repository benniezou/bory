
package com.bory.weaver.pojo.message.params.vo;

import java.io.Serializable;

public class MessageOperator
implements Serializable {
    private String employeeId;
    private String tenantKey;

    public MessageOperator() {
    }

    public MessageOperator(String employeeId, String tenantKey) {
        this.employeeId = employeeId;
        this.tenantKey = tenantKey;
    }

    public String getEmployeeId() {
        return this.employeeId;
    }

    public void setEmployeeId(String employeeId) {
        this.employeeId = employeeId;
    }

    public String getTenantKey() {
        return this.tenantKey;
    }

    public void setTenantKey(String tenantKey) {
        this.tenantKey = tenantKey;
    }
}

