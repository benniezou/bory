package com.bory.mes.mold.domain;

import java.math.BigDecimal;
import java.time.LocalDate;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.bory.common.core.domain.BaseEntity;
import com.fasterxml.jackson.annotation.JsonFormat;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * 模具主档，对应数据库表 mold
 * <p>
 * 库中的生成列 mold_code_active（软删后置 NULL 以放行编号复用）不映射到实体，
 * 否则 insert 会把生成列写进去报错；编号唯一性由 Service 预检 + uk 兜底。
 * status 只能经 IMoldStateService 变更，寿命列只能由寿命/使用/调整链路维护。
 * </p>
 *
 * @author bory
 * @date 2026-12-05
 */
@TableName("mold")
public class Mold extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 主键（雪花ID） */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 模具编号（唯一，创建后不可变更） */
    private String moldCode;

    /** 模具名称 */
    private String moldName;

    /** 模具类型编码（mold_type_config.type_code） */
    private String typeCode;

    /** 模具分类 */
    private String moldCategory;

    /** 规格型号 */
    private String specification;

    /** 模具型号 */
    private String moldModel;

    /** 图纸编号 */
    private String drawingNo;

    /** 所有权：COMPANY/CUSTOMER/SUPPLIER/LEASED */
    private String ownershipType;

    /** 所有方类型：SUPPLIER/CUSTOMER（非 COMPANY 必填） */
    private String ownerPartyType;

    /** 所有方ID（逻辑关联客户/供应商） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long ownerPartyId;

    /** 所有方名称快照 */
    private String ownerPartyName;

    /** 租赁开始日期 */
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate leaseStartDate;

    /** 租赁结束日期 */
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate leaseEndDate;

    /** 合同编号 */
    private String contractNo;

    /** 固定资产ID（仅 COMPANY 允许非空） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long assetId;

    /** 制造商/采购供应商ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long supplierId;

    /** 制造商名称 */
    private String manufacturer;

    /** 采购日期 */
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate purchaseDate;

    /** 验收日期 */
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate acceptanceDate;

    /** 寿命方式：COUNTER/OUTPUT_QTY */
    private String lifeMethod;

    /** 寿命单位 */
    private String lifeUnit;

    /** 设计寿命（必须 > 0） */
    private BigDecimal designLife;

    /** 提醒寿命值（空则按类型阈值推算） */
    private BigDecimal warningLife;

    /** 累计已使用寿命（只由寿命链路维护） */
    private BigDecimal currentLife;

    /** 剩余寿命（只由寿命链路维护） */
    private BigDecimal remainingLife;

    /** 寿命使用比例(%)（只由寿命链路维护） */
    private BigDecimal lifeRate;

    /** 超寿命放行累计额度 */
    private BigDecimal lifeReleaseQty;

    /** 预警等级：NONE/WARNING/ALARM/CRITICAL */
    private String lifeWarningLevel;

    /** 穴数/工位数 */
    private Integer cavityCount;

    /** 状态：DRAFT/PENDING_ACCEPTANCE/AVAILABLE/IN_USE/MAINTENANCE/REPAIRING/LOCKED/SCRAPPED */
    private String status;

    /** 是否启用：1是/0否 */
    private Integer enabled;

    /** 存放地点ID（site.id） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long siteId;

    /** 存放地点全路径快照 */
    private String siteName;

    /** 具体存放位置描述 */
    private String storagePosition;

    /** 重量 */
    private BigDecimal weight;

    /** 重量单位 */
    private String weightUnit;

    /** 删除标志（0存在 2删除） */
    @TableLogic
    private String delFlag;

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

    public LocalDate getAcceptanceDate() { return acceptanceDate; }
    public void setAcceptanceDate(LocalDate acceptanceDate) { this.acceptanceDate = acceptanceDate; }

    public String getLifeMethod() { return lifeMethod; }
    public void setLifeMethod(String lifeMethod) { this.lifeMethod = lifeMethod; }

    public String getLifeUnit() { return lifeUnit; }
    public void setLifeUnit(String lifeUnit) { this.lifeUnit = lifeUnit; }

    public BigDecimal getDesignLife() { return designLife; }
    public void setDesignLife(BigDecimal designLife) { this.designLife = designLife; }

    public BigDecimal getWarningLife() { return warningLife; }
    public void setWarningLife(BigDecimal warningLife) { this.warningLife = warningLife; }

    public BigDecimal getCurrentLife() { return currentLife; }
    public void setCurrentLife(BigDecimal currentLife) { this.currentLife = currentLife; }

    public BigDecimal getRemainingLife() { return remainingLife; }
    public void setRemainingLife(BigDecimal remainingLife) { this.remainingLife = remainingLife; }

    public BigDecimal getLifeRate() { return lifeRate; }
    public void setLifeRate(BigDecimal lifeRate) { this.lifeRate = lifeRate; }

    public BigDecimal getLifeReleaseQty() { return lifeReleaseQty; }
    public void setLifeReleaseQty(BigDecimal lifeReleaseQty) { this.lifeReleaseQty = lifeReleaseQty; }

    public String getLifeWarningLevel() { return lifeWarningLevel; }
    public void setLifeWarningLevel(String lifeWarningLevel) { this.lifeWarningLevel = lifeWarningLevel; }

    public Integer getCavityCount() { return cavityCount; }
    public void setCavityCount(Integer cavityCount) { this.cavityCount = cavityCount; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public Integer getEnabled() { return enabled; }
    public void setEnabled(Integer enabled) { this.enabled = enabled; }

    public Long getSiteId() { return siteId; }
    public void setSiteId(Long siteId) { this.siteId = siteId; }

    public String getSiteName() { return siteName; }
    public void setSiteName(String siteName) { this.siteName = siteName; }

    public String getStoragePosition() { return storagePosition; }
    public void setStoragePosition(String storagePosition) { this.storagePosition = storagePosition; }

    public BigDecimal getWeight() { return weight; }
    public void setWeight(BigDecimal weight) { this.weight = weight; }

    public String getWeightUnit() { return weightUnit; }
    public void setWeightUnit(String weightUnit) { this.weightUnit = weightUnit; }

    public String getDelFlag() { return delFlag; }
    public void setDelFlag(String delFlag) { this.delFlag = delFlag; }
}
