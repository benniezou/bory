
package com.bory.weaver.pojo.mainline.res.vo;

import java.io.Serializable;

public class FormOperator
implements Serializable {
    private Long employeeId;
    private Long id;

    public Long getEmployeeId() {
        return this.employeeId;
    }

    public void setEmployeeId(Long employeeId) {
        this.employeeId = employeeId;
    }

    public Long getId() {
        return this.id;
    }

    public void setId(Long id) {
        this.id = id;
    }
}

