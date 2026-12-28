
package com.bory.weaver.pojo.form.res.vo;

import java.io.Serializable;

public class DataReport
implements Serializable {
    private String createTime;
    private FormReporter creator;
    private String formData;
    private String id;
    private String name;
    private String reportSource;
    private FormReporter reporter;
    private String status;
    private String tenantKey;

    public String getTenantKey() {
        return this.tenantKey;
    }

    public void setTenantKey(String tenantKey) {
        this.tenantKey = tenantKey;
    }

    public String getCreateTime() {
        return this.createTime;
    }

    public void setCreateTime(String createTime) {
        this.createTime = createTime;
    }

    public FormReporter getCreator() {
        return this.creator;
    }

    public void setCreator(FormReporter creator) {
        this.creator = creator;
    }

    public String getFormData() {
        return this.formData;
    }

    public void setFormData(String formData) {
        this.formData = formData;
    }

    public String getId() {
        return this.id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getName() {
        return this.name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getReportSource() {
        return this.reportSource;
    }

    public void setReportSource(String reportSource) {
        this.reportSource = reportSource;
    }

    public FormReporter getReporter() {
        return this.reporter;
    }

    public void setReporter(FormReporter reporter) {
        this.reporter = reporter;
    }

    public String getStatus() {
        return this.status;
    }

    public void setStatus(String status) {
        this.status = status;
    }
}

