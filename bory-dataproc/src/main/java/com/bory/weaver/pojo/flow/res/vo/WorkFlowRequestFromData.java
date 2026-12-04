
package com.bory.weaver.pojo.flow.res.vo;

import java.io.Serializable;
import java.util.List;

public class WorkFlowRequestFromData
implements Serializable {
    private String id;
    private Form form;
    private FormLayout formLayout;
    private String dataStatus;
    private WorkFlowRequestOperator operator;
    private String createTime;
    private String updateTime;
    private String module;
    private String client;
    private List<WorkFlowRequestDataDetail> dataDetails;
    private List<String> maxSubFormIndexs;
    private String type;
    private boolean newLayout;
    private boolean delete;

    public String getId() {
        return this.id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public Form getForm() {
        return this.form;
    }

    public void setForm(Form form) {
        this.form = form;
    }

    public FormLayout getFormLayout() {
        return this.formLayout;
    }

    public void setFormLayout(FormLayout formLayout) {
        this.formLayout = formLayout;
    }

    public String getDataStatus() {
        return this.dataStatus;
    }

    public void setDataStatus(String dataStatus) {
        this.dataStatus = dataStatus;
    }

    public WorkFlowRequestOperator getOperator() {
        return this.operator;
    }

    public void setOperator(WorkFlowRequestOperator operator) {
        this.operator = operator;
    }

    public String getCreateTime() {
        return this.createTime;
    }

    public void setCreateTime(String createTime) {
        this.createTime = createTime;
    }

    public String getUpdateTime() {
        return this.updateTime;
    }

    public void setUpdateTime(String updateTime) {
        this.updateTime = updateTime;
    }

    public String getModule() {
        return this.module;
    }

    public void setModule(String module) {
        this.module = module;
    }

    public String getClient() {
        return this.client;
    }

    public void setClient(String client) {
        this.client = client;
    }

    public List<WorkFlowRequestDataDetail> getDataDetails() {
        return this.dataDetails;
    }

    public void setDataDetails(List<WorkFlowRequestDataDetail> dataDetails) {
        this.dataDetails = dataDetails;
    }

    public List<String> getMaxSubFormIndexs() {
        return this.maxSubFormIndexs;
    }

    public void setMaxSubFormIndexs(List<String> maxSubFormIndexs) {
        this.maxSubFormIndexs = maxSubFormIndexs;
    }

    public String getType() {
        return this.type;
    }

    public void setType(String type) {
        this.type = type;
    }

    public boolean isNewLayout() {
        return this.newLayout;
    }

    public void setNewLayout(boolean newLayout) {
        this.newLayout = newLayout;
    }

    public boolean isDelete() {
        return this.delete;
    }

    public void setDelete(boolean delete) {
        this.delete = delete;
    }
}

