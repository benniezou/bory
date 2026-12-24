
package com.bory.weaver.pojo.crm.params.production.vo;

import java.io.Serializable;

public class ProductionStatus
implements Serializable {
    private String name;
    private String id;

    public ProductionStatus(String name) {
        this.name = name;
    }

    public ProductionStatus() {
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

