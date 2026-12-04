package com.bory.purchase.domain;

import java.math.BigDecimal;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.bory.common.core.domain.BaseEntity;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.apache.commons.lang3.builder.ToStringBuilder;
import org.apache.commons.lang3.builder.ToStringStyle;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * 供应商物料供货能力，对应数据库表 supplier_capability
 * <p>
 * 独立于合约维护：先有「这家供应商能供这个物料」的准入与产能信息，才允许挂阶梯价、
 * 进分配策略、参与选商。同一供应商同一物料只允许一条有效记录（库端 active_key 生成列
 * 唯一索引兜底），供货资格为 QUALIFIED 时才被选商引擎纳入候选。
 * 历史遗留表 supplier_material（物料供应商准入及报价履历）结构不同且无代码引用，勿混用。
 * </p>
 *
 * @author bory
 * @date 2026-11-29
 */
@TableName("supplier_capability")
public class SupplierMaterial extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 主键ID，雪花算法生成 */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 供应商ID（supplier.id） */
    @NotNull(message = "供应商不能为空")
    private Long supplierId;

    /** 物料ID（material.id） */
    @NotNull(message = "物料不能为空")
    private Long materialId;

    /** 厂商料号 */
    private String supplierPartNo;

    /** 采购单位（字典 erp_material_unit 的 dict_value） */
    @NotBlank(message = "采购单位不能为空")
    private String purchaseUom;

    /** 标准采购前置天数 */
    private Integer leadTime;

    /** 前置期类型：字典 erp_lead_time_type（CALENDAR_DAY/WORKDAY） */
    private String leadTimeType;

    /** 最低采购量 MOQ */
    private BigDecimal minOrderQty;

    /** 采购倍数 */
    private BigDecimal orderMultiple;

    /** 经济订购量 */
    private BigDecimal eoq;

    /** 月供应能力 */
    private BigDecimal monthlyCapacity;

    /** 产能单位 */
    private String capacityUom;

    /** 材料来源地 */
    private String sourcePlace;

    /** 是否重量计价：0否 1是 */
    private Integer weightPricing;

    /** 供货资格状态：字典 erp_supplier_qual_status */
    private String qualificationStatus;

    /** 是否优选供应商：0否 1是 */
    private Integer preferredFlag;

    /** 删除标志（0存在 2删除） */
    @TableLogic
    private String delFlag;

    /** 供应商编码，查询时回填 */
    @TableField(exist = false)
    private String supplierCode;

    /** 供应商名称，查询时回填 */
    @TableField(exist = false)
    private String supplierName;

    /** 物料编码，查询时回填 */
    @TableField(exist = false)
    private String materialCode;

    /** 物料名称，查询时回填 */
    @TableField(exist = false)
    private String materialName;

    /** 规格型号，查询时回填 */
    @TableField(exist = false)
    private String specModel;

    /** 有效阶梯价条数，查询时回填 */
    @TableField(exist = false)
    private Integer priceCount;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getSupplierId() { return supplierId; }
    public void setSupplierId(Long supplierId) { this.supplierId = supplierId; }

    public Long getMaterialId() { return materialId; }
    public void setMaterialId(Long materialId) { this.materialId = materialId; }

    public String getSupplierPartNo() { return supplierPartNo; }
    public void setSupplierPartNo(String supplierPartNo) { this.supplierPartNo = supplierPartNo; }

    public String getPurchaseUom() { return purchaseUom; }
    public void setPurchaseUom(String purchaseUom) { this.purchaseUom = purchaseUom; }

    public Integer getLeadTime() { return leadTime; }
    public void setLeadTime(Integer leadTime) { this.leadTime = leadTime; }

    public String getLeadTimeType() { return leadTimeType; }
    public void setLeadTimeType(String leadTimeType) { this.leadTimeType = leadTimeType; }

    public BigDecimal getMinOrderQty() { return minOrderQty; }
    public void setMinOrderQty(BigDecimal minOrderQty) { this.minOrderQty = minOrderQty; }

    public BigDecimal getOrderMultiple() { return orderMultiple; }
    public void setOrderMultiple(BigDecimal orderMultiple) { this.orderMultiple = orderMultiple; }

    public BigDecimal getEoq() { return eoq; }
    public void setEoq(BigDecimal eoq) { this.eoq = eoq; }

    public BigDecimal getMonthlyCapacity() { return monthlyCapacity; }
    public void setMonthlyCapacity(BigDecimal monthlyCapacity) { this.monthlyCapacity = monthlyCapacity; }

    public String getCapacityUom() { return capacityUom; }
    public void setCapacityUom(String capacityUom) { this.capacityUom = capacityUom; }

    public String getSourcePlace() { return sourcePlace; }
    public void setSourcePlace(String sourcePlace) { this.sourcePlace = sourcePlace; }

    public Integer getWeightPricing() { return weightPricing; }
    public void setWeightPricing(Integer weightPricing) { this.weightPricing = weightPricing; }

    public String getQualificationStatus() { return qualificationStatus; }
    public void setQualificationStatus(String qualificationStatus) { this.qualificationStatus = qualificationStatus; }

    public Integer getPreferredFlag() { return preferredFlag; }
    public void setPreferredFlag(Integer preferredFlag) { this.preferredFlag = preferredFlag; }

    public String getDelFlag() { return delFlag; }
    public void setDelFlag(String delFlag) { this.delFlag = delFlag; }

    public String getSupplierCode() { return supplierCode; }
    public void setSupplierCode(String supplierCode) { this.supplierCode = supplierCode; }

    public String getSupplierName() { return supplierName; }
    public void setSupplierName(String supplierName) { this.supplierName = supplierName; }

    public String getMaterialCode() { return materialCode; }
    public void setMaterialCode(String materialCode) { this.materialCode = materialCode; }

    public String getMaterialName() { return materialName; }
    public void setMaterialName(String materialName) { this.materialName = materialName; }

    public String getSpecModel() { return specModel; }
    public void setSpecModel(String specModel) { this.specModel = specModel; }

    public Integer getPriceCount() { return priceCount; }
    public void setPriceCount(Integer priceCount) { this.priceCount = priceCount; }

    @Override
    public String toString()
    {
        return new ToStringBuilder(this, ToStringStyle.MULTI_LINE_STYLE)
                .append("id", getId())
                .append("supplierId", getSupplierId())
                .append("materialId", getMaterialId())
                .append("purchaseUom", getPurchaseUom())
                .append("minOrderQty", getMinOrderQty())
                .append("orderMultiple", getOrderMultiple())
                .append("leadTime", getLeadTime())
                .append("qualificationStatus", getQualificationStatus())
                .append("delFlag", getDelFlag())
                .toString();
    }
}
