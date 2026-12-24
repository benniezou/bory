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
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import org.apache.commons.lang3.builder.ToStringBuilder;
import org.apache.commons.lang3.builder.ToStringStyle;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * 采购收货单主表，对应数据库表 purchase_receipt
 * <p>
 * 收货单没有「草稿」阶段的写接口：新增即确认入库（receipt_status=2），
 * 数量回写与单据落库在同一事务内完成；作废（3）会把数量从订单行上原路扣回，
 * 已关闭（po_status=3）的订单不允许再收货/作废，避免关闭后数量被悄悄改动。
 * </p>
 *
 * @author bory
 * @date 2026-11-29
 */
@TableName("purchase_receipt")
public class PurchaseReceipt extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 主键ID，雪花算法生成 */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 采购收货单号：服务端按 PURCHASE_RECEIPT 规则发号 */
    private String receiptNo;

    /** 采购订单主表ID */
    @NotNull(message = "关联采购订单不能为空")
    private Long poId;

    /** 供应商ID */
    private Long supplierId;

    /** 收货日期 */
    @JsonFormat(pattern = "yyyy-MM-dd")
    @NotNull(message = "收货日期不能为空")
    private LocalDate receiptDate;

    /** 供应商送货单号 */
    private String deliveryNoteNo;

    /** 单据状态：取字典 erp_receipt_status（0草稿 1待质检/入库 2已入库 3已作废） */
    private String receiptStatus;

    /** 删除标志（0存在 2删除） */
    @TableLogic
    private String delFlag;

    /** CNERP厂区代码：非空表示历史导入单，不允许作废（数量未进入订单进度回写） */
    @TableField("c_code")
    private String cCode;

    /** 收货明细行，非数据库字段 */
    @TableField(exist = false)
    @Valid
    @NotEmpty(message = "收货明细不能为空")
    private List<PurchaseReceiptItem> items;

    /** 采购订单号，查询时回填 */
    @TableField(exist = false)
    private String poNo;

    /** 供应商编码快照：收货时服务端写入；入参只读，历史单据不随主档改名 */
    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    private String supplierCode;

    /** 供应商名称快照：收货时服务端写入；入参只读 */
    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    private String supplierName;

    /** 结算币种（RMB 归一为 CNY）：收货时服务端按订单币种写入；入参只读（BORY-12-0147） */
    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    private String currency;

    /** 汇率（1 外币 = N 本位币）：CNY 落 1，外币按收货日从汇率模块取得；入参只读 */
    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    private BigDecimal exchangeRate;

    /** 税点（percent-number，13.00 表示 13%）：以订单头税率落库；入参只读 */
    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    private BigDecimal taxRate;

    /** 原币未税金额（明细行 oamt 汇总）：服务端重算落库；入参只读 */
    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    private BigDecimal origAmount;

    /** 原币税额（明细行 otax 汇总）：服务端重算落库；入参只读 */
    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    private BigDecimal origTaxAmount;

    /** 本币未税金额（原币未税 × 汇率逐行舍入汇总）；入参只读 */
    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    private BigDecimal untaxedAmount;

    /** 本币税额（原币税额 × 汇率逐行舍入汇总）；入参只读 */
    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    private BigDecimal taxAmount;

    /** 本币价税合计（untaxed_amount + tax_amount）；入参只读 */
    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    private BigDecimal totalAmount;

    /** 单价是否含税（Y 是）：采购行单价口径为含税单价，服务端固定落 Y；入参只读 */
    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    @TableField("includetax")
    private String includeTax;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getReceiptNo() { return receiptNo; }
    public void setReceiptNo(String receiptNo) { this.receiptNo = receiptNo; }

    public Long getPoId() { return poId; }
    public void setPoId(Long poId) { this.poId = poId; }

    public Long getSupplierId() { return supplierId; }
    public void setSupplierId(Long supplierId) { this.supplierId = supplierId; }

    public LocalDate getReceiptDate() { return receiptDate; }
    public void setReceiptDate(LocalDate receiptDate) { this.receiptDate = receiptDate; }

    public String getDeliveryNoteNo() { return deliveryNoteNo; }
    public void setDeliveryNoteNo(String deliveryNoteNo) { this.deliveryNoteNo = deliveryNoteNo; }

    public String getReceiptStatus() { return receiptStatus; }
    public void setReceiptStatus(String receiptStatus) { this.receiptStatus = receiptStatus; }

    public String getDelFlag() { return delFlag; }
    public void setDelFlag(String delFlag) { this.delFlag = delFlag; }

    /** 字段首字母小写 + C 开头，getCCode 会被 Jackson 折叠成 ccode，显式钉住 JSON 属性名 cCode */
    @JsonProperty("cCode")
    public String getCCode() { return cCode; }
    @JsonProperty("cCode")
    public void setCCode(String cCode) { this.cCode = cCode; }

    public List<PurchaseReceiptItem> getItems() { return items; }
    public void setItems(List<PurchaseReceiptItem> items) { this.items = items; }

    public String getPoNo() { return poNo; }
    public void setPoNo(String poNo) { this.poNo = poNo; }

    public String getSupplierCode() { return supplierCode; }
    public void setSupplierCode(String supplierCode) { this.supplierCode = supplierCode; }

    public String getSupplierName() { return supplierName; }
    public void setSupplierName(String supplierName) { this.supplierName = supplierName; }

    public String getCurrency() { return currency; }
    public void setCurrency(String currency) { this.currency = currency; }

    public BigDecimal getExchangeRate() { return exchangeRate; }
    public void setExchangeRate(BigDecimal exchangeRate) { this.exchangeRate = exchangeRate; }

    public BigDecimal getTaxRate() { return taxRate; }
    public void setTaxRate(BigDecimal taxRate) { this.taxRate = taxRate; }

    public BigDecimal getOrigAmount() { return origAmount; }
    public void setOrigAmount(BigDecimal origAmount) { this.origAmount = origAmount; }

    public BigDecimal getOrigTaxAmount() { return origTaxAmount; }
    public void setOrigTaxAmount(BigDecimal origTaxAmount) { this.origTaxAmount = origTaxAmount; }

    public BigDecimal getUntaxedAmount() { return untaxedAmount; }
    public void setUntaxedAmount(BigDecimal untaxedAmount) { this.untaxedAmount = untaxedAmount; }

    public BigDecimal getTaxAmount() { return taxAmount; }
    public void setTaxAmount(BigDecimal taxAmount) { this.taxAmount = taxAmount; }

    public BigDecimal getTotalAmount() { return totalAmount; }
    public void setTotalAmount(BigDecimal totalAmount) { this.totalAmount = totalAmount; }

    public String getIncludeTax() { return includeTax; }
    public void setIncludeTax(String includeTax) { this.includeTax = includeTax; }

    @Override
    public String toString()
    {
        return new ToStringBuilder(this, ToStringStyle.MULTI_LINE_STYLE)
                .append("id", getId())
                .append("receiptNo", getReceiptNo())
                .append("poId", getPoId())
                .append("supplierId", getSupplierId())
                .append("receiptDate", getReceiptDate())
                .append("deliveryNoteNo", getDeliveryNoteNo())
                .append("receiptStatus", getReceiptStatus())
                .append("delFlag", getDelFlag())
                .append("cCode", getCCode())
                .append("poNo", getPoNo())
                .append("supplierCode", getSupplierCode())
                .append("supplierName", getSupplierName())
                .append("currency", getCurrency())
                .append("exchangeRate", getExchangeRate())
                .append("taxRate", getTaxRate())
                .append("origAmount", getOrigAmount())
                .append("origTaxAmount", getOrigTaxAmount())
                .append("untaxedAmount", getUntaxedAmount())
                .append("taxAmount", getTaxAmount())
                .append("totalAmount", getTotalAmount())
                .append("includeTax", getIncludeTax())
                .append("createBy", getCreateBy())
                .append("gmtCreate", getGmtCreate())
                .append("updateBy", getUpdateBy())
                .append("gmtModified", getGmtModified())
                .toString();
    }
}
