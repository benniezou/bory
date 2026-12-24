
package com.bory.weaver.pojo.crm.res.production.vo;

import java.io.Serializable;

public class ProductionCustomForm
implements Serializable {
    private String name;
    private String id;
    private ProductionCustomFormType type;

    public ProductionCustomFormType getType() {
        return this.type;
    }

    public void setType(ProductionCustomFormType type) {
        this.type = type;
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

