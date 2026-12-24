
package com.bory.weaver.pojo.task.res.vo;

import java.io.Serializable;
import java.util.List;

public class FormInfo
implements Serializable {
    private Form form;
    private List<Fields> fields;

    public Form getForm() {
        return this.form;
    }

    public void setForm(Form form) {
        this.form = form;
    }

    public List<Fields> getFields() {
        return this.fields;
    }

    public void setFields(List<Fields> fields) {
        this.fields = fields;
    }
}

