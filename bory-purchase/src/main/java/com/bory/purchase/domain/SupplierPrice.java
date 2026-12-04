package com.bory.purchase.domain;

import java.math.BigDecimal;
import java.time.LocalDate;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.bory.common.core.domain.BaseEntity;
import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import org.apache.commons.lang3.builder.ToStringBuilder;
import org.apache.commons.lang3.builder.ToStringStyle;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * 供应商采购价格，对应数据库表 supplier_price
 * <p>
 * 一行 = 一个价格阶梯：数量区间 [min_qty, max_qty]（max 为空表示无上限）× 有效期。
 * price 是「每 price_unit_qty 个采购单位」的价格（例如每 100 件报价），
 * 选商时先除以计价基数得到单价再乘需求数量。
 * 同供货关系 + 同价格类型 + 区间与有效期交叉视为重叠，服务层直接拒绝。
 * </p>
 *
 * @author bory
 * @date 2026-11-29
 */
@TableName("supplier_price")
public class SupplierPrice extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 主键ID，雪花算法生成 */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 供货关系ID（supplier_capability.id） */
    @NotNull(message = "供货关系不能为空")
    private Long supplierMaterialId;

    /** 来源合约ID（可为空，临时价/特殊价不挂合约） */
    private Long agreementId;

    /** 来源合约物料行ID（可为空） */
    private Long agreementItemId;

    /** 价格类型：字典 erp_price_type（AGREEMENT/SPOT/SPECIAL） */
    private String priceType;

    /** 币别 */
    private String currency;

    /** 采购单价（按计价数量基数） */
    @NotNull(message = "价格不能为空")
    @DecimalMin(value = "0.000001", message = "价格必须大于 0")
    private BigDecimal price;

    /** 价格计价单位 */
    private String priceUom;

    /** 计价数量基数：100 表示每 100 个采购单位报此价 */
    private BigDecimal priceUnitQty;

    /** 是否含税：0不含税 1含税 */
    private Integer taxIncluded;

    /** 税率（%），13.0000 表示 13% */
    private BigDecimal taxRate;

    /** 阶梯适用最小数量（含） */
    private BigDecimal minQty;

    /** 阶梯适用最大数量（含），空表示无上限 */
    private BigDecimal maxQty;

    /** 生效日期 */
    @JsonFormat(pattern = "yyyy-MM-dd")
    @NotNull(message = "生效日期不能为空")
    private LocalDate effectiveDate;

    /** 失效日期 */
    @JsonFormat(pattern = "yyyy-MM-dd")
    @NotNull(message = "失效日期不能为空")
    private LocalDate expiryDate;

    /** 价格状态：字典 erp_price_status */
    private String priceStatus;

    /** 调价原因 */
    private String changeReason;

    /** 删除标志（0存在 2删除） */
    @TableLogic
    private String delFlag;

    /** 供应商ID，查询时回填 */
    @TableField(exist = false)
    private Long supplierId;

    /** 供应商名称，查询时回填 */
    @TableField(exist = false)
    private String supplierName;

    /** 物料ID，查询时回填 */
    @TableField(exist = false)
    private Long materialId;

    /** 物料编码，查询时回填 */
    @TableField(exist = false)
    private String materialCode;

    /** 物料名称，查询时回填 */
    @TableField(exist = false)
    private String materialName;

    /** 采购单位，查询时回填（供货关系上的 purchase_uom） */
    @TableField(exist = false)
    private String purchaseUom;

    /** 合约编号，查询时回填 */
    @TableField(exist = false)
    private String agreementNo;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getSupplierMaterialId() { return supplierMaterialId; }
    public void setSupplierMaterialId(Long supplierMaterialId) { this.supplierMaterialId = supplierMaterialId; }

    public Long getAgreementId() { return agreementId; }
    public void setAgreementId(Long agreementId) { this.agreementId = agreementId; }

    public Long getAgreementItemId() { return agreementItemId; }
    public void setAgreementItemId(Long agreementItemId) { this.agreementItemId = agreementItemId; }

    public String getPriceType() { return priceType; }
    public void setPriceType(String priceType) { this.priceType = priceType; }

    public String getCurrency() { return currency; }
    public void setCurrency(String currency) { this.currency = currency; }

    public BigDecimal getPrice() { return price; }
    public void setPrice(BigDecimal price) { this.price = price; }

    public String getPriceUom() { return priceUom; }
    public void setPriceUom(String priceUom) { this.priceUom = priceUom; }

    public BigDecimal getPriceUnitQty() { return priceUnitQty; }
    public void setPriceUnitQty(BigDecimal priceUnitQty) { this.priceUnitQty = priceUnitQty; }

    public Integer getTaxIncluded() { return taxIncluded; }
    public void setTaxIncluded(Integer taxIncluded) { this.taxIncluded = taxIncluded; }

    public BigDecimal getTaxRate() { return taxRate; }
    public void setTaxRate(BigDecimal taxRate) { this.taxRate = taxRate; }

    public BigDecimal getMinQty() { return minQty; }
    public void setMinQty(BigDecimal minQty) { this.minQty = minQty; }

    public BigDecimal getMaxQty() { return maxQty; }
    public void setMaxQty(BigDecimal maxQty) { this.maxQty = maxQty; }

    public LocalDate getEffectiveDate() { return effectiveDate; }
    public void setEffectiveDate(LocalDate effectiveDate) { this.effectiveDate = effectiveDate; }

    public LocalDate getExpiryDate() { return expiryDate; }
    public void setExpiryDate(LocalDate expiryDate) { this.expiryDate = expiryDate; }

    public String getPriceStatus() { return priceStatus; }
    public void setPriceStatus(String priceStatus) { this.priceStatus = priceStatus; }

    public String getChangeReason() { return changeReason; }
    public void setChangeReason(String changeReason) { this.changeReason = changeReason; }

    public String getDelFlag() { return delFlag; }
    public void setDelFlag(String delFlag) { this.delFlag = delFlag; }

    public Long getSupplierId() { return supplierId; }
    public void setSupplierId(Long supplierId) { this.supplierId = supplierId; }

    public String getSupplierName() { return supplierName; }
    public void setSupplierName(String supplierName) { this.supplierName = supplierName; }

    public Long getMaterialId() { return materialId; }
    public void setMaterialId(Long materialId) { this.materialId = materialId; }

    public String getMaterialCode() { return materialCode; }
    public void setMaterialCode(String materialCode) { this.materialCode = materialCode; }

    public String getMaterialName() { return materialName; }
    public void setMaterialName(String materialName) { this.materialName = materialName; }

    public String getPurchaseUom() { return purchaseUom; }
    public void setPurchaseUom(String purchaseUom) { this.purchaseUom = purchaseUom; }

    public String getAgreementNo() { return agreementNo; }
    public void setAgreementNo(String agreementNo) { this.agreementNo = agreementNo; }

    @Override
    public String toString()
    {
        return new ToStringBuilder(this, ToStringStyle.MULTI_LINE_STYLE)
                .append("id", getId())
                .append("supplierMaterialId", getSupplierMaterialId())
                .append("priceType", getPriceType())
                .append("price", getPrice())
                .append("priceUnitQty", getPriceUnitQty())
                .append("minQty", getMinQty())
                .append("maxQty", getMaxQty())
                .append("priceStatus", getPriceStatus())
                .toString();
    }
}
