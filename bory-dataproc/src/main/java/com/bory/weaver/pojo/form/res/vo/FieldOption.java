
package com.bory.weaver.pojo.form.res.vo;

import java.io.Serializable;
import java.util.List;

public class FieldOption
implements Serializable {
    private String id;
    private String name;
    private int order;
    private List<FieldChildren> children;
    private boolean delete;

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

    public int getOrder() {
        return this.order;
    }

    public void setOrder(int order) {
        this.order = order;
    }

    public List<FieldChildren> getChildren() {
        return this.children;
    }

    public void setChildren(List<FieldChildren> children) {
        this.children = children;
    }

    public boolean isDelete() {
        return this.delete;
    }

    public void setDelete(boolean delete) {
        this.delete = delete;
    }
}

