package com.bory.gad.asset.domain;

import java.math.BigDecimal;
import java.time.LocalDate;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.bory.common.core.domain.BaseEntity;
import com.fasterxml.jackson.annotation.JsonFormat;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * 资产主表，对应数据库表 asset_info
 *
 * @author bory
 * @date 2026-12-02
 */
@TableName("asset_info")
public class AssetInfo extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 主键（雪花ID） */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 公司ID（V1固定1） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long companyId;

    /** 资产编号 */
    private String assetCode;

    /** 资产名称 */
    private String assetName;

    /** 别名 */
    private String aliasName;

    /** 资产大类：字典 erp_asset_category（决定扩展表，不是分类字典） */
    private String assetCategory;

    /** 资产分类ID（asset_category.id，末级分类） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long categoryId;

    /** 建档时分类编码快照 */
    private String categoryCode;

    /** 建档时分类名称快照 */
    private String categoryName;

    /** 规格型号 */
    private String specModel;

    /** 序列号 */
    private String serialNo;

    /** 铭牌编号/出厂序列号 */
    private String nameplateNo;

    /** 品牌 */
    private String brand;

    /** 制造厂商 */
    private String manufacturer;

    /** 代理厂商 */
    private String agent;

    /** 计量单位 */
    private String unit;

    /** 购置日期 */
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate purchaseDate;

    /** 启用日期 */
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate enableDate;

    /** 取得方式：字典 erp_asset_source_type（内购 DOMESTIC/外购 OVERSEAS/投入 CONTRIBUTED） */
    private String acquisitionType;

    /** 税别：字典 erp_asset_tax_type（内购/进口免税/进口应税） */
    private String taxType;

    /** 原值 */
    private BigDecimal originalValue;

    /** 预计净残值率(%) */
    private BigDecimal residualRate;

    /** 预计净残值 */
    private BigDecimal residualValue;

    /** 累计折旧 */
    private BigDecimal accumulatedDepreciation;

    /** 净值 */
    private BigDecimal netValue;

    /** 使用寿命(月) */
    private Integer usefulLifeMonths;

    /** 折旧方法：字典 erp_asset_depreciation_method */
    private String depreciationMethod;

    /** 实际折旧起算规则：NEXT_MONTH/CURRENT_MONTH/MANUAL */
    private String depreciationStartRule;

    /** 实际折旧开始日期 */
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate depreciationStartDate;

    /** 折旧到期日（派生：折旧开始日期 + 使用寿命月数，不落库） */
    @TableField(exist = false)
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate depreciationExpireDate;

    /** 是否到期（派生：今天不早于折旧到期日，不落库） */
    @TableField(exist = false)
    private Boolean depreciationExpired;

    /** 使用部门ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long deptId;

    /** 使用部门快照 */
    private String deptName;

    /** 保管人ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long custodianId;

    /** 保管人快照 */
    private String custodianName;

    /** 责任者 */
    private String responsiblePerson;

    /** 存放地点ID（site.id） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long siteId;

    /** 存放地点全路径快照 */
    private String siteName;

    /** 状态：字典 erp_asset_status */
    private String assetStatus;

    /** 管理类别 */
    private String mgmtCategory;

    /** 设备引入状态（0-未引入 1-已引入设备档案） */
    private Integer introduceStatus;

    /** 更新人姓名快照 */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private String updateByName;

    /** 删除标志（0存在 2删除） */
    @TableLogic
    private String delFlag;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }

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
}
