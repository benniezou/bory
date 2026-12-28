
package com.bory.weaver.pojo.crm.res.customer;

import java.io.Serializable;
import java.util.List;

public class CrmCustomerSearchResultVo
implements Serializable {
    private Double totalCount;
    private List<CrmCustomerResultVo> data;

    public Double getTotalCount() {
        return this.totalCount;
    }

    public void setTotalCount(Double totalCount) {
        this.totalCount = totalCount;
    }

    public List<CrmCustomerResultVo> getData() {
        return this.data;
    }

    public void setData(List<CrmCustomerResultVo> data) {
        this.data = data;
    }
}

