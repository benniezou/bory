
package com.bory.weaver.pojo.crm.res.production.vo;

import java.io.Serializable;

public class ProductionFormData
implements Serializable {
    private String id;
    private boolean delete;
    private boolean newLayout;

    public boolean isNewLayout() {
        return this.newLayout;
    }

    public void setNewLayout(boolean newLayout) {
        this.newLayout = newLayout;
    }

    public String getId() {
        return this.id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public boolean isDelete() {
        return this.delete;
    }

    public void setDelete(boolean delete) {
        this.delete = delete;
    }
}

