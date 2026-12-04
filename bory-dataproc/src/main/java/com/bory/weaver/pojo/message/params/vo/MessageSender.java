
package com.bory.weaver.pojo.message.params.vo;

import java.io.Serializable;

public class MessageSender
implements Serializable {
    private String employeeId;
    private String tenantKey;
    private String name;

    public MessageSender() {
    }

    public MessageSender(String employeeId, String tenantKey, String name) {
        this.employeeId = employeeId;
        this.tenantKey = tenantKey;
        this.name = name;
    }

    public String getName() {
        return this.name;
    }

    public void setName(String name) {
        this.name = name;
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

