
package com.bory.weaver.pojo.dept.res;

import com.bory.weaver.pojo.MessageResult;

import java.util.List;

public class DeptList
extends MessageResult {
    private List<DeptInfo> department;

    public List<DeptInfo> getDepartment() {
        return this.department;
    }

    public void setDepartment(List<DeptInfo> department) {
        this.department = department;
    }
}

