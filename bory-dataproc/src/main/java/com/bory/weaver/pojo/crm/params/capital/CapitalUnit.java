
package com.bory.weaver.pojo.crm.params.capital;

import java.io.Serializable;

public class CapitalUnit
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

    public CapitalUnit() {
    }

    public CapitalUnit(String name) {
        this.name = name;
    }

    public CapitalUnit(Long id, String name) {
        this.id = id;
        this.name = name;
    }
}

