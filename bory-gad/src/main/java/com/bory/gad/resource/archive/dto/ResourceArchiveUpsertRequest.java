package com.bory.gad.resource.archive.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/** 办公资源档案新增/修改请求（gad_resource）。 */
public class ResourceArchiveUpsertRequest {

    private Long id;

    private Long companyId;

    private Long categoryId;

    /** 仅允许为空；资源编码在建档确认时由统一编码引擎生成 */
    private String resourceCode;

    private String resourceName;

    /** INDIVIDUAL/BATCH/SHARED */
    private String managementMode;

    private String brand;

    private String model;

    private String specification;

    private String serialNo;

    private Long assetCardId;

    private String assetCardNo;

    /** PURCHASE/IMPORT/TRANSFER/OTHER */
    private String acquisitionType;

    private LocalDate acquisitionDate;

    private LocalDate warrantyStart;

    private LocalDate warrantyEnd;

    private Integer usefulLifeMonths;

    private BigDecimal quantity;

    private String unitCode;

    private Long managerDeptId;

    private Long managerEmployeeId;

    private String description;

    private String remark;

    /** 动态属性值列表（新增全量写入，修改时非空则整单替换） */
    private List<ResourceAttributeValueRequest> attributeValues;

    /** 来源记录列表（仅新增时写入） */
    private List<ResourceSourceRequest> sources;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getCategoryId() { return categoryId; }
    public void setCategoryId(Long categoryId) { this.categoryId = categoryId; }
    public String getResourceCode() { return resourceCode; }
    public void setResourceCode(String resourceCode) { this.resourceCode = resourceCode; }
    public String getResourceName() { return resourceName; }
    public void setResourceName(String resourceName) { this.resourceName = resourceName; }
    public String getManagementMode() { return managementMode; }
    public void setManagementMode(String managementMode) { this.managementMode = managementMode; }
    public String getBrand() { return brand; }
    public void setBrand(String brand) { this.brand = brand; }
    public String getModel() { return model; }
    public void setModel(String model) { this.model = model; }
    public String getSpecification() { return specification; }
    public void setSpecification(String specification) { this.specification = specification; }
    public String getSerialNo() { return serialNo; }
    public void setSerialNo(String serialNo) { this.serialNo = serialNo; }
    public Long getAssetCardId() { return assetCardId; }
    public void setAssetCardId(Long assetCardId) { this.assetCardId = assetCardId; }
    public String getAssetCardNo() { return assetCardNo; }
    public void setAssetCardNo(String assetCardNo) { this.assetCardNo = assetCardNo; }
    public String getAcquisitionType() { return acquisitionType; }
    public void setAcquisitionType(String acquisitionType) { this.acquisitionType = acquisitionType; }
    public LocalDate getAcquisitionDate() { return acquisitionDate; }
    public void setAcquisitionDate(LocalDate acquisitionDate) { this.acquisitionDate = acquisitionDate; }
    public LocalDate getWarrantyStart() { return warrantyStart; }
    public void setWarrantyStart(LocalDate warrantyStart) { this.warrantyStart = warrantyStart; }
    public LocalDate getWarrantyEnd() { return warrantyEnd; }
    public void setWarrantyEnd(LocalDate warrantyEnd) { this.warrantyEnd = warrantyEnd; }
    public Integer getUsefulLifeMonths() { return usefulLifeMonths; }
    public void setUsefulLifeMonths(Integer usefulLifeMonths) { this.usefulLifeMonths = usefulLifeMonths; }
    public BigDecimal getQuantity() { return quantity; }
    public void setQuantity(BigDecimal quantity) { this.quantity = quantity; }
    public String getUnitCode() { return unitCode; }
    public void setUnitCode(String unitCode) { this.unitCode = unitCode; }
    public Long getManagerDeptId() { return managerDeptId; }
    public void setManagerDeptId(Long managerDeptId) { this.managerDeptId = managerDeptId; }
    public Long getManagerEmployeeId() { return managerEmployeeId; }
    public void setManagerEmployeeId(Long managerEmployeeId) { this.managerEmployeeId = managerEmployeeId; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    public List<ResourceAttributeValueRequest> getAttributeValues() { return attributeValues; }
    public void setAttributeValues(List<ResourceAttributeValueRequest> attributeValues) { this.attributeValues = attributeValues; }
    public List<ResourceSourceRequest> getSources() { return sources; }
    public void setSources(List<ResourceSourceRequest> sources) { this.sources = sources; }
}
