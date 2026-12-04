
package com.bory.weaver.pojo.crm.params.order.vo;

import java.io.Serializable;

public class InvoiceType
implements Serializable {
    private String name;

    public InvoiceType() {
    }

    public InvoiceType(String name) {
        this.name = name;
    }

    public String getName() {
        return this.name;
    }

    public void setName(String name) {
        this.name = name;
    }
}

