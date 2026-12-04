
package com.bory.weaver.pojo.flow.res.vo;

import java.io.Serializable;

public class FormLayout
implements Serializable {
    private String id;
    private boolean virtualLayout;

    public String getId() {
        return this.id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public boolean isVirtualLayout() {
        return this.virtualLayout;
    }

    public void setVirtualLayout(boolean virtualLayout) {
        this.virtualLayout = virtualLayout;
    }
}

