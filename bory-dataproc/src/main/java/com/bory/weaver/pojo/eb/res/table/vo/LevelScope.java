
package com.bory.weaver.pojo.eb.res.table.vo;

import java.io.Serializable;

public class LevelScope
implements Serializable {
    private String minShowlevel;
    private String maxShowlevel;

    public String getMinShowlevel() {
        return this.minShowlevel;
    }

    public void setMinShowlevel(String minShowlevel) {
        this.minShowlevel = minShowlevel;
    }

    public String getMaxShowlevel() {
        return this.maxShowlevel;
    }

    public void setMaxShowlevel(String maxShowlevel) {
        this.maxShowlevel = maxShowlevel;
    }
}

