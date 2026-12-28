
package com.bory.weaver.pojo.crm.params.capital;

import java.io.Serializable;

public class Capital
implements Serializable {
    private String id;
    private String name;

    public Capital(String name) {
        this.name = name;
    }

    public Capital(String id, String name) {
        this.id = id;
        this.name = name;
    }

    public Capital() {
    }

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

