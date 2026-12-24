
package com.bory.weaver.pojo.architecture.params;

import java.io.Serializable;
import java.util.List;

public class ArchitectureVo
implements Serializable {
    private String accessToken;
    private List<Long> ids;
    private String wid;
    private String startTime;
    private String endTime;
    private List<String> urlList;

    public String getAccessToken() {
        return this.accessToken;
    }

    public void setAccessToken(String accessToken) {
        this.accessToken = accessToken;
    }

    public List<Long> getIds() {
        return this.ids;
    }

    public void setIds(List<Long> ids) {
        this.ids = ids;
    }

    public String getWid() {
        return this.wid;
    }

    public void setWid(String wid) {
        this.wid = wid;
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

    public List<String> getUrlList() {
        return this.urlList;
    }

    public void setUrlList(List<String> urlList) {
        this.urlList = urlList;
    }
}

