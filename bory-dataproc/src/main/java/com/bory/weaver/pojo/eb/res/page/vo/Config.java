
package com.bory.weaver.pojo.eb.res.page.vo;

import java.io.Serializable;

public class Config
implements Serializable {
    private String name;
    private String type;

    public String getName() {
        return this.name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getType() {
        return this.type;
    }

    public void setType(String type) {
        this.type = type;
    }
}

