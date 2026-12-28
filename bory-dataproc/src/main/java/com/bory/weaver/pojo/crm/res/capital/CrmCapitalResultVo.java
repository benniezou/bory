
package com.bory.weaver.pojo.crm.res.capital;

import com.bory.weaver.pojo.crm.params.CrmCreator;
import com.bory.weaver.pojo.crm.params.capital.CapitalAccount;
import com.bory.weaver.pojo.crm.params.capital.CrmCapitalEntityVo;

import java.io.Serializable;
import java.util.List;

public class CrmCapitalResultVo
extends CrmCapitalEntityVo
implements Serializable {
    private String module;
    private CrmCreator creator;
    private String createTime;
    private String updateTime;
    private String deleteStatus;
    private List<CapitalAccount> capitalAccounts;

    public List<CapitalAccount> getCapitalAccounts() {
        return this.capitalAccounts;
    }

    public void setCapitalAccounts(List<CapitalAccount> capitalAccounts) {
        this.capitalAccounts = capitalAccounts;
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

