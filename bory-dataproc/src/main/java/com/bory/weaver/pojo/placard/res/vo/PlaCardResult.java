
package com.bory.weaver.pojo.placard.res.vo;

import java.io.Serializable;
import java.util.List;

public class PlaCardResult
implements Serializable {
    private List<PlaCard> placards;
    private Integer pageNo;
    private Integer pageSize;
    private Integer totalCount;

    public List<PlaCard> getPlacards() {
        return this.placards;
    }

    public void setPlacards(List<PlaCard> placards) {
        this.placards = placards;
    }

    public Integer getPageNo() {
        return this.pageNo;
    }

    public void setPageNo(Integer pageNo) {
        this.pageNo = pageNo;
    }

    public Integer getPageSize() {
        return this.pageSize;
    }

    public void setPageSize(Integer pageSize) {
        this.pageSize = pageSize;
    }

    public Integer getTotalCount() {
        return this.totalCount;
    }

    public void setTotalCount(Integer totalCount) {
        this.totalCount = totalCount;
    }
}

