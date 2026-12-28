
package com.bory.weaver.pojo.flow.params.vo;

import java.io.Serializable;

public class FlowReceiveOperator
implements Serializable {
    private Long id;
    private String entityType;

    public FlowReceiveOperator() {
    }

    public FlowReceiveOperator(Long id, String entityType) {
        this.id = id;
        this.entityType = entityType;
    }

    public Long getId() {
        return this.id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getEntityType() {
        return this.entityType;
    }

    public void setEntityType(String entityType) {
        this.entityType = entityType;
    }
}

