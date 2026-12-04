
package com.bory.weaver.pojo.dept.params;

import java.io.Serializable;

public class DeptListParam
implements Serializable {
    private String accessToken;
    private String status;
    private String isDelete;
    private Long deptId;

    public DeptListParam() {
    }

    public DeptListParam(String accessToken, String status, String isDelete, Long deptId) {
        this.accessToken = accessToken;
        this.status = status;
        this.isDelete = isDelete;
        this.deptId = deptId;
    }

    public String getAccessToken() {
        return this.accessToken;
    }

    public void setAccessToken(String accessToken) {
        this.accessToken = accessToken;
    }

    public String getStatus() {
        return this.status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String getIsDelete() {
        return this.isDelete;
    }

    public void setIsDelete(String isDelete) {
        this.isDelete = isDelete;
    }

    public Long getDeptId() {
        return this.deptId;
    }

    public void setDeptId(Long deptId) {
        this.deptId = deptId;
    }
}

