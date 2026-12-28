
package com.bory.weaver.pojo.crm.params.sale;

import com.bory.weaver.pojo.crm.params.CrmManager;
import com.bory.weaver.pojo.crm.params.sale.vo.*;

import java.io.Serializable;
import java.util.Map;

public class CrmSaleEntityVo
implements Serializable {
    private String id;
    private String name;
    private CrmManager manager;
    private SaleBelongCustomer saleBelongCustomer;
    private SaleStage saleStage;
    private SaleProcess saleProcess;
    private String saleMoney;
    private String saleWinRate;
    private SaleSource saleSource;
    private SaleType saleType;
    private String saleOrderDate;
    private String saleDescription;
    private Map<String, String> dataMap;

    public String getId() {
        return this.id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getName() {
        return this.name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public CrmManager getManager() {
        return this.manager;
    }

    public void setManager(CrmManager manager) {
        this.manager = manager;
    }

    public SaleBelongCustomer getSaleBelongCustomer() {
        return this.saleBelongCustomer;
    }

    public void setSaleBelongCustomer(SaleBelongCustomer saleBelongCustomer) {
        this.saleBelongCustomer = saleBelongCustomer;
    }

    public SaleStage getSaleStage() {
        return this.saleStage;
    }

    public void setSaleStage(SaleStage saleStage) {
        this.saleStage = saleStage;
    }

    public SaleProcess getSaleProcess() {
        return this.saleProcess;
    }

    public void setSaleProcess(SaleProcess saleProcess) {
        this.saleProcess = saleProcess;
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

    public SaleSource getSaleSource() {
        return this.saleSource;
    }

    public void setSaleSource(SaleSource saleSource) {
        this.saleSource = saleSource;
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

    public String getSaleDescription() {
        return this.saleDescription;
    }

    public void setSaleDescription(String saleDescription) {
        this.saleDescription = saleDescription;
    }

    public Map<String, String> getDataMap() {
        return this.dataMap;
    }

    public void setDataMap(Map<String, String> dataMap) {
        this.dataMap = dataMap;
    }
}

