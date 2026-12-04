
package com.bory.weaver.pojo.eb.res.form.vo;

import java.io.Serializable;
import java.util.List;

public class FormFieldsResultVo
implements Serializable {
    private List<MainField> mainFields;
    private List<DetailField> detailFields;

    public List<MainField> getMainFields() {
        return this.mainFields;
    }

    public void setMainFields(List<MainField> mainFields) {
        this.mainFields = mainFields;
    }

    public List<DetailField> getDetailFields() {
        return this.detailFields;
    }

    public void setDetailFields(List<DetailField> detailFields) {
        this.detailFields = detailFields;
    }
}

