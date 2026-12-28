
package com.bory.weaver.pojo.attend.res.vo;

import java.io.Serializable;

public class VacationBalance
implements Serializable {
    private String key;
    private String name;
    private String value;

    public String getKey() {
        return this.key;
    }

    public void setKey(String key) {
        this.key = key;
    }

    public String getName() {
        return this.name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getValue() {
        return this.value;
    }

    public void setValue(String value) {
        this.value = value;
    }
}

