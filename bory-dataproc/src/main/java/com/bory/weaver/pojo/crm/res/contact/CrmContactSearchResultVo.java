
package com.bory.weaver.pojo.crm.res.contact;

import java.io.Serializable;
import java.util.List;

public class CrmContactSearchResultVo
implements Serializable {
    private Double totalCount;
    private List<CrmContactResultVo> data;

    public Double getTotalCount() {
        return this.totalCount;
    }

    public void setTotalCount(Double totalCount) {
        this.totalCount = totalCount;
    }

    public List<CrmContactResultVo> getData() {
        return this.data;
    }

    public void setData(List<CrmContactResultVo> data) {
        this.data = data;
    }
}

