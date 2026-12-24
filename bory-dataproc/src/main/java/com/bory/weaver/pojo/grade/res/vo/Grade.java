
package com.bory.weaver.pojo.grade.res.vo;

import java.io.Serializable;

public class Grade
implements Serializable {
    private String id;
    private String name;
    private Integer disporder;
    private String code;
    private String createTime;
    private String ts;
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

    public Integer getDisporder() {
        return this.disporder;
    }

    public void setDisporder(Integer disporder) {
        this.disporder = disporder;
    }

    public String getCode() {
        return this.code;
    }

    public void setCode(String code) {
        this.code = code;
    }

    public String getCreateTime() {
        return this.createTime;
    }

    public void setCreateTime(String createTime) {
        this.createTime = createTime;
    }

    public String getTs() {
        return this.ts;
    }

    public void setTs(String ts) {
        this.ts = ts;
    }

    public boolean isDelete() {
        return this.delete;
    }

    public void setDelete(boolean delete) {
        this.delete = delete;
    }
}

