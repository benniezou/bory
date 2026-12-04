
package com.bory.weaver.pojo.attend.params;

import java.io.Serializable;
import java.util.List;

public class AttendVo
implements Serializable {
    private String accessToken;
    private List<Long> userIds;
    private String startDate;
    private String endDate;
    private Boolean onlyNormal;
    private Long userid;
    private String beginDate;
    private List<Long> empIds;

    public String getBeginDate() {
        return this.beginDate;
    }

    public void setBeginDate(String beginDate) {
        this.beginDate = beginDate;
    }

    public List<Long> getEmpIds() {
        return this.empIds;
    }

    public void setEmpIds(List<Long> empIds) {
        this.empIds = empIds;
    }

    public Long getUserid() {
        return this.userid;
    }

    public void setUserid(Long userid) {
        this.userid = userid;
    }

    public AttendVo() {
    }

    public AttendVo(String accessToken, List<Long> userIds, String startDate, String endDate) {
        this.accessToken = accessToken;
        this.userIds = userIds;
        this.startDate = startDate;
        this.endDate = endDate;
    }

    public AttendVo(String accessToken, List<Long> userIds, String startDate, String endDate, Boolean onlyNormal) {
        this.accessToken = accessToken;
        this.userIds = userIds;
        this.startDate = startDate;
        this.endDate = endDate;
        this.onlyNormal = onlyNormal;
    }

    public String getAccessToken() {
        return this.accessToken;
    }

    public void setAccessToken(String accessToken) {
        this.accessToken = accessToken;
    }

    public List<Long> getUserIds() {
        return this.userIds;
    }

    public void setUserIds(List<Long> userIds) {
        this.userIds = userIds;
    }

    public String getStartDate() {
        return this.startDate;
    }

    public void setStartDate(String startDate) {
        this.startDate = startDate;
    }

    public String getEndDate() {
        return this.endDate;
    }

    public void setEndDate(String endDate) {
        this.endDate = endDate;
    }

    public Boolean getOnlyNormal() {
        return this.onlyNormal;
    }

    public void setOnlyNormal(Boolean onlyNormal) {
        this.onlyNormal = onlyNormal;
    }
}

