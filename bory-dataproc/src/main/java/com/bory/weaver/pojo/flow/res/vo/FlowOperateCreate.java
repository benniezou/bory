
package com.bory.weaver.pojo.flow.res.vo;

import java.io.Serializable;
import java.util.List;

public class FlowOperateCreate
implements Serializable {
    private String id;
    private String name;
    private List<String> formIds;
    private String status;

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

    public List<String> getFormIds() {
        return this.formIds;
    }

    public void setFormIds(List<String> formIds) {
        this.formIds = formIds;
    }

    public String getStatus() {
        return this.status;
    }

    public void setStatus(String status) {
        this.status = status;
    }
}

