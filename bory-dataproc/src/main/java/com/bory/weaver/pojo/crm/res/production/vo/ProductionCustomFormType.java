
package com.bory.weaver.pojo.crm.res.production.vo;

import java.io.Serializable;

public class ProductionCustomFormType
implements Serializable {
    private String id;
    private String name;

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

