package com.bory.gad.canteen.base.dto;

import java.math.BigDecimal;

/** 菜品档案新增/修改请求。 */
public class CanteenDishUpsertRequest {

    private Long id;

    private Long companyId;

    private String dishCode;

    private String dishName;

    private Long categoryId;

    private String dishType;

    private String specification;

    private String unitCode;

    private BigDecimal standardPrice;

    private BigDecimal costReference;

    private String currencyCode;

    private String allergenInfo;

    private String nutritionInfo;

    private Long imageFileRelationId;

    private String status;

    private String remark;

    private String changeReason;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public String getDishCode() { return dishCode; }
    public void setDishCode(String dishCode) { this.dishCode = dishCode; }
    public String getDishName() { return dishName; }
    public void setDishName(String dishName) { this.dishName = dishName; }
    public Long getCategoryId() { return categoryId; }
    public void setCategoryId(Long categoryId) { this.categoryId = categoryId; }
    public String getDishType() { return dishType; }
    public void setDishType(String dishType) { this.dishType = dishType; }
    public String getSpecification() { return specification; }
    public void setSpecification(String specification) { this.specification = specification; }
    public String getUnitCode() { return unitCode; }
    public void setUnitCode(String unitCode) { this.unitCode = unitCode; }
    public BigDecimal getStandardPrice() { return standardPrice; }
    public void setStandardPrice(BigDecimal standardPrice) { this.standardPrice = standardPrice; }
    public BigDecimal getCostReference() { return costReference; }
    public void setCostReference(BigDecimal costReference) { this.costReference = costReference; }
    public String getCurrencyCode() { return currencyCode; }
    public void setCurrencyCode(String currencyCode) { this.currencyCode = currencyCode; }
    public String getAllergenInfo() { return allergenInfo; }
    public void setAllergenInfo(String allergenInfo) { this.allergenInfo = allergenInfo; }
    public String getNutritionInfo() { return nutritionInfo; }
    public void setNutritionInfo(String nutritionInfo) { this.nutritionInfo = nutritionInfo; }
    public Long getImageFileRelationId() { return imageFileRelationId; }
    public void setImageFileRelationId(Long imageFileRelationId) { this.imageFileRelationId = imageFileRelationId; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    public String getChangeReason() { return changeReason; }
    public void setChangeReason(String changeReason) { this.changeReason = changeReason; }
}
