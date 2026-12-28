
package com.bory.weaver.pojo.crm.res.clue;

import java.io.Serializable;
import java.util.List;

public class CrmClueSearchResultVo
implements Serializable {
    private Double totalCount;
    private List<CrmClueResultVo> data;

    public Double getTotalCount() {
        return this.totalCount;
    }

    public void setTotalCount(Double totalCount) {
        this.totalCount = totalCount;
    }

    public List<CrmClueResultVo> getData() {
        return this.data;
    }

    public void setData(List<CrmClueResultVo> data) {
        this.data = data;
    }
}

