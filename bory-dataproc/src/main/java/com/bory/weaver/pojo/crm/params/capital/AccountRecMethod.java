
package com.bory.weaver.pojo.crm.params.capital;

import java.io.Serializable;

public class AccountRecMethod
implements Serializable {
    private String name;

    public AccountRecMethod() {
    }

    public AccountRecMethod(String name) {
        this.name = name;
    }

    public String getName() {
        return this.name;
    }

    public void setName(String name) {
        this.name = name;
    }
}

