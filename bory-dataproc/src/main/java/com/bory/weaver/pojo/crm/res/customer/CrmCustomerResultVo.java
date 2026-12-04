
package com.bory.weaver.pojo.crm.res.customer;

import com.bory.weaver.pojo.crm.params.CrmCreator;
import com.bory.weaver.pojo.crm.params.customer.CrmCustomerEntityVo;

import java.io.Serializable;

public class CrmCustomerResultVo
extends CrmCustomerEntityVo
implements Serializable {
    private String module;
    private CrmCreator creator;
    private String createTime;
    private String updateTime;
    private String deleteStatus;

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

