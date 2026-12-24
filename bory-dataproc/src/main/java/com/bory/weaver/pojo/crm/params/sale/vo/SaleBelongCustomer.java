
package com.bory.weaver.pojo.crm.params.sale.vo;

import java.io.Serializable;

public class SaleBelongCustomer
implements Serializable {
    private String name;
    private String id;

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

