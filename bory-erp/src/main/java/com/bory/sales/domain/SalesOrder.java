package com.bory.sales.domain;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.bory.common.core.domain.BaseEntity;
import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * 销售订单主档，对应数据库表 sales_order
 * <p>
 * 客户、收货地址、发货仓库全部落快照，审核时按库存余额 FIFO 建立预占，
 * 发货过账时生成 SALES_OUT 出库单核销预占并回写发货进度。
 * 状态机：草稿 DRAFT → 已审核 APPROVED → 部分发货 PARTIAL_DELIVERED / 已完成 COMPLETED；
 * 草稿与已审核可作废 CANCELLED（已发货需先处理发货单）。
 * </p>
 *
 * @author bory
 * @date 2026-11-30
 */
@TableName("sales_order")
public class SalesOrder extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 主键ID，雪花算法生成 */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 销售订单号：编码中心 SALES_ORDER 发号 */
    private String orderNo;

    /** 订单类型：STANDARD 标准订单 */
    private String orderType;

    /** 关联客户合约ID（customer_contract.id，可空） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long contractId;

    /** 客户合约号快照 */
    private String contractNo;

    /** 客户ID（customer.id） */
    @JsonSerialize(using = ToStringSerializer.class)
    @NotNull(message = "请选择客户")
    private Long customerId;

    /** 客户编码快照 */
    private String customerCode;

    /** 客户名称快照 */
    private String customerName;

    /** 客户联系人ID（customer_contact.id） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long contactId;

    /** 联系人快照 */
    private String contactName;

    /** 联系人电话快照 */
    private String contactPhone;

    /** 收货地址ID（customer_address.id） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long shippingAddressId;

    /** 收货人快照 */
    private String receiverName;

    /** 收货电话快照 */
    private String receiverPhone;

    /** 收货地址全文快照 */
    private String shippingAddress;

    /** 发货仓库ID（site.id，usage=WAREHOUSE） */
    @JsonSerialize(using = ToStringSerializer.class)
    @NotNull(message = "发货仓库不能为空")
    private Long warehouseSiteId;

    /** 仓库名称快照 */
    private String warehouseName;

    /** 订单日期 */
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate orderDate;

    /** 要求交付日期 */
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate deliveryDate;

    /** 币种 */
    private String currency;

    /** 默认税率（百分比，13.00 表示 13%） */
    private BigDecimal taxRate;

    /** 付款条件（COD/NET30/NET60/NET90） */
    private String paymentTerm;

    /** 销售员 */
    private String salesperson;

    /** 总数量（基本单位） */
    private BigDecimal totalQty;

    /** 不含税总额 */
    private BigDecimal totalAmountExclTax;

    /** 税额合计 */
    private BigDecimal totalTaxAmount;

    /** 价税合计 */
    private BigDecimal totalAmountInclTax;

    /** 订单状态：字典 erp_so_status */
    private String orderStatus;

    /** 预占状态：字典 erp_so_reserve_status */
    private String reserveStatus;

    /** 审核人 */
    private String approvedBy;

    /** 审核时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime approvedTime;

    /** 删除标志（0存在 2删除） */
    @TableLogic
    private String delFlag;

    /** 订单明细行，非数据库字段 */
    @TableField(exist = false)
    @NotEmpty(message = "销售订单明细不能为空")
    private List<SalesOrderLine> lines;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getOrderNo() { return orderNo; }
    public void setOrderNo(String orderNo) { this.orderNo = orderNo; }

    public String getOrderType() { return orderType; }
    public void setOrderType(String orderType) { this.orderType = orderType; }

    public Long getContractId() { return contractId; }
    public void setContractId(Long contractId) { this.contractId = contractId; }

    public String getContractNo() { return contractNo; }
    public void setContractNo(String contractNo) { this.contractNo = contractNo; }

    public Long getCustomerId() { return customerId; }
    public void setCustomerId(Long customerId) { this.customerId = customerId; }

    public String getCustomerCode() { return customerCode; }
    public void setCustomerCode(String customerCode) { this.customerCode = customerCode; }

    public String getCustomerName() { return customerName; }
    public void setCustomerName(String customerName) { this.customerName = customerName; }

    public Long getContactId() { return contactId; }
    public void setContactId(Long contactId) { this.contactId = contactId; }

    public String getContactName() { return contactName; }
    public void setContactName(String contactName) { this.contactName = contactName; }

    public String getContactPhone() { return contactPhone; }
    public void setContactPhone(String contactPhone) { this.contactPhone = contactPhone; }

    public Long getShippingAddressId() { return shippingAddressId; }
    public void setShippingAddressId(Long shippingAddressId) { this.shippingAddressId = shippingAddressId; }

    public String getReceiverName() { return receiverName; }
    public void setReceiverName(String receiverName) { this.receiverName = receiverName; }

    public String getReceiverPhone() { return receiverPhone; }
    public void setReceiverPhone(String receiverPhone) { this.receiverPhone = receiverPhone; }

    public String getShippingAddress() { return shippingAddress; }
    public void setShippingAddress(String shippingAddress) { this.shippingAddress = shippingAddress; }

    public Long getWarehouseSiteId() { return warehouseSiteId; }
    public void setWarehouseSiteId(Long warehouseSiteId) { this.warehouseSiteId = warehouseSiteId; }

    public String getWarehouseName() { return warehouseName; }
    public void setWarehouseName(String warehouseName) { this.warehouseName = warehouseName; }

    public LocalDate getOrderDate() { return orderDate; }
    public void setOrderDate(LocalDate orderDate) { this.orderDate = orderDate; }

    public LocalDate getDeliveryDate() { return deliveryDate; }
    public void setDeliveryDate(LocalDate deliveryDate) { this.deliveryDate = deliveryDate; }

    public String getCurrency() { return currency; }
    public void setCurrency(String currency) { this.currency = currency; }

    public BigDecimal getTaxRate() { return taxRate; }
    public void setTaxRate(BigDecimal taxRate) { this.taxRate = taxRate; }

    public String getPaymentTerm() { return paymentTerm; }
    public void setPaymentTerm(String paymentTerm) { this.paymentTerm = paymentTerm; }

    public String getSalesperson() { return salesperson; }
    public void setSalesperson(String salesperson) { this.salesperson = salesperson; }

    public BigDecimal getTotalQty() { return totalQty; }
    public void setTotalQty(BigDecimal totalQty) { this.totalQty = totalQty; }

    public BigDecimal getTotalAmountExclTax() { return totalAmountExclTax; }
    public void setTotalAmountExclTax(BigDecimal totalAmountExclTax) { this.totalAmountExclTax = totalAmountExclTax; }

    public BigDecimal getTotalTaxAmount() { return totalTaxAmount; }
    public void setTotalTaxAmount(BigDecimal totalTaxAmount) { this.totalTaxAmount = totalTaxAmount; }

    public BigDecimal getTotalAmountInclTax() { return totalAmountInclTax; }
    public void setTotalAmountInclTax(BigDecimal totalAmountInclTax) { this.totalAmountInclTax = totalAmountInclTax; }

    public String getOrderStatus() { return orderStatus; }
    public void setOrderStatus(String orderStatus) { this.orderStatus = orderStatus; }

    public String getReserveStatus() { return reserveStatus; }
    public void setReserveStatus(String reserveStatus) { this.reserveStatus = reserveStatus; }

    public String getApprovedBy() { return approvedBy; }
    public void setApprovedBy(String approvedBy) { this.approvedBy = approvedBy; }

    public LocalDateTime getApprovedTime() { return approvedTime; }
    public void setApprovedTime(LocalDateTime approvedTime) { this.approvedTime = approvedTime; }

    public String getDelFlag() { return delFlag; }
    public void setDelFlag(String delFlag) { this.delFlag = delFlag; }

    public List<SalesOrderLine> getLines() { return lines; }
    public void setLines(List<SalesOrderLine> lines) { this.lines = lines; }
}
