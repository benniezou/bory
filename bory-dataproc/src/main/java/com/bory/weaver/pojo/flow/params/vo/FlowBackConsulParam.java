
package com.bory.weaver.pojo.flow.params.vo;

import java.io.Serializable;
import java.util.List;

public class FlowBackConsulParam
implements Serializable {
    private Long batchId;
    private Long userId;
    private List<String> targetUserIds;

    public Long getBatchId() {
        return this.batchId;
    }

    public void setBatchId(Long batchId) {
        this.batchId = batchId;
    }

    public Long getUserId() {
        return this.userId;
    }

    public void setUserId(Long userId) {
        this.userId = userId;
    }

    public List<String> getTargetUserIds() {
        return this.targetUserIds;
    }

    public void setTargetUserIds(List<String> targetUserIds) {
        this.targetUserIds = targetUserIds;
    }
}

