
package com.bory.weaver.pojo.crm.res.order;

import com.bory.weaver.pojo.MessageResult;
import com.bory.weaver.pojo.crm.res.order.vo.PaymentInfo;

public class CrmOrderPaymentResultVo
extends MessageResult {
    private PaymentInfo data;

    public PaymentInfo getData() {
        return this.data;
    }

    public void setData(PaymentInfo data) {
        this.data = data;
    }
}

