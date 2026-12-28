
package com.bory.weaver.pojo.crm.res.production.vo;

import java.io.Serializable;
import java.util.List;

public class ProductionDataDetail
implements Serializable {
    private String id;
    private ProductionFormData formData;
    private ProductionFormField formField;
    private String createTime;
    private List<ProductionDataOption> dataOptions;
    private String tenantKey;

    public String getTenantKey() {
        return this.tenantKey;
    }

    public void setTenantKey(String tenantKey) {
        this.tenantKey = tenantKey;
    }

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

