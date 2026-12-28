
package com.bory.weaver.pojo.crm.params.order.vo;

import java.io.Serializable;

public class DeductionItem
implements Serializable {
    private String name;

    public DeductionItem() {
    }

    public DeductionItem(String name) {
        this.name = name;
    }

    public String getName() {
        return this.name;
    }

    public void setName(String name) {
        this.name = name;
    }
}

