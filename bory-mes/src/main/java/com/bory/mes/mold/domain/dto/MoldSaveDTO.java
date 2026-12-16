package com.bory.mes.mold.domain.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

/**
 * 模具主档保存入参（design §4.2.1 / §7.1）
 * <p>
 * id 为空走建档，非空走编辑。编辑时编号不可变更；状态、寿命列一律不接受入参
 * （状态走 IMoldStateService，寿命走寿命链路）。ownership_type≠COMPANY 时
 * assetId 必须为空、ownerPartyType/ownerPartyId 必填，由 Service 二次校验。
 * </p>
 *
 * @author bory
 * @date 2026-12-05
 */
public class MoldSaveDTO
{
    /** 主键ID（空=建档，非空=编辑） */
    private Long id;

    /** 模具编号（唯一，创建后不可变更） */
    @NotBlank(message = "模具编号不能为空")
    @Size(max = 64, message = "模具编号长度不能超过64个字符")
    private String moldCode;

    /** 模具名称 */
    @NotBlank(message = "模具名称不能为空")
    @Size(max = 150, message = "模具名称长度不能超过150个字符")
    private String moldName;

    /** 模具类型编码（mold_type_config.type_code，必须为启用中的类型） */
    @NotBlank(message = "模具类型不能为空")
    @Size(max = 30, message = "模具类型编码长度不能超过30个字符")
    private String typeCode;

    /** 模具分类 */
    @Size(max = 50, message = "模具分类长度不能超过50个字符")
    private String moldCategory;

    /** 规格型号 */
    @Size(max = 200, message = "规格型号长度不能超过200个字符")
    private String specification;

    /** 模具型号 */
    @Size(max = 100, message = "模具型号长度不能超过100个字符")
    private String moldModel;

    /** 图纸编号 */
    @Size(max = 100, message = "图纸编号长度不能超过100个字符")
    private String drawingNo;

    /** 所有权：COMPANY/CUSTOMER/SUPPLIER/LEASED */
    @NotBlank(message = "所有权不能为空")
    @Size(max = 20, message = "所有权编码长度不能超过20个字符")
    private String ownershipType;

    /** 所有方类型：SUPPLIER/CUSTOMER（非 COMPANY 必填） */
    @Size(max = 20, message = "所有方类型长度不能超过20个字符")
    private String ownerPartyType;

    /** 所有方ID（非 COMPANY 必填） */
    @PositiveOrZero(message = "所有方ID不能为负数")
    private Long ownerPartyId;

    /** 所有方名称快照 */
    @Size(max = 150, message = "所有方名称长度不能超过150个字符")
    private String ownerPartyName;

    /** 租赁开始日期 */
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate leaseStartDate;

    /** 租赁结束日期 */
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate leaseEndDate;

    /** 合同编号 */
    @Size(max = 100, message = "合同编号长度不能超过100个字符")
    private String contractNo;

    /** 固定资产ID（仅 COMPANY 允许非空） */
    @PositiveOrZero(message = "固定资产ID不能为负数")
    private Long assetId;

    /** 制造商/采购供应商ID */
    @PositiveOrZero(message = "供应商ID不能为负数")
    private Long supplierId;

    /** 制造商名称 */
    @Size(max = 150, message = "制造商名称长度不能超过150个字符")
    private String manufacturer;

    /** 采购日期 */
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate purchaseDate;

    /** 寿命方式：COUNTER/OUTPUT_QTY（空则取类型配置默认值） */
    @Size(max = 30, message = "寿命方式长度不能超过30个字符")
    private String lifeMethod;

    /** 寿命单位（空则取类型配置） */
    @Size(max = 20, message = "寿命单位长度不能超过20个字符")
    private String lifeUnit;

    /** 设计寿命（必须大于0） */
    @NotNull(message = "设计寿命不能为空")
    @DecimalMin(value = "0", inclusive = false, message = "设计寿命必须大于0")
    private BigDecimal designLife;

    /** 提醒寿命值（空则按类型预警阈值推算） */
    @DecimalMin(value = "0", message = "提醒寿命值不能为负数")
    private BigDecimal warningLife;

    /** 穴数/工位数 */
    @Min(value = 1, message = "穴数必须大于0")
    private Integer cavityCount;

    /** 存放地点ID（site.id，回填全路径快照） */
    @PositiveOrZero(message = "存放地点ID不能为负数")
    private Long siteId;

