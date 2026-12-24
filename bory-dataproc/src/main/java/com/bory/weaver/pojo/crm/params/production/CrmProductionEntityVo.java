
package com.bory.weaver.pojo.crm.params.production;

import com.bory.weaver.pojo.crm.params.CrmManager;
import com.bory.weaver.pojo.crm.params.production.vo.ProductionCurrency;
import com.bory.weaver.pojo.crm.params.production.vo.ProductionStatus;
import com.bory.weaver.pojo.crm.params.production.vo.ProductionType;

import java.io.Serializable;
import java.util.Map;

public class CrmProductionEntityVo
implements Serializable {
    private String id;
    private String name;
    private String formId;
    private CrmManager manager;
    private String productionPrice;
    private String productionUnit;
    private ProductionType productionType;
    private ProductionStatus productionStatus;
    private ProductionCurrency productionCurrency;
    private String productionCount;
    private String productionDescription;
    private Map<String, String> dataMap;
    private Map<String, String> typeDataMap;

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

    public String getFormId() {
        return this.formId;
    }

    public void setFormId(String formId) {
        this.formId = formId;
    }

    public CrmManager getManager() {
        return this.manager;
    }

    public void setManager(CrmManager manager) {
        this.manager = manager;
    }

    public String getProductionPrice() {
        return this.productionPrice;
    }

    public void setProductionPrice(String productionPrice) {
        this.productionPrice = productionPrice;
    }

    public String getProductionUnit() {
        return this.productionUnit;
    }

    public void setProductionUnit(String productionUnit) {
        this.productionUnit = productionUnit;
    }

    public ProductionType getProductionType() {
        return this.productionType;
    }

    public void setProductionType(ProductionType productionType) {
        this.productionType = productionType;
    }

    public ProductionStatus getProductionStatus() {
        return this.productionStatus;
    }

    public void setProductionStatus(ProductionStatus productionStatus) {
        this.productionStatus = productionStatus;
    }

    public ProductionCurrency getProductionCurrency() {
        return this.productionCurrency;
    }

    public void setProductionCurrency(ProductionCurrency productionCurrency) {
        this.productionCurrency = productionCurrency;
    }

    public String getProductionCount() {
        return this.productionCount;
    }

    public void setProductionCount(String productionCount) {
        this.productionCount = productionCount;
    }

    public String getProductionDescription() {
        return this.productionDescription;
    }

    public void setProductionDescription(String productionDescription) {
        this.productionDescription = productionDescription;
    }

    public Map<String, String> getDataMap() {
        return this.dataMap;
    }

    public void setDataMap(Map<String, String> dataMap) {
        this.dataMap = dataMap;
    }

    public Map<String, String> getTypeDataMap() {
        return this.typeDataMap;
    }

    public void setTypeDataMap(Map<String, String> typeDataMap) {
        this.typeDataMap = typeDataMap;
    }
}

