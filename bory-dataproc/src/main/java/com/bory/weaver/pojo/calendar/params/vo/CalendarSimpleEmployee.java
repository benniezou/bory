
package com.bory.weaver.pojo.calendar.params.vo;

import java.io.Serializable;

public class CalendarSimpleEmployee
implements Serializable {
    private Long id;
    private String tenantKey;

    public Long getId() {
        return this.id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getTenantKey() {
        return this.tenantKey;
    }

    public void setTenantKey(String tenantKey) {
        this.tenantKey = tenantKey;
    }

    public CalendarSimpleEmployee() {
    }

    public CalendarSimpleEmployee(Long id, String tenantKey) {
        this.id = id;
        this.tenantKey = tenantKey;
    }
}

