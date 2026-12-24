
package com.bory.weaver.pojo.dept.res;

import java.io.Serializable;

public class DeptCreate
implements Serializable {
    private Long depId;

    public Long getDepId() {
        return this.depId;
    }

    public void setDepId(Long depId) {
        this.depId = depId;
    }
}

