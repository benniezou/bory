
package com.bory.weaver.pojo.crm.params.contact.comment;

import java.io.Serializable;

public class CrmCommentVo
implements Serializable {
    private String accessToken;
    private Long userid;
    private String modules;
    private String permissionType;
    private Long pageNo;
    private Long pageSize;
    private CrmCommentConditionVo commentFilter;

    public String getAccessToken() {
        return this.accessToken;
    }

    public void setAccessToken(String accessToken) {
        this.accessToken = accessToken;
    }

    public Long getUserid() {
        return this.userid;
    }

    public void setUserid(Long userid) {
        this.userid = userid;
    }

    public String getModules() {
        return this.modules;
    }

    public void setModules(String modules) {
        this.modules = modules;
    }

    public String getPermissionType() {
        return this.permissionType;
    }

    public void setPermissionType(String permissionType) {
        this.permissionType = permissionType;
    }

    public Long getPageNo() {
        return this.pageNo;
    }

    public void setPageNo(Long pageNo) {
        this.pageNo = pageNo;
    }

    public Long getPageSize() {
        return this.pageSize;
    }

    public void setPageSize(Long pageSize) {
        this.pageSize = pageSize;
    }

    public CrmCommentConditionVo getCommentFilter() {
        return this.commentFilter;
    }

    public void setCommentFilter(CrmCommentConditionVo commentFilter) {
        this.commentFilter = commentFilter;
    }
}

