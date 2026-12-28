
package com.bory.weaver.pojo.crm.res.production.vo;

import java.io.Serializable;
import java.util.List;

public class ProductionTypeDataDetail
implements Serializable {
    private String id;
    private ProductionFormData formData;
    private ProductionFormField formField;
    private String content;
    private String createTime;
    private List<ProductionDataOption> dataOptions;

    public String getId() {
        return this.id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public ProductionFormData getFormData() {
        return this.formData;
    }

    public void setFormData(ProductionFormData formData) {
        this.formData = formData;
    }

    public ProductionFormField getFormField() {
        return this.formField;
    }

    public void setFormField(ProductionFormField formField) {
        this.formField = formField;
    }

    public String getContent() {
        return this.content;
    }

    public void setContent(String content) {
        this.content = content;
    }

    public String getCreateTime() {
        return this.createTime;
    }

    public void setCreateTime(String createTime) {
        this.createTime = createTime;
    }

    public List<ProductionDataOption> getDataOptions() {
        return this.dataOptions;
    }

    public void setDataOptions(List<ProductionDataOption> dataOptions) {
        this.dataOptions = dataOptions;
    }
}

