
package com.bory.weaver.pojo.flow.res.vo;

import java.io.Serializable;
import java.util.Map;

public class FormData
implements Serializable {
    private Long id;
    private String createTime;
    private String module;
    private String name;
    private String dataStatus;
    private Map<String, String> fileDownload_Urls;
    private Map<String, String> dataDetails;

    public Long getId() {
        return this.id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getCreateTime() {
        return this.createTime;
    }

    public void setCreateTime(String createTime) {
        this.createTime = createTime;
    }

    public String getModule() {
        return this.module;
    }

    public void setModule(String module) {
        this.module = module;
    }

    public String getName() {
        return this.name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getDataStatus() {
        return this.dataStatus;
    }

    public void setDataStatus(String dataStatus) {
        this.dataStatus = dataStatus;
    }

    public Map<String, String> getFileDownload_Urls() {
        return this.fileDownload_Urls;
    }

    public void setFileDownload_Urls(Map<String, String> fileDownload_Urls) {
        this.fileDownload_Urls = fileDownload_Urls;
    }

    public Map<String, String> getDataDetails() {
        return this.dataDetails;
    }

    public void setDataDetails(Map<String, String> dataDetails) {
        this.dataDetails = dataDetails;
    }
}

