
package com.bory.weaver.pojo.crm.res.order;

import com.bory.weaver.pojo.MessageResult;
import com.bory.weaver.pojo.crm.res.order.vo.OrderFormField;

import java.util.List;

public class CrmOrderFieldResultVo
extends MessageResult {
    private List<OrderFormField> data;

    public List<OrderFormField> getData() {
        return this.data;
    }

    public void setData(List<OrderFormField> data) {
        this.data = data;
    }
}

