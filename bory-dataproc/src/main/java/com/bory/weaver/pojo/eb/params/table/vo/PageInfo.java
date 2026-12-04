
package com.bory.weaver.pojo.eb.params.table.vo;

import java.io.Serializable;

public class PageInfo
implements Serializable {
    private String pageNo;
    private String pageSize;

    public String getPageNo() {
        return this.pageNo;
    }

    public void setPageNo(String pageNo) {
        this.pageNo = pageNo;
    }

    public String getPageSize() {
        return this.pageSize;
    }

    public void setPageSize(String pageSize) {
        this.pageSize = pageSize;
    }
}

