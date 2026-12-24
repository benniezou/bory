
package com.bory.weaver.pojo.crm.res.order;

import com.bory.weaver.pojo.MessageResult;
import com.bory.weaver.pojo.crm.res.order.vo.OrderCustomForm;

import java.util.List;

public class CrmOrderFormResultVo
extends MessageResult {
    private List<OrderCustomForm> data;

    public List<OrderCustomForm> getData() {
        return this.data;
    }

    public void setData(List<OrderCustomForm> data) {
        this.data = data;
    }
}

