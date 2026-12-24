
package com.bory.weaver.pojo.crm.params.production.vo;

import java.io.Serializable;

public class ProductionType
implements Serializable {
    private String name;
    private String id;

    public ProductionType(String name) {
        this.name = name;
    }

    public ProductionType() {
    }

    public String getName() {
        return this.name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getId() {
        return this.id;
    }

    public void setId(String id) {
        this.id = id;
    }
}

