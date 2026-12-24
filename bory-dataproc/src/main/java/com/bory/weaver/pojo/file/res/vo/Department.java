
package com.bory.weaver.pojo.file.res.vo;

import java.io.Serializable;

public class Department
implements Serializable {
    private String id;
    private String name;
    private Integer datarank;
    private Integer rank;
    private boolean hasSubs;
    private boolean invisible;
    private boolean status;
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

    public Integer getDatarank() {
        return this.datarank;
    }

    public void setDatarank(Integer datarank) {
        this.datarank = datarank;
    }

    public Integer getRank() {
        return this.rank;
    }

    public void setRank(Integer rank) {
        this.rank = rank;
    }

    public boolean isHasSubs() {
        return this.hasSubs;
    }

    public void setHasSubs(boolean hasSubs) {
        this.hasSubs = hasSubs;
    }

    public boolean isInvisible() {
        return this.invisible;
    }

    public void setInvisible(boolean invisible) {
        this.invisible = invisible;
    }

    public boolean isStatus() {
        return this.status;
    }

    public void setStatus(boolean status) {
        this.status = status;
    }

    public boolean isDelete() {
        return this.delete;
    }

    public void setDelete(boolean delete) {
        this.delete = delete;
    }
}

