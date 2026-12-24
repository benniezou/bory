
package com.bory.weaver.pojo.dept.res;

import com.bory.weaver.pojo.MessageResult;

public class DeptVo
extends MessageResult {
    private DeptInfo department;

    public DeptInfo getDepartment() {
        return this.department;
    }

    public void setDepartment(DeptInfo department) {
        this.department = department;
    }
}

