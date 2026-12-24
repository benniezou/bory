
package com.bory.weaver.pojo.flow.params.vo;

import java.io.Serializable;

public class FlowParam
implements Serializable {
    private String dimension;
    private String tabid;
    private Integer countKey;
    private Long userId;

    public FlowParam() {
    }

    public FlowParam(String dimension, String tabid, Integer countKey, Long userId) {
        this.dimension = dimension;
        this.tabid = tabid;
        this.countKey = countKey;
        this.userId = userId;
    }

    public Long getUserId() {
        return this.userId;
    }

    public void setUserId(Long userId) {
        this.userId = userId;
    }

    public String getDimension() {
        return this.dimension;
    }

    public void setDimension(String dimension) {
        this.dimension = dimension;
    }

    public String getTabid() {
        return this.tabid;
    }

    public void setTabid(String tabid) {
        this.tabid = tabid;
    }

    public Integer getCountKey() {
        return this.countKey;
    }

    public void setCountKey(Integer countKey) {
        this.countKey = countKey;
    }
}

