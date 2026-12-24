
package com.bory.weaver.pojo.user.res.vo;

import java.io.Serializable;
import java.util.List;

public class UserFormData
implements Serializable {
    private String createTime;
    private String module;
    private Form form;
    private String client;
    private Integer spentTime;
    private Operator operator;
    private String ip;
    private List<DataDetails> dataDetails;
    private Long id;
    private String name;
    private boolean delete;
    private String dataStatus;
    private String tenantKey;
    private List<String> maxSubFormIndexs;
    private FormLayout formLayout;

    public String getCreateTime() {
        return this.createTime;
    }

    public void setCreateTime(String createTime) {
        this.createTime = createTime;
    }

    public String getModule() {
        return this.module;
    }

    public void setModule(String module) {
        this.module = module;
    }

    public Form getForm() {
        return this.form;
    }

    public void setForm(Form form) {
        this.form = form;
    }

    public String getClient() {
        return this.client;
    }

    public void setClient(String client) {
        this.client = client;
    }

    public Integer getSpentTime() {
        return this.spentTime;
    }

    public void setSpentTime(Integer spentTime) {
        this.spentTime = spentTime;
    }

    public Operator getOperator() {
        return this.operator;
    }

    public void setOperator(Operator operator) {
        this.operator = operator;
    }

    public String getIp() {
        return this.ip;
    }

    public void setIp(String ip) {
        this.ip = ip;
    }

    public List<DataDetails> getDataDetails() {
        return this.dataDetails;
    }

    public void setDataDetails(List<DataDetails> dataDetails) {
        this.dataDetails = dataDetails;
    }

    public Long getId() {
        return this.id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getName() {
        return this.name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public boolean isDelete() {
        return this.delete;
    }

    public void setDelete(boolean delete) {
        this.delete = delete;
    }

    public String getDataStatus() {
        return this.dataStatus;
    }

    public void setDataStatus(String dataStatus) {
        this.dataStatus = dataStatus;
    }

    public String getTenantKey() {
        return this.tenantKey;
    }

    public void setTenantKey(String tenantKey) {
        this.tenantKey = tenantKey;
    }

    public List<String> getMaxSubFormIndexs() {
        return this.maxSubFormIndexs;
    }

    public void setMaxSubFormIndexs(List<String> maxSubFormIndexs) {
        this.maxSubFormIndexs = maxSubFormIndexs;
    }

    public FormLayout getFormLayout() {
        return this.formLayout;
    }

    public void setFormLayout(FormLayout formLayout) {
        this.formLayout = formLayout;
    }
}

