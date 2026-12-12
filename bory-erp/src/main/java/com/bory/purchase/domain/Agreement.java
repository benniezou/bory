package com.bory.purchase.domain;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.bory.common.core.domain.BaseEntity;
import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.apache.commons.lang3.builder.ToStringBuilder;
import org.apache.commons.lang3.builder.ToStringStyle;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * 厂商合约主档，对应数据库表 agreement
 * <p>
 * 合约编号由编码中心 AGREEMENT 规则发号，新增时忽略入参、修改时不可变更。
 * 状态机：草稿 → 待审核 → 已批准 → 生效中 ↔ 已暂停 → 已终止；已批准且基日落在
 * 有效期内才允许生效，生效后其协议价才能被选商引擎采用。
 * 变更（条款/范围/有效期）通过 agreement_change 写条款级前后值留痕，实质变更行内 version_no+1；
 * parent_id 版本行回链需先调整 uk_agreement_no 唯一键（DDL），当前恒为空。
 * </p>
 *
 * @author bory
 * @date 2026-11-29
 */
@TableName("agreement")
public class Agreement extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 主键ID，雪花算法生成 */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 合约编号：服务端按 AGREEMENT 规则发号，新增/修改均忽略入参 */
    private String agreementNo;

    /** 合约名称 */
    @NotBlank(message = "合约名称不能为空")
    private String agreementName;

    /** 合约类型：字典 erp_agreement_type（FRAMEWORK/ANNUAL/PROJECT/SPOT） */
    private String agreementType;

    /** 供应商ID（supplier.id） */
    @NotNull(message = "供应商不能为空")
    private Long supplierId;

    /** 双方商务合同编号 */
    private String externalContractNo;

    /** 签署日期 */
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate signedDate;

    /** 生效日期 */
    @JsonFormat(pattern = "yyyy-MM-dd")
    @NotNull(message = "生效日期不能为空")
    private LocalDate effectiveDate;

    /** 终止日期 */
    @JsonFormat(pattern = "yyyy-MM-dd")
    @NotNull(message = "终止日期不能为空")
    private LocalDate expiryDate;

    /** 采购负责人用户ID */
    private Long buyerUserId;

    /** 默认币别 */
    private String currency;

    /** 付款条件：字典 supplier_payment_terms */
    private String paymentTerms;

    /** 运费承担：字典 supplier_freight_pay */
    private String freightPay;

    /** 交货条件 */
    private String deliveryTerms;

    /** 税别 */
    private String taxType;

    /** 默认税率（%），13.0000 表示 13% */
    private BigDecimal taxRate;

    /** 合约状态：字典 erp_agreement_status */
    private String status;

    /** 版本号 */
    private Integer versionNo;

    /** 上一版本合约ID */
    private Long parentId;

    /** 删除标志（0存在 2删除） */
    @TableLogic
    private String delFlag;

    /** 覆盖物料范围，非数据库字段 */
    @TableField(exist = false)
    @Valid
    private List<AgreementItem> items;

    /** 变更记录，非数据库字段（详情页展示） */
    @TableField(exist = false)
    private List<AgreementChange> changes;

    /** 供应商编码，查询时回填 */
    @TableField(exist = false)
    private String supplierCode;

    /** 供应商名称，查询时回填 */
    @TableField(exist = false)
    private String supplierName;

    /** 已覆盖物料数，列表页回填 */
    @TableField(exist = false)
    private Integer itemCount;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getAgreementNo() { return agreementNo; }
    public void setAgreementNo(String agreementNo) { this.agreementNo = agreementNo; }

    public String getAgreementName() { return agreementName; }
    public void setAgreementName(String agreementName) { this.agreementName = agreementName; }

    public String getAgreementType() { return agreementType; }
    public void setAgreementType(String agreementType) { this.agreementType = agreementType; }

    public Long getSupplierId() { return supplierId; }
    public void setSupplierId(Long supplierId) { this.supplierId = supplierId; }

    public String getExternalContractNo() { return externalContractNo; }
    public void setExternalContractNo(String externalContractNo) { this.externalContractNo = externalContractNo; }

    public LocalDate getSignedDate() { return signedDate; }
    public void setSignedDate(LocalDate signedDate) { this.signedDate = signedDate; }

    public LocalDate getEffectiveDate() { return effectiveDate; }
    public void setEffectiveDate(LocalDate effectiveDate) { this.effectiveDate = effectiveDate; }

    public LocalDate getExpiryDate() { return expiryDate; }
    public void setExpiryDate(LocalDate expiryDate) { this.expiryDate = expiryDate; }

    public Long getBuyerUserId() { return buyerUserId; }
    public void setBuyerUserId(Long buyerUserId) { this.buyerUserId = buyerUserId; }

    public String getCurrency() { return currency; }
    public void setCurrency(String currency) { this.currency = currency; }

    public String getPaymentTerms() { return paymentTerms; }
    public void setPaymentTerms(String paymentTerms) { this.paymentTerms = paymentTerms; }

    public String getFreightPay() { return freightPay; }
    public void setFreightPay(String freightPay) { this.freightPay = freightPay; }

    public String getDeliveryTerms() { return deliveryTerms; }
    public void setDeliveryTerms(String deliveryTerms) { this.deliveryTerms = deliveryTerms; }

    public String getTaxType() { return taxType; }
    public void setTaxType(String taxType) { this.taxType = taxType; }

    public BigDecimal getTaxRate() { return taxRate; }
    public void setTaxRate(BigDecimal taxRate) { this.taxRate = taxRate; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public Integer getVersionNo() { return versionNo; }
    public void setVersionNo(Integer versionNo) { this.versionNo = versionNo; }

    public Long getParentId() { return parentId; }
    public void setParentId(Long parentId) { this.parentId = parentId; }

    public String getDelFlag() { return delFlag; }
    public void setDelFlag(String delFlag) { this.delFlag = delFlag; }

    public List<AgreementItem> getItems() { return items; }
    public void setItems(List<AgreementItem> items) { this.items = items; }

    public List<AgreementChange> getChanges() { return changes; }
    public void setChanges(List<AgreementChange> changes) { this.changes = changes; }

    public String getSupplierCode() { return supplierCode; }
    public void setSupplierCode(String supplierCode) { this.supplierCode = supplierCode; }

    public String getSupplierName() { return supplierName; }
    public void setSupplierName(String supplierName) { this.supplierName = supplierName; }

    public Integer getItemCount() { return itemCount; }
    public void setItemCount(Integer itemCount) { this.itemCount = itemCount; }

    @Override
    public String toString()
    {
        return new ToStringBuilder(this, ToStringStyle.MULTI_LINE_STYLE)
                .append("id", getId())
                .append("agreementNo", getAgreementNo())
                .append("agreementName", getAgreementName())
                .append("agreementType", getAgreementType())
                .append("supplierId", getSupplierId())
                .append("effectiveDate", getEffectiveDate())
                .append("expiryDate", getExpiryDate())
                .append("status", getStatus())
                .append("taxRate", getTaxRate())
                .append("delFlag", getDelFlag())
                .toString();
    }
}
