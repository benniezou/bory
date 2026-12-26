package com.bory.common.port;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Collection;
import java.util.Date;
import java.util.List;
import java.util.Map;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonProperty;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * 资产档案端口（EAM-02：EAM 设备/维修/事件链路只经本端口读取资产主档与分类，
 * 禁止 EAM 直读 FMS 的 AssetInfo/AssetCategory Mapper/实体）。
 * <p>
 * 消费方定义形状、提供方（bory-fms）适配实现。资产主档的 JSON 字段名与格式沿用
 * {@code AssetInfo} 出参口径，详情接口无需前端改造。
 * </p>
 *
 * @author bory
 * @date 2026-12-26
 */
public interface AssetArchivePort
{
    /** 按主键读取存活资产快照；不存在或已逻辑删除返回 null */
    AssetSnapshot findAssetById(Long assetId);

    /**
     * 锁定资产行（变更/报废同口径，不过滤逻辑删除，调用方须校验 delFlag）。
     * 不存在返回 null。
     */
    AssetSnapshot lockAssetById(Long assetId);

    /**
     * 批量读取存活资产的台账派生列（分类/单位/原值），缺失或已删除的资产不在结果中。
     * 空入参返回空 Map。
     */
    Map<Long, AssetDerived> findAssetDerivedByIds(Collection<Long> assetIds);

    /** 按主键读取存活资产分类；不存在或已逻辑删除返回 null */
    AssetCategoryRef findCategoryById(Long categoryId);

    /**
     * 按分类树解析存活资产ID集合（分类末级/不存在按自身，非末级按 category_path 前缀展开子树）。
     * 入参为空返回空列表；分类下无存活资产返回空列表。
     */
    List<Long> findAssetIdsByCategoryTree(Long categoryId);

    /**
     * 可引入设备的资产候选：资产与分类均存活、分类属 B 设备门类、资产未报废、
     * 且未关联有效设备档案；关键字按资产编号/名称模糊（由提供方转义通配符），
     * 分类按自身或子树路径过滤；按资产编号排序。
     */
    List<AssetSnapshot> findEquipmentImportCandidates(String keyword, Long categoryId);

    /**
     * 稀疏更新存活资产状态并写入审计列；返回影响行数（资产不存在/已删除返回 0）。
     */
    int updateAssetStatus(Long assetId, String assetStatus, String operator, String operatorName, Date modified);

    /** 资产主档快照（字段口径与 AssetInfo 出参一致） */
    class AssetSnapshot
    {
        @JsonSerialize(using = ToStringSerializer.class)
        private Long id;
        private String assetCode;
        private String assetName;
        private String aliasName;
        private String assetCategory;
        @JsonSerialize(using = ToStringSerializer.class)
        private Long categoryId;
        private String categoryCode;
        private String categoryName;
        private String specModel;
        private String serialNo;
        private String nameplateNo;
        private String brand;
        private String manufacturer;
        private String agent;
        private String unit;
        @JsonFormat(pattern = "yyyy-MM-dd")
        private LocalDate purchaseDate;
        @JsonFormat(pattern = "yyyy-MM-dd")
        private LocalDate enableDate;
        private String acquisitionType;
        private String taxType;
        private BigDecimal originalValue;
        private BigDecimal residualRate;
        private BigDecimal residualValue;
        private BigDecimal accumulatedDepreciation;
        private BigDecimal netValue;
        private Integer usefulLifeMonths;
        private String depreciationMethod;
        private String depreciationStartRule;
        @JsonFormat(pattern = "yyyy-MM-dd")
        private LocalDate depreciationStartDate;
        @JsonFormat(pattern = "yyyy-MM-dd")
        private LocalDate depreciationExpireDate;
        private Boolean depreciationExpired;
        @JsonSerialize(using = ToStringSerializer.class)
        private Long deptId;
        private String deptName;
        @JsonSerialize(using = ToStringSerializer.class)
        private Long custodianId;
        private String custodianName;
        private String responsiblePerson;
        @JsonSerialize(using = ToStringSerializer.class)
        private Long siteId;
        private String siteName;
        private String assetStatus;
        private String mgmtCategory;
        private Integer introduceStatus;
        private String updateByName;
        private String delFlag;
        @JsonProperty(access = JsonProperty.Access.READ_ONLY)
        private String createBy;
        @JsonProperty(access = JsonProperty.Access.READ_ONLY)
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        private Date gmtCreate;
        @JsonProperty(access = JsonProperty.Access.READ_ONLY)
        private String updateBy;
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        private Date gmtModified;
        private String remark;

