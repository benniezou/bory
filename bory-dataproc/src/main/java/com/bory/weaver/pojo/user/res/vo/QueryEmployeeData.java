
package com.bory.weaver.pojo.user.res.vo;

import java.io.Serializable;
import java.util.List;

public class QueryEmployeeData
implements Serializable {
    private Integer current;
    private Long total;
    private List<EmployeeData> data;
    private Integer pageSize;

    public Integer getCurrent() {
        return this.current;
    }

    public void setCurrent(Integer current) {
        this.current = current;
    }

    public Long getTotal() {
        return this.total;
    }

    public void setTotal(Long total) {
        this.total = total;
    }

    public List<EmployeeData> getData() {
        return this.data;
    }

    public void setData(List<EmployeeData> data) {
        this.data = data;
    }

    public Integer getPageSize() {
        return this.pageSize;
    }

    public void setPageSize(Integer pageSize) {
        this.pageSize = pageSize;
    }
}

