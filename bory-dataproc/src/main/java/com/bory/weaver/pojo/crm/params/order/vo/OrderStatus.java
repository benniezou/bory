
package com.bory.weaver.pojo.crm.params.order.vo;

import java.io.Serializable;

public class OrderStatus
implements Serializable {
    private Long id;
    private String name;

    public Long getId() {
        return this.id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getName() {
        return this.name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public OrderStatus() {
    }

    public OrderStatus(String name) {
        this.name = name;
    }

    public OrderStatus(Long id, String name) {
        this.id = id;
        this.name = name;
    }
}

