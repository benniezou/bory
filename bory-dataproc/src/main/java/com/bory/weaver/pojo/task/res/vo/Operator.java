
package com.bory.weaver.pojo.task.res.vo;

import java.io.Serializable;

public class Operator
implements Serializable {
    private Long id;
    private Long employeeId;

    public Long getId() {
        return this.id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getEmployeeId() {
        return this.employeeId;
    }

    public void setEmployeeId(Long employeeId) {
        this.employeeId = employeeId;
    }
}

