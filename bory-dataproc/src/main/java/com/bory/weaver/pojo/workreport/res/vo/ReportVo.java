
package com.bory.weaver.pojo.workreport.res.vo;

import java.io.Serializable;
import java.util.List;

public class ReportVo
implements Serializable {
    private List<ReportInfo> reports;
    private String userId;
    private String userName;
    private List<StatusVo> statusList;

    public List<ReportInfo> getReports() {
        return this.reports;
    }

    public void setReports(List<ReportInfo> reports) {
        this.reports = reports;
    }

    public String getUserId() {
        return this.userId;
    }

    public void setUserId(String userId) {
        this.userId = userId;
    }

    public String getUserName() {
        return this.userName;
    }

    public void setUserName(String userName) {
        this.userName = userName;
    }

    public List<StatusVo> getStatusList() {
        return this.statusList;
    }

    public void setStatusList(List<StatusVo> statusList) {
        this.statusList = statusList;
    }
}

