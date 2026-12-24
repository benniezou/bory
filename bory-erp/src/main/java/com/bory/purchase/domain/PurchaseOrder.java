package com.bory.purchase.domain;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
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
 * 采购订单主表，对应数据库表 purchase_order
 * <p>
 * 状态拆两维：审批状态 audit_status（0草稿 1审批中 2已生效 3已驳回）决定单据能不能收货，
 * 执行状态 po_status（0待执行 1部分到货 2已完成 3已关闭）由收货回写，不允许前端直接改。
 * 金额三件套（不含税/税额/含税）在服务端按行重算后汇总，前端传入的汇总值不作数。
 * 删除是逻辑删除（del_flag：0 存在 / 2 删除），仅草稿/已驳回且未发生收货的订单允许删除。
 * </p>
 *
 * @author bory
 * @date 2026-11-29
 */
@TableName("purchase_order")
public class PurchaseOrder extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 主键ID，雪花算法生成 */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 采购订单号：服务端按 PURCHASE_ORDER 规则发号，新增时忽略入参，修改时不可变更 */
    private String poNo;

    /** 供应商ID（supplier.id） */
    @NotNull(message = "供应商不能为空")
    private Long supplierId;

    /** 采购员用户ID */
    private Long buyerUserId;

    /** 下单日期 */
    @JsonFormat(pattern = "yyyy-MM-dd")
    @NotNull(message = "下单日期不能为空")
    private LocalDate orderDate;

    /** 约定交货日期 */
    @JsonFormat(pattern = "yyyy-MM-dd")
    @NotNull(message = "约定交货日期不能为空")
    private LocalDate deliveryDate;

    /** 结算币种 */
    private String currency;

    /** 默认税率（%），行税率缺省时取此值 */
    private BigDecimal taxRate;

    /** 不含税总金额 */
    private BigDecimal untaxedAmount;

    /** 税额合计 */
    private BigDecimal taxAmount;

    /** 含税总金额 */
    private BigDecimal totalAmount;

    /** 结算账期（天） */
    private Integer paymentDays;

    /** 审批状态：取字典 erp_doc_audit_status（0草稿 1审批中 2已生效 3已驳回） */
    private String auditStatus;

    /** 执行状态：取字典 erp_po_status（0待执行 1部分到货 2已完成 3已关闭） */
    private String poStatus;

    /** 删除标志（0存在 2删除） */
    @TableLogic
    private String delFlag;

    /**
     * 乐观锁版本号：只有编辑保存（表单回填后整单提交）才带上它，
     * 审批/关闭/执行状态回写等局部更新不传，拦截器会自动跳过条件更新。
     */
    @Version
    private Integer version;

    /** 订单明细行，非数据库字段 */
    @TableField(exist = false)
    @Valid
    @NotEmpty(message = "采购订单至少需要一条明细")
    private List<PurchaseOrderItem> items;

    /** 供应商编码快照：保存时服务端写入；入参只读，历史单据不随主档改名 */
    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    private String supplierCode;

    /** 供应商名称快照：保存时服务端写入；入参只读 */
    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    private String supplierName;

    /** 审批人用户名：审批生效时服务端写入，撤销回草稿时清空；入参只读 */
    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    private String approvedBy;

    /** 最近一次审批生效时间：服务端写入，入参只读 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    private LocalDateTime approvedTime;

    /** 最近一次审批动作的意见（驳回必填原因；通过/撤销为空时服务端补默认文案）；入参只读 */
    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    private String auditOpinion;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getPoNo() { return poNo; }
    public void setPoNo(String poNo) { this.poNo = poNo; }

    public Long getSupplierId() { return supplierId; }
    public void setSupplierId(Long supplierId) { this.supplierId = supplierId; }

    public Long getBuyerUserId() { return buyerUserId; }
    public void setBuyerUserId(Long buyerUserId) { this.buyerUserId = buyerUserId; }

    public LocalDate getOrderDate() { return orderDate; }
    public void setOrderDate(LocalDate orderDate) { this.orderDate = orderDate; }

    public LocalDate getDeliveryDate() { return deliveryDate; }
    public void setDeliveryDate(LocalDate deliveryDate) { this.deliveryDate = deliveryDate; }

    public String getCurrency() { return currency; }
    public void setCurrency(String currency) { this.currency = currency; }

    public BigDecimal getTaxRate() { return taxRate; }
    public void setTaxRate(BigDecimal taxRate) { this.taxRate = taxRate; }

    public BigDecimal getUntaxedAmount() { return untaxedAmount; }
    public void setUntaxedAmount(BigDecimal untaxedAmount) { this.untaxedAmount = untaxedAmount; }

    public BigDecimal getTaxAmount() { return taxAmount; }
    public void setTaxAmount(BigDecimal taxAmount) { this.taxAmount = taxAmount; }

    public BigDecimal getTotalAmount() { return totalAmount; }
    public void setTotalAmount(BigDecimal totalAmount) { this.totalAmount = totalAmount; }

    public Integer getPaymentDays() { return paymentDays; }
    public void setPaymentDays(Integer paymentDays) { this.paymentDays = paymentDays; }

    public String getAuditStatus() { return auditStatus; }
    public void setAuditStatus(String auditStatus) { this.auditStatus = auditStatus; }

    public String getPoStatus() { return poStatus; }
    public void setPoStatus(String poStatus) { this.poStatus = poStatus; }

    public String getDelFlag() { return delFlag; }
    public void setDelFlag(String delFlag) { this.delFlag = delFlag; }

    public Integer getVersion() { return version; }
    public void setVersion(Integer version) { this.version = version; }

    public List<PurchaseOrderItem> getItems() { return items; }
    public void setItems(List<PurchaseOrderItem> items) { this.items = items; }

    public String getSupplierCode() { return supplierCode; }
    public void setSupplierCode(String supplierCode) { this.supplierCode = supplierCode; }

    public String getSupplierName() { return supplierName; }
    public void setSupplierName(String supplierName) { this.supplierName = supplierName; }

    public String getApprovedBy() { return approvedBy; }
    public void setApprovedBy(String approvedBy) { this.approvedBy = approvedBy; }

    public LocalDateTime getApprovedTime() { return approvedTime; }
    public void setApprovedTime(LocalDateTime approvedTime) { this.approvedTime = approvedTime; }

    public String getAuditOpinion() { return auditOpinion; }
    public void setAuditOpinion(String auditOpinion) { this.auditOpinion = auditOpinion; }

    @Override
    public String toString()
    {
        return new ToStringBuilder(this, ToStringStyle.MULTI_LINE_STYLE)
                .append("id", getId())
                .append("poNo", getPoNo())
                .append("supplierId", getSupplierId())
                .append("buyerUserId", getBuyerUserId())
                .append("orderDate", getOrderDate())
                .append("deliveryDate", getDeliveryDate())
                .append("currency", getCurrency())
                .append("taxRate", getTaxRate())
                .append("untaxedAmount", getUntaxedAmount())
                .append("taxAmount", getTaxAmount())
                .append("totalAmount", getTotalAmount())
                .append("paymentDays", getPaymentDays())
                .append("auditStatus", getAuditStatus())
                .append("poStatus", getPoStatus())
                .append("delFlag", getDelFlag())
                .append("version", getVersion())
                .append("supplierCode", getSupplierCode())
                .append("supplierName", getSupplierName())
                .append("approvedBy", getApprovedBy())
                .append("approvedTime", getApprovedTime())
                .append("auditOpinion", getAuditOpinion())
                .append("createBy", getCreateBy())
                .append("gmtCreate", getGmtCreate())
                .append("updateBy", getUpdateBy())
                .append("gmtModified", getGmtModified())
                .toString();
    }
}