        public Long getId() { return id; }
        public void setId(Long id) { this.id = id; }

        public String getAssetCode() { return assetCode; }
        public void setAssetCode(String assetCode) { this.assetCode = assetCode; }

        public String getAssetName() { return assetName; }
        public void setAssetName(String assetName) { this.assetName = assetName; }

        public String getAliasName() { return aliasName; }
        public void setAliasName(String aliasName) { this.aliasName = aliasName; }

        public String getAssetCategory() { return assetCategory; }
        public void setAssetCategory(String assetCategory) { this.assetCategory = assetCategory; }

        public Long getCategoryId() { return categoryId; }
        public void setCategoryId(Long categoryId) { this.categoryId = categoryId; }

        public String getCategoryCode() { return categoryCode; }
        public void setCategoryCode(String categoryCode) { this.categoryCode = categoryCode; }

        public String getCategoryName() { return categoryName; }
        public void setCategoryName(String categoryName) { this.categoryName = categoryName; }

        public String getSpecModel() { return specModel; }
        public void setSpecModel(String specModel) { this.specModel = specModel; }

        public String getSerialNo() { return serialNo; }
        public void setSerialNo(String serialNo) { this.serialNo = serialNo; }

        public String getNameplateNo() { return nameplateNo; }
        public void setNameplateNo(String nameplateNo) { this.nameplateNo = nameplateNo; }

        public String getBrand() { return brand; }
        public void setBrand(String brand) { this.brand = brand; }

        public String getManufacturer() { return manufacturer; }
        public void setManufacturer(String manufacturer) { this.manufacturer = manufacturer; }

        public String getAgent() { return agent; }
        public void setAgent(String agent) { this.agent = agent; }

        public String getUnit() { return unit; }
        public void setUnit(String unit) { this.unit = unit; }

        public LocalDate getPurchaseDate() { return purchaseDate; }
        public void setPurchaseDate(LocalDate purchaseDate) { this.purchaseDate = purchaseDate; }

        public LocalDate getEnableDate() { return enableDate; }
        public void setEnableDate(LocalDate enableDate) { this.enableDate = enableDate; }

        public String getAcquisitionType() { return acquisitionType; }
        public void setAcquisitionType(String acquisitionType) { this.acquisitionType = acquisitionType; }

        public String getTaxType() { return taxType; }
        public void setTaxType(String taxType) { this.taxType = taxType; }

        public BigDecimal getOriginalValue() { return originalValue; }
        public void setOriginalValue(BigDecimal originalValue) { this.originalValue = originalValue; }

        public BigDecimal getResidualRate() { return residualRate; }
        public void setResidualRate(BigDecimal residualRate) { this.residualRate = residualRate; }

        public BigDecimal getResidualValue() { return residualValue; }
        public void setResidualValue(BigDecimal residualValue) { this.residualValue = residualValue; }

        public BigDecimal getAccumulatedDepreciation() { return accumulatedDepreciation; }
        public void setAccumulatedDepreciation(BigDecimal accumulatedDepreciation) { this.accumulatedDepreciation = accumulatedDepreciation; }

        public BigDecimal getNetValue() { return netValue; }
        public void setNetValue(BigDecimal netValue) { this.netValue = netValue; }

        public Integer getUsefulLifeMonths() { return usefulLifeMonths; }
        public void setUsefulLifeMonths(Integer usefulLifeMonths) { this.usefulLifeMonths = usefulLifeMonths; }

        public String getDepreciationMethod() { return depreciationMethod; }
        public void setDepreciationMethod(String depreciationMethod) { this.depreciationMethod = depreciationMethod; }

        public String getDepreciationStartRule() { return depreciationStartRule; }
        public void setDepreciationStartRule(String depreciationStartRule) { this.depreciationStartRule = depreciationStartRule; }

        public LocalDate getDepreciationStartDate() { return depreciationStartDate; }
        public void setDepreciationStartDate(LocalDate depreciationStartDate) { this.depreciationStartDate = depreciationStartDate; }

        public LocalDate getDepreciationExpireDate() { return depreciationExpireDate; }
        public void setDepreciationExpireDate(LocalDate depreciationExpireDate) { this.depreciationExpireDate = depreciationExpireDate; }

