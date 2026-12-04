
package com.bory.weaver.pojo.crm.res.order;

import java.io.Serializable;
import java.util.List;

public class CrmOrderSearchResultVo
implements Serializable {
    private Double totalCount;
    private List<CrmOrderResultVo> data;

    public Double getTotalCount() {
        return this.totalCount;
    }

    public void setTotalCount(Double totalCount) {
        this.totalCount = totalCount;
    }

    public List<CrmOrderResultVo> getData() {
        return this.data;
    }

    public void setData(List<CrmOrderResultVo> data) {
        this.data = data;
    }
}

