
package com.bory.weaver.pojo.form.res.vo;

import java.io.Serializable;
import java.util.Map;

public class FormData
implements Serializable {
    private String createTime;
    private String updateTime;
    private String formData;
    private String id;
    private String name;
    private String reportSource;
    private FormReporter reporter;
    private String status;
    private String module;
    private String dataStatus;
    private Map<String, Object> fileDownload_Urls;
    private Map<String, Object> dataDetails;

    public String getUpdateTime() {
        return this.updateTime;
    }

    public void setUpdateTime(String updateTime) {
        this.updateTime = updateTime;
    }

    public String getModule() {
        return this.module;
    }

    public void setModule(String module) {
        this.module = module;
    }

    public String getDataStatus() {
        return this.dataStatus;
    }

    public void setDataStatus(String dataStatus) {
        this.dataStatus = dataStatus;
    }

    public Map<String, Object> getFileDownload_Urls() {
        return this.fileDownload_Urls;
    }

    public void setFileDownload_Urls(Map<String, Object> fileDownload_Urls) {
        this.fileDownload_Urls = fileDownload_Urls;
    }

    public Map<String, Object> getDataDetails() {
        return this.dataDetails;
    }

    public void setDataDetails(Map<String, Object> dataDetails) {
        this.dataDetails = dataDetails;
    }

    public String getCreateTime() {
        return this.createTime;
    }

    public void setCreateTime(String createTime) {
        this.createTime = createTime;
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

