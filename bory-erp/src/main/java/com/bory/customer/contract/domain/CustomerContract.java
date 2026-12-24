package com.bory.customer.contract.domain;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.bory.common.core.domain.BaseEntity;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import jakarta.validation.groups.Default;
import com.fasterxml.jackson.annotation.JsonFormat;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * 客户销售合约主档，对应数据库表 customer_contract
 * <p>
 * 合约生效后按行约定物料数量与价格；销售订单行通过 contract_line_id 引用合约明细，
 * 下单/改单时由 ContractQuotaValidator 实时聚合占用数量并做行锁校验，主档与明细均不存累计列。
 * </p>
 *
 * @author bory
 * @date 2026-12-01
 */
@TableName("customer_contract")
public class CustomerContract extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 修改场景：仅校验提交体必填项，其余字段沿用组级校验 */
    public interface PartialUpdate {
    }

    /** 主键ID，雪花算法生成 */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    @NotNull(message = "合约ID不能为空", groups = PartialUpdate.class)
    private Long id;

    /** 系统合约流水号（CC-YYYYMM-XXXXX，编码中心 CUSTOMER_CONTRACT 发号） */
    private String systemCode;

    /** 客户外部合同编号（可空，同一客户有效记录唯一） */
    @Size(max = 64, message = "合同编号长度不能超过 64 个字符", groups = {Default.class, PartialUpdate.class})
    private String contractNo;

    /** 客户ID（customer.id） */
    @JsonSerialize(using = ToStringSerializer.class)
    @NotNull(message = "客户不能为空", groups = Default.class)
    private Long customerId;

    /** 客户编码快照 */
    @Size(max = 64, message = "客户编码长度不能超过 64 个字符", groups = {Default.class, PartialUpdate.class})
    private String customerCode;

    /** 客户名称快照 */
    @Size(max = 128, message = "客户名称长度不能超过 128 个字符", groups = {Default.class, PartialUpdate.class})
    private String customerName;

    /** 签约销售员 */
    @Size(max = 64, message = "签约销售员长度不能超过 64 个字符", groups = {Default.class, PartialUpdate.class})
    private String salespersonName;

    /** 签约日期 */
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate signDate;

    /** 生效开始日期 */
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate validFrom;

    /** 生效截止日期 */
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate validTo;

    /** 结算币种 */
    @Size(max = 16, message = "结算币种长度不能超过 16 个字符", groups = {Default.class, PartialUpdate.class})
    private String currency;

    /** 付款条件 */
    @Size(max = 64, message = "付款条件长度不能超过 64 个字符", groups = {Default.class, PartialUpdate.class})
    private String paymentTerm;

    /** 交货与运费条款 */
    @Size(max = 128, message = "交货与运费条款长度不能超过 128 个字符", groups = {Default.class, PartialUpdate.class})
    private String deliveryTerm;

    /** 默认合同税率（百分比，13.00 = 13%） */
    @DecimalMin(value = "0", message = "合同税率不能为负数", groups = {Default.class, PartialUpdate.class})
    @DecimalMax(value = "100", message = "合同税率不能超过 100", groups = {Default.class, PartialUpdate.class})
    private BigDecimal taxRate;

    /** 合约状态：字典 erp_contract_status（DRAFT/ACTIVE/EXPIRED/TERMINATED） */
    private String contractStatus;

    /** 删除标志（0存在 2删除） */
    @TableLogic
    private String delFlag;

    /** 合约明细行（非数据库字段） */
    @TableField(exist = false)
    private List<CustomerContractLine> lines;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getSystemCode() { return systemCode; }
    public void setSystemCode(String systemCode) { this.systemCode = systemCode; }

    public String getContractNo() { return contractNo; }
    public void setContractNo(String contractNo) { this.contractNo = contractNo; }

    public Long getCustomerId() { return customerId; }
    public void setCustomerId(Long customerId) { this.customerId = customerId; }

    public String getCustomerCode() { return customerCode; }
    public void setCustomerCode(String customerCode) { this.customerCode = customerCode; }

    public String getCustomerName() { return customerName; }
    public void setCustomerName(String customerName) { this.customerName = customerName; }

    public String getSalespersonName() { return salespersonName; }
    public void setSalespersonName(String salespersonName) { this.salespersonName = salespersonName; }

    public LocalDate getSignDate() { return signDate; }
    public void setSignDate(LocalDate signDate) { this.signDate = signDate; }

    public LocalDate getValidFrom() { return validFrom; }
    public void setValidFrom(LocalDate validFrom) { this.validFrom = validFrom; }

    public LocalDate getValidTo() { return validTo; }
    public void setValidTo(LocalDate validTo) { this.validTo = validTo; }

    public String getCurrency() { return currency; }
    public void setCurrency(String currency) { this.currency = currency; }

    public String getPaymentTerm() { return paymentTerm; }
    public void setPaymentTerm(String paymentTerm) { this.paymentTerm = paymentTerm; }

    public String getDeliveryTerm() { return deliveryTerm; }
    public void setDeliveryTerm(String deliveryTerm) { this.deliveryTerm = deliveryTerm; }

    public BigDecimal getTaxRate() { return taxRate; }
    public void setTaxRate(BigDecimal taxRate) { this.taxRate = taxRate; }

    public String getContractStatus() { return contractStatus; }
    public void setContractStatus(String contractStatus) { this.contractStatus = contractStatus; }

    public String getDelFlag() { return delFlag; }
    public void setDelFlag(String delFlag) { this.delFlag = delFlag; }

    public List<CustomerContractLine> getLines() { return lines; }
    public void setLines(List<CustomerContractLine> lines) { this.lines = lines; }
}
