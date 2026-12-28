
package com.bory.weaver.pojo.crm.res.capital;

import java.io.Serializable;
import java.util.List;

public class CrmCapitalSearchResultVo
implements Serializable {
    private Double totalCount;
    private List<CrmCapitalResultVo> data;

    public Double getTotalCount() {
        return this.totalCount;
    }

    public void setTotalCount(Double totalCount) {
        this.totalCount = totalCount;
    }

    public List<CrmCapitalResultVo> getData() {
        return this.data;
    }

    public void setData(List<CrmCapitalResultVo> data) {
        this.data = data;
    }
}

