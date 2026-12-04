
package com.bory.weaver.pojo.crm.params.capital;

import java.io.Serializable;

public class CapitalCustomer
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

    public CapitalCustomer() {
    }

    public CapitalCustomer(String name) {
        this.name = name;
    }

    public CapitalCustomer(Long id, String name) {
        this.id = id;
        this.name = name;
    }
}

