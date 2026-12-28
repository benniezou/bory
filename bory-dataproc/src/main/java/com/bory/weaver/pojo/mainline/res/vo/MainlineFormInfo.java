
package com.bory.weaver.pojo.mainline.res.vo;

import java.io.Serializable;
import java.util.List;

public class MainlineFormInfo
implements Serializable {
    private MainlineForm form;
    private List<FormField> fields;

    public MainlineForm getForm() {
        return this.form;
    }

    public void setForm(MainlineForm form) {
        this.form = form;
    }

    public List<FormField> getFields() {
        return this.fields;
    }

    public void setFields(List<FormField> fields) {
        this.fields = fields;
    }
}

