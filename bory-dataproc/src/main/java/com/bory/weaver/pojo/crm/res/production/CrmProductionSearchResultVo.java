
package com.bory.weaver.pojo.crm.res.production;

import java.io.Serializable;
import java.util.List;

public class CrmProductionSearchResultVo
implements Serializable {
    private Double totalCount;
    private List<CrmProductionResultVo> data;

    public Double getTotalCount() {
        return this.totalCount;
    }

    public void setTotalCount(Double totalCount) {
        this.totalCount = totalCount;
    }

    public List<CrmProductionResultVo> getData() {
        return this.data;
    }

    public void setData(List<CrmProductionResultVo> data) {
        this.data = data;
    }
}

