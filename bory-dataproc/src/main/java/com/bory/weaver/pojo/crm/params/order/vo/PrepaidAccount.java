
package com.bory.weaver.pojo.crm.params.order.vo;

import java.io.Serializable;

public class PrepaidAccount
implements Serializable {
    private String name;

    public PrepaidAccount() {
    }

    public PrepaidAccount(String name) {
        this.name = name;
    }

    public String getName() {
        return this.name;
    }

    public void setName(String name) {
        this.name = name;
    }
}

