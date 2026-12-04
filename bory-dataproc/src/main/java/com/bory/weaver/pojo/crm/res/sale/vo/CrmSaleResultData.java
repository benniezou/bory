
package com.bory.weaver.pojo.crm.res.sale.vo;

import com.bory.weaver.pojo.crm.params.CrmCreator;
import com.bory.weaver.pojo.crm.params.CrmManager;
import com.bory.weaver.pojo.crm.params.sale.vo.SaleBelongCustomer;
import com.bory.weaver.pojo.crm.params.sale.vo.SaleStage;
import com.bory.weaver.pojo.crm.params.sale.vo.SaleType;

import java.io.Serializable;

public class CrmSaleResultData
implements Serializable {
    private String module;
    private String id;
    private CrmCreator creator;
    private CrmManager manager;
    private String createTime;
    private String updateTime;
    private Integer deleteStatus;
    private String name;
    private SaleStage saleStage;
    private String saleMoney;
    private String saleWinRate;
    private SaleType saleType;
    private String saleOrderDate;
    private SaleBelongCustomer saleBelongCustomer;
    private String saleDescription;
    private String saleStageTime;

    public String getModule() {
        return this.module;
    }

    public void setModule(String module) {
        this.module = module;
    }

    public String getId() {
        return this.id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public CrmCreator getCreator() {
        return this.creator;
    }

    public void setCreator(CrmCreator creator) {
        this.creator = creator;
    }

    public CrmManager getManager() {
        return this.manager;
    }

    public void setManager(CrmManager manager) {
        this.manager = manager;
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

    public Integer getDeleteStatus() {
        return this.deleteStatus;
    }

    public void setDeleteStatus(Integer deleteStatus) {
        this.deleteStatus = deleteStatus;
    }

    public String getName() {
        return this.name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public SaleStage getSaleStage() {
        return this.saleStage;
    }

    public void setSaleStage(SaleStage saleStage) {
        this.saleStage = saleStage;
    }

    public String getSaleMoney() {
        return this.saleMoney;
    }

    public void setSaleMoney(String saleMoney) {
        this.saleMoney = saleMoney;
    }

    public String getSaleWinRate() {
        return this.saleWinRate;
    }

    public void setSaleWinRate(String saleWinRate) {
        this.saleWinRate = saleWinRate;
    }

    public SaleType getSaleType() {
        return this.saleType;
    }

    public void setSaleType(SaleType saleType) {
        this.saleType = saleType;
    }

    public String getSaleOrderDate() {
        return this.saleOrderDate;
    }

    public void setSaleOrderDate(String saleOrderDate) {
        this.saleOrderDate = saleOrderDate;
    }

    public SaleBelongCustomer getSaleBelongCustomer() {
        return this.saleBelongCustomer;
    }

    public void setSaleBelongCustomer(SaleBelongCustomer saleBelongCustomer) {
        this.saleBelongCustomer = saleBelongCustomer;
    }

    public String getSaleDescription() {
        return this.saleDescription;
    }

    public void setSaleDescription(String saleDescription) {
        this.saleDescription = saleDescription;
    }

    public String getSaleStageTime() {
        return this.saleStageTime;
    }

    public void setSaleStageTime(String saleStageTime) {
        this.saleStageTime = saleStageTime;
    }
}

