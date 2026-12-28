
package com.bory.weaver.pojo.crm.res.order.vo;

import java.io.Serializable;

public class OrderCustomFormType
implements Serializable {
    private String id;
    private String name;

    public String getId() {
        return this.id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getName() {
        return this.name;
    }

    public void setName(String name) {
        this.name = name;
    }
}

