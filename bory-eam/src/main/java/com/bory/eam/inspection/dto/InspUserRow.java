package com.bory.eam.inspection.dto;

/** 执行人只读快照来源：sys_user + sys_dept。 */
public class InspUserRow {

    private Long id;
    private String username;
    private String name;
    private Long deptId;
    private String deptName;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public Long getDeptId() {
        return deptId;
    }

    public void setDeptId(Long deptId) {
        this.deptId = deptId;
    }

    public String getDeptName() {
        return deptName;
    }

    public void setDeptName(String deptName) {
        this.deptName = deptName;
    }

    public String displayName() {
        if (name != null && !name.isBlank()) {
            return name.trim();
        }
        return username == null ? null : username.trim();
    }
}
