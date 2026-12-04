
package com.bory.weaver.pojo.eb.res.form.vo;

import java.io.Serializable;
import java.util.List;

public class DetailField
implements Serializable {
    private String name;
    private String id;
    private List<Field> fields;

    public String getName() {
        return this.name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getId() {
        return this.id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public List<Field> getFields() {
        return this.fields;
    }

    public void setFields(List<Field> fields) {
        this.fields = fields;
    }
}

