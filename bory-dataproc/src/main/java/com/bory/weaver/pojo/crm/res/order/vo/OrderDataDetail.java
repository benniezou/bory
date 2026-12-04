
package com.bory.weaver.pojo.crm.res.order.vo;

import java.io.Serializable;
import java.util.List;

public class OrderDataDetail
implements Serializable {
    private String id;
    private OrderFormData formData;
    private OrderFormField formField;
    private String createTime;
    private List<OrderDataOption> dataOptions;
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

    public OrderFormData getFormData() {
        return this.formData;
    }

    public void setFormData(OrderFormData formData) {
        this.formData = formData;
    }

    public OrderFormField getFormField() {
        return this.formField;
    }

    public void setFormField(OrderFormField formField) {
        this.formField = formField;
    }

    public String getCreateTime() {
        return this.createTime;
    }

    public void setCreateTime(String createTime) {
        this.createTime = createTime;
    }

    public List<OrderDataOption> getDataOptions() {
        return this.dataOptions;
    }

    public void setDataOptions(List<OrderDataOption> dataOptions) {
        this.dataOptions = dataOptions;
    }
}

