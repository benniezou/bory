
package com.bory.weaver.pojo.crm.res.order;

import com.bory.weaver.pojo.crm.res.order.vo.PaymentInfo;

import java.io.Serializable;
import java.util.List;

public class CrmOrderPaymentSearchResultVo
implements Serializable {
    private Double totalCount;
    private List<PaymentInfo> data;

    public Double getTotalCount() {
        return this.totalCount;
    }

    public void setTotalCount(Double totalCount) {
        this.totalCount = totalCount;
    }

    public List<PaymentInfo> getData() {
        return this.data;
    }

    public void setData(List<PaymentInfo> data) {
        this.data = data;
    }
}

