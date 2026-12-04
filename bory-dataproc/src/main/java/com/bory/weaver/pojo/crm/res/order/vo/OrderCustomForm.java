
package com.bory.weaver.pojo.crm.res.order.vo;

import java.io.Serializable;

public class OrderCustomForm
implements Serializable {
    private String name;
    private String id;
    private OrderCustomFormType type;

    public OrderCustomFormType getType() {
        return this.type;
    }

    public void setType(OrderCustomFormType type) {
        this.type = type;
    }

    public String getName() {
        return this.name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getId() {
        return this.id;
    }

    public void setId(String id) {
        this.id = id;
    }
}

