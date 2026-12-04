
package com.bory.weaver.pojo.crm.res.production;

import com.bory.weaver.pojo.crm.params.CrmCreator;
import com.bory.weaver.pojo.crm.params.production.CrmProductionEntityVo;
import com.bory.weaver.pojo.crm.res.production.vo.ProductionDataDetail;
import com.bory.weaver.pojo.crm.res.production.vo.ProductionTypeDataDetail;

import java.io.Serializable;
import java.util.List;

public class CrmProductionResultVo
extends CrmProductionEntityVo
implements Serializable {
    private String module;
    private CrmCreator creator;
    private String createTime;
    private String updateTime;
    private String deleteStatus;
    private String formDataId;
    private List<ProductionDataDetail> dataDetails;
    private List<ProductionTypeDataDetail> typeDataDetails;

    public String getFormDataId() {
        return this.formDataId;
    }

    public void setFormDataId(String formDataId) {
        this.formDataId = formDataId;
    }

    public List<ProductionDataDetail> getDataDetails() {
        return this.dataDetails;
    }

    public void setDataDetails(List<ProductionDataDetail> dataDetails) {
        this.dataDetails = dataDetails;
    }

    public List<ProductionTypeDataDetail> getTypeDataDetails() {
        return this.typeDataDetails;
    }

    public void setTypeDataDetails(List<ProductionTypeDataDetail> typeDataDetails) {
        this.typeDataDetails = typeDataDetails;
    }

    public String getModule() {
        return this.module;
    }

    public void setModule(String module) {
        this.module = module;
    }

    public CrmCreator getCreator() {
        return this.creator;
    }

    public void setCreator(CrmCreator creator) {
        this.creator = creator;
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

    public String getDeleteStatus() {
        return this.deleteStatus;
    }

    public void setDeleteStatus(String deleteStatus) {
        this.deleteStatus = deleteStatus;
    }
}

