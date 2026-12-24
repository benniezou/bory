
package com.bory.weaver.pojo.crm.res.order.vo;

import java.io.Serializable;
import java.util.List;

public class OrderTypeDataDetail
implements Serializable {
    private String id;
    private OrderFormData formData;
    private OrderFormField formField;
    private String content;
    private String createTime;
    private List<OrderDataOption> dataOptions;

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

    public List<OrderDataOption> getDataOptions() {
        return this.dataOptions;
    }

    public void setDataOptions(List<OrderDataOption> dataOptions) {
        this.dataOptions = dataOptions;
    }
}