        public Boolean getDepreciationExpired() { return depreciationExpired; }
        public void setDepreciationExpired(Boolean depreciationExpired) { this.depreciationExpired = depreciationExpired; }

        public Long getDeptId() { return deptId; }
        public void setDeptId(Long deptId) { this.deptId = deptId; }

        public String getDeptName() { return deptName; }
        public void setDeptName(String deptName) { this.deptName = deptName; }

        public Long getCustodianId() { return custodianId; }
        public void setCustodianId(Long custodianId) { this.custodianId = custodianId; }

        public String getCustodianName() { return custodianName; }
        public void setCustodianName(String custodianName) { this.custodianName = custodianName; }

        public String getResponsiblePerson() { return responsiblePerson; }
        public void setResponsiblePerson(String responsiblePerson) { this.responsiblePerson = responsiblePerson; }

        public Long getSiteId() { return siteId; }
        public void setSiteId(Long siteId) { this.siteId = siteId; }

        public String getSiteName() { return siteName; }
        public void setSiteName(String siteName) { this.siteName = siteName; }

        public String getAssetStatus() { return assetStatus; }
        public void setAssetStatus(String assetStatus) { this.assetStatus = assetStatus; }

        public String getMgmtCategory() { return mgmtCategory; }
        public void setMgmtCategory(String mgmtCategory) { this.mgmtCategory = mgmtCategory; }

        public Integer getIntroduceStatus() { return introduceStatus; }
        public void setIntroduceStatus(Integer introduceStatus) { this.introduceStatus = introduceStatus; }

        public String getUpdateByName() { return updateByName; }
        public void setUpdateByName(String updateByName) { this.updateByName = updateByName; }

        public String getDelFlag() { return delFlag; }
        public void setDelFlag(String delFlag) { this.delFlag = delFlag; }

        public String getCreateBy() { return createBy; }
        public void setCreateBy(String createBy) { this.createBy = createBy; }

        public Date getGmtCreate() { return gmtCreate; }
        public void setGmtCreate(Date gmtCreate) { this.gmtCreate = gmtCreate; }

        public String getUpdateBy() { return updateBy; }
        public void setUpdateBy(String updateBy) { this.updateBy = updateBy; }

        public Date getGmtModified() { return gmtModified; }
        public void setGmtModified(Date gmtModified) { this.gmtModified = gmtModified; }

        public String getRemark() { return remark; }
        public void setRemark(String remark) { this.remark = remark; }
    }

    /** 资产台账/设备派生列最小投影 */
    class AssetDerived
    {
        private Long id;
        private Long categoryId;
        private String categoryName;
        private String unit;
        private BigDecimal originalValue;

        public Long getId() { return id; }
        public void setId(Long id) { this.id = id; }

        public Long getCategoryId() { return categoryId; }
        public void setCategoryId(Long categoryId) { this.categoryId = categoryId; }

        public String getCategoryName() { return categoryName; }
        public void setCategoryName(String categoryName) { this.categoryName = categoryName; }

        public String getUnit() { return unit; }
        public void setUnit(String unit) { this.unit = unit; }

        public BigDecimal getOriginalValue() { return originalValue; }
        public void setOriginalValue(BigDecimal originalValue) { this.originalValue = originalValue; }
    }

    /** 资产分类最小引用 */
    class AssetCategoryRef
    {
        private Long id;
        private Long parentId;
        private String categoryCode;
        private String categoryName;
        private String categoryPath;
        private Integer isLeaf;

        public Long getId() { return id; }
        public void setId(Long id) { this.id = id; }

        public Long getParentId() { return parentId; }
        public void setParentId(Long parentId) { this.parentId = parentId; }

        public String getCategoryCode() { return categoryCode; }
        public void setCategoryCode(String categoryCode) { this.categoryCode = categoryCode; }

        public String getCategoryName() { return categoryName; }
        public void setCategoryName(String categoryName) { this.categoryName = categoryName; }

        public String getCategoryPath() { return categoryPath; }
        public void setCategoryPath(String categoryPath) { this.categoryPath = categoryPath; }

        public Integer getIsLeaf() { return isLeaf; }
        public void setIsLeaf(Integer isLeaf) { this.isLeaf = isLeaf; }
    }
}