    /** 具体存放位置描述 */
    @Size(max = 150, message = "存放位置长度不能超过150个字符")
    private String storagePosition;

    /** 重量 */
    @DecimalMin(value = "0", message = "重量不能为负数")
    private BigDecimal weight;

    /** 重量单位 */
    @Size(max = 20, message = "重量单位长度不能超过20个字符")
    private String weightUnit;

    /** 备注 */
    @Size(max = 1000, message = "备注长度不能超过1000个字符")
    private String remark;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getMoldCode() { return moldCode; }
    public void setMoldCode(String moldCode) { this.moldCode = moldCode; }

    public String getMoldName() { return moldName; }
    public void setMoldName(String moldName) { this.moldName = moldName; }

    public String getTypeCode() { return typeCode; }
    public void setTypeCode(String typeCode) { this.typeCode = typeCode; }

    public String getMoldCategory() { return moldCategory; }
    public void setMoldCategory(String moldCategory) { this.moldCategory = moldCategory; }

    public String getSpecification() { return specification; }
    public void setSpecification(String specification) { this.specification = specification; }

    public String getMoldModel() { return moldModel; }
    public void setMoldModel(String moldModel) { this.moldModel = moldModel; }

    public String getDrawingNo() { return drawingNo; }
    public void setDrawingNo(String drawingNo) { this.drawingNo = drawingNo; }

    public String getOwnershipType() { return ownershipType; }
    public void setOwnershipType(String ownershipType) { this.ownershipType = ownershipType; }

    public String getOwnerPartyType() { return ownerPartyType; }
    public void setOwnerPartyType(String ownerPartyType) { this.ownerPartyType = ownerPartyType; }

    public Long getOwnerPartyId() { return ownerPartyId; }
    public void setOwnerPartyId(Long ownerPartyId) { this.ownerPartyId = ownerPartyId; }

    public String getOwnerPartyName() { return ownerPartyName; }
    public void setOwnerPartyName(String ownerPartyName) { this.ownerPartyName = ownerPartyName; }

    public LocalDate getLeaseStartDate() { return leaseStartDate; }
    public void setLeaseStartDate(LocalDate leaseStartDate) { this.leaseStartDate = leaseStartDate; }

    public LocalDate getLeaseEndDate() { return leaseEndDate; }
    public void setLeaseEndDate(LocalDate leaseEndDate) { this.leaseEndDate = leaseEndDate; }

    public String getContractNo() { return contractNo; }
    public void setContractNo(String contractNo) { this.contractNo = contractNo; }

    public Long getAssetId() { return assetId; }
    public void setAssetId(Long assetId) { this.assetId = assetId; }

    public Long getSupplierId() { return supplierId; }
    public void setSupplierId(Long supplierId) { this.supplierId = supplierId; }

    public String getManufacturer() { return manufacturer; }
    public void setManufacturer(String manufacturer) { this.manufacturer = manufacturer; }

    public LocalDate getPurchaseDate() { return purchaseDate; }
    public void setPurchaseDate(LocalDate purchaseDate) { this.purchaseDate = purchaseDate; }

    public String getLifeMethod() { return lifeMethod; }
    public void setLifeMethod(String lifeMethod) { this.lifeMethod = lifeMethod; }

    public String getLifeUnit() { return lifeUnit; }
    public void setLifeUnit(String lifeUnit) { this.lifeUnit = lifeUnit; }

    public BigDecimal getDesignLife() { return designLife; }
    public void setDesignLife(BigDecimal designLife) { this.designLife = designLife; }

    public BigDecimal getWarningLife() { return warningLife; }
    public void setWarningLife(BigDecimal warningLife) { this.warningLife = warningLife; }

    public Integer getCavityCount() { return cavityCount; }
    public void setCavityCount(Integer cavityCount) { this.cavityCount = cavityCount; }

    public Long getSiteId() { return siteId; }
    public void setSiteId(Long siteId) { this.siteId = siteId; }

    public String getStoragePosition() { return storagePosition; }
    public void setStoragePosition(String storagePosition) { this.storagePosition = storagePosition; }

    public BigDecimal getWeight() { return weight; }
    public void setWeight(BigDecimal weight) { this.weight = weight; }

    public String getWeightUnit() { return weightUnit; }
    public void setWeightUnit(String weightUnit) { this.weightUnit = weightUnit; }

    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
}
