
package com.bory.weaver.pojo.dept.res;

import java.io.Serializable;

public class DeptInfo
implements Serializable {
    private String id;
    private String name;
    private int rank;
    private String description;
    private int disporder;
    private String code;
    private DeptInfo parent;
    private boolean status;
    private boolean delete;

    public void setId(String id) {
        this.id = id;
    }

    public String getId() {
        return this.id;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getName() {
        return this.name;
    }

    public void setRank(int rank) {
        this.rank = rank;
    }

    public int getRank() {
        return this.rank;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getDescription() {
        return this.description;
    }

    public void setDisporder(int disporder) {
        this.disporder = disporder;
    }

    public int getDisporder() {
        return this.disporder;
    }

    public void setStatus(boolean status) {
        this.status = status;
    }

    public boolean getStatus() {
        return this.status;
    }

    public DeptInfo getParent() {
        return this.parent;
    }

    public void setParent(DeptInfo parent) {
        this.parent = parent;
    }

    public String getCode() {
        return this.code;
    }

    public void setCode(String code) {
        this.code = code;
    }
}

