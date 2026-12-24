
package com.bory.weaver.pojo.task.res.vo;

import java.io.Serializable;

public class Options
implements Serializable {
    private String selectionId;
    private String order;
    private String componentKey;
    private String name;

    public String getSelectionId() {
        return this.selectionId;
    }

    public void setSelectionId(String selectionId) {
        this.selectionId = selectionId;
    }

    public String getOrder() {
        return this.order;
    }

    public void setOrder(String order) {
        this.order = order;
    }

    public String getComponentKey() {
        return this.componentKey;
    }

    public void setComponentKey(String componentKey) {
        this.componentKey = componentKey;
    }

    public String getName() {
        return this.name;
    }

    public void setName(String name) {
        this.name = name;
    }
}

