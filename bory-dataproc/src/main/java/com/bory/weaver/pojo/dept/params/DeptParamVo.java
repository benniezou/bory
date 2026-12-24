
package com.bory.weaver.pojo.dept.params;

public class DeptParamVo {
    private Long parentId;
    private String accessToken;
    private String name;
    private String description;
    private Integer disporder;
    private String code;
    private Long deptId;

    public DeptParamVo() {
    }

    public DeptParamVo(Long parentId, String accessToken, String name, String description, Integer disporder, String code) {
        this.parentId = parentId;
        this.accessToken = accessToken;
        this.name = name;
        this.description = description;
        this.disporder = disporder;
        this.code = code;
    }

    public DeptParamVo(Long parentId, String accessToken, String name, String description, Integer disporder, String code, Long deptId) {
        this.parentId = parentId;
        this.accessToken = accessToken;
        this.name = name;
        this.description = description;
        this.disporder = disporder;
        this.code = code;
        this.deptId = deptId;
    }

    public void setParentId(Long parentId) {
        this.parentId = parentId;
    }

    public Long getParentId() {
        return this.parentId;
    }

    public void setAccessToken(String accessToken) {
        this.accessToken = accessToken;
    }

    public String getAccessToken() {
        return this.accessToken;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getName() {
        return this.name;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getDescription() {
        return this.description;
    }

    public Integer getDisporder() {
        return this.disporder;
    }

    public void setDisporder(Integer disporder) {
        this.disporder = disporder;
    }

    public String getCode() {
        return this.code;
    }

    public void setCode(String code) {
        this.code = code;
    }

    public Long getDeptId() {
        return this.deptId;
    }

    public void setDeptId(Long deptId) {
        this.deptId = deptId;
    }
}

