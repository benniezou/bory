
package com.bory.weaver.pojo.user.res.vo;

import java.io.Serializable;
import java.util.List;

public class UserField
implements Serializable {
    private List<FormField> fields;

    public List<FormField> getFields() {
        return this.fields;
    }

    public void setFields(List<FormField> fields) {
        this.fields = fields;
    }
}

