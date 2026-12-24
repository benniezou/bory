package com.bory.customer.domain;

import java.math.BigDecimal;
import java.util.List;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.bory.common.annotation.Excel;
import com.bory.common.core.domain.BaseEntity;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import jakarta.validation.groups.Default;
import org.apache.commons.lang3.builder.ToStringBuilder;
import org.apache.commons.lang3.builder.ToStringStyle;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * 客户主档实体，对应数据库表 customer
 * <p>
 * 主键是雪花 ID（库列为普通 bigint，不自增），客户编码 customer_code 由服务层向编码中心
 * 按 CUSTOMER 规则取号，永久唯一且不接受前端传入。
 * 归属销售员 owner_user_id 为空表示客户在公海池，此时 pool_status 归零（0 公海池）。
 * 删除是逻辑删除（del_flag：0 存在 / 2 删除），与全局配置口径一致，因此 @TableLogic 不另写取值。
 * </p>
 *
 * @author bory
 * @date 2026-11-29
 */
@TableName("customer")
public class Customer extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 部分字段更新/动作端点校验组：不要求 customerName 非空，仅拦截显式非法值 */
    public interface PartialUpdate {}

    /** 仅状态变更端点要求的必填组 */
    public interface StatusChange {}

    /** 主键ID，雪花算法生成 */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    @NotNull(message = "客户ID不能为空", groups = PartialUpdate.class)
    private Long id;

    /** 客户编码：服务层按编码规则 CUSTOMER 生成，新增时忽略入参，修改时不可变更 */
    @Excel(name = "客户编码")
    private String customerCode;

    /** 客户全称 */
    @NotBlank(message = "客户全称不能为空")
    @Pattern(regexp = "(?s).*\\S.*", message = "客户全称不能为空", groups = PartialUpdate.class)
    @Size(max = 128, message = "客户全称长度不能超过128个字符", groups = {Default.class, PartialUpdate.class})
    @Excel(name = "客户全称")
    private String customerName;

    /** 客户简称 */
    @Size(max = 64, message = "客户简称长度不能超过64个字符", groups = {Default.class, PartialUpdate.class})
    @Excel(name = "客户简称")
    private String shortName;

    /** 客户类型：取字典 erp_customer_type（1终端制造 2渠道代理 3贸易商 4科研院校） */
    @Size(max = 2, message = "客户类型长度不能超过2个字符", groups = {Default.class, PartialUpdate.class})
    @Excel(name = "客户类型")
    private String customerType;

    /** 客户分级：取字典 erp_customer_level（A核心 B重点 C普通 D潜在） */
    @Size(max = 1, message = "客户分级长度不能超过1个字符", groups = {Default.class, PartialUpdate.class})
    @Excel(name = "客户分级")
    private String customerLevel;

    /** 所属行业 */
    @Size(max = 64, message = "所属行业长度不能超过64个字符", groups = {Default.class, PartialUpdate.class})
    @Excel(name = "所属行业")
    private String industry;

    /** 统一社会信用代码 */
    @Size(max = 64, message = "统一社会信用代码长度不能超过64个字符", groups = {Default.class, PartialUpdate.class})
    @Excel(name = "统一社会信用代码")
    private String creditCode;

    /** 开票抬头 */
    @Size(max = 160, message = "开票抬头长度不能超过160个字符", groups = {Default.class, PartialUpdate.class})
    @Excel(name = "开票抬头")
    private String invoiceTitle;

    /** 默认税率(%) */
    @DecimalMin(value = "0", message = "默认税率不能为负数", groups = {Default.class, PartialUpdate.class})
    @DecimalMax(value = "100", message = "默认税率不能超过100", groups = {Default.class, PartialUpdate.class})
    @Excel(name = "默认税率(%)")
    private BigDecimal taxRate;

    /** 授信额度 */
    @DecimalMin(value = "0", message = "授信额度不能为负数", groups = {Default.class, PartialUpdate.class})
    @Excel(name = "授信额度")
    private BigDecimal creditLimit;

    /** 付款条件/账期：取字典 erp_customer_payment_term（COD/NET30/NET60/NET90） */
    @Size(max = 16, message = "付款条件长度不能超过16个字符", groups = {Default.class, PartialUpdate.class})
    @Excel(name = "付款条件")
    private String paymentTerm;

    /** 默认交易币种 */
    @Size(max = 16, message = "交易币种长度不能超过16个字符", groups = {Default.class, PartialUpdate.class})
    @Excel(name = "交易币种")
    private String currency;

    /** 默认发货地点ID（site.id，用途 WAREHOUSE） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long defaultWarehouseSiteId;

    /** 客商同体：0否，1是 */
    @Pattern(regexp = "[01]", message = "客商同体只能是0（否）或1（是）", groups = {Default.class, PartialUpdate.class})
    private String isAlsoSupplier;

    /** 关联供应商ID（supplier.id，客商同体时填写） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long linkedSupplierId;

    /** 归属销售员ID（为空表示在公海池） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long ownerUserId;

    /** 归属状态：取字典 erp_customer_pool（0公海池 1私海跟进中 2已成交） */
    @Pattern(regexp = "[012]", message = "归属状态只能是0（公海池）、1（私海跟进中）或2（已成交）", groups = {Default.class, PartialUpdate.class})
    @Excel(name = "归属状态", readConverterExp = "0=公海池,1=私海跟进中,2=已成交")
    private String poolStatus;

    /** 客户状态：0正常，1冻结，2流失 */
    @Pattern(regexp = "[012]", message = "客户状态只能是0（正常）、1（冻结）或2（流失）", groups = {Default.class, PartialUpdate.class})
    @NotBlank(message = "客户状态不能为空", groups = StatusChange.class)
    @Excel(name = "状态", readConverterExp = "0=正常,1=冻结,2=流失")
    private String status;

    /** 删除标志：0存在，2删除（库列 del_flag，取值域走全局 logic-delete-value） */
    @TableField("del_flag")
    @TableLogic
    private String delFlag;

    /** 归属销售员姓名，非数据库字段，列表/详情查询时由服务层填充 */
    @TableField(exist = false)
    private String ownerUserName;

    /** 联系人列表，非数据库字段，仅详情查询时填充 */
    @TableField(exist = false)
    private List<CustomerContact> contacts;

    /** 地址列表，非数据库字段，仅详情查询时填充 */
    @TableField(exist = false)
    private List<CustomerAddress> addresses;

    /** 银行账户列表，非数据库字段，仅详情查询时填充（账号只出末四位） */
    @TableField(exist = false)
    private List<CustomerBank> banks;

    /** 负责人履历，非数据库字段，仅详情查询时填充 */
    @TableField(exist = false)
    private List<CustomerOwner> owners;

    /** 标签列表，非数据库字段，列表/详情查询时填充 */
    @TableField(exist = false)
    private List<CustomerTag> tags;

    /** 外部系统映射，非数据库字段，仅详情查询时填充 */
    @TableField(exist = false)
    private List<CustomerExternalRef> externalRefs;

    /** 主要联系人姓名，非数据库字段，列表查询时填充 */
    @TableField(exist = false)
    private String defaultContactName;

    /** 主要联系人手机号，非数据库字段，列表查询时填充（掩码） */
    @TableField(exist = false)
    private String defaultContactMobile;

    /** 操作原因，非数据库字段：移交/停用/删除时由前端填写并写入审计日志 */
    @TableField(exist = false)
    private String changeReason;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getCustomerCode() { return customerCode; }
    public void setCustomerCode(String customerCode) { this.customerCode = customerCode; }

    public String getCustomerName() { return customerName; }
    public void setCustomerName(String customerName) { this.customerName = customerName; }

    public String getShortName() { return shortName; }
    public void setShortName(String shortName) { this.shortName = shortName; }

    public String getCustomerType() { return customerType; }
    public void setCustomerType(String customerType) { this.customerType = customerType; }

    public String getCustomerLevel() { return customerLevel; }
    public void setCustomerLevel(String customerLevel) { this.customerLevel = customerLevel; }

    public String getIndustry() { return industry; }
    public void setIndustry(String industry) { this.industry = industry; }

    public String getCreditCode() { return creditCode; }
    public void setCreditCode(String creditCode) { this.creditCode = creditCode; }

    public BigDecimal getCreditLimit() { return creditLimit; }
    public void setCreditLimit(BigDecimal creditLimit) { this.creditLimit = creditLimit; }

    public String getInvoiceTitle() { return invoiceTitle; }
    public void setInvoiceTitle(String invoiceTitle) { this.invoiceTitle = invoiceTitle; }

    public BigDecimal getTaxRate() { return taxRate; }
    public void setTaxRate(BigDecimal taxRate) { this.taxRate = taxRate; }

    public String getPaymentTerm() { return paymentTerm; }
    public void setPaymentTerm(String paymentTerm) { this.paymentTerm = paymentTerm; }

    public Long getDefaultWarehouseSiteId() { return defaultWarehouseSiteId; }
    public void setDefaultWarehouseSiteId(Long defaultWarehouseSiteId) { this.defaultWarehouseSiteId = defaultWarehouseSiteId; }

    public String getIsAlsoSupplier() { return isAlsoSupplier; }
    public void setIsAlsoSupplier(String isAlsoSupplier) { this.isAlsoSupplier = isAlsoSupplier; }

    public Long getLinkedSupplierId() { return linkedSupplierId; }
    public void setLinkedSupplierId(Long linkedSupplierId) { this.linkedSupplierId = linkedSupplierId; }

    public String getCurrency() { return currency; }
    public void setCurrency(String currency) { this.currency = currency; }

    public Long getOwnerUserId() { return ownerUserId; }
    public void setOwnerUserId(Long ownerUserId) { this.ownerUserId = ownerUserId; }

    public String getPoolStatus() { return poolStatus; }
    public void setPoolStatus(String poolStatus) { this.poolStatus = poolStatus; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public String getDelFlag() { return delFlag; }
    public void setDelFlag(String delFlag) { this.delFlag = delFlag; }

    public String getOwnerUserName() { return ownerUserName; }
    public void setOwnerUserName(String ownerUserName) { this.ownerUserName = ownerUserName; }

    public List<CustomerContact> getContacts() { return contacts; }
    public void setContacts(List<CustomerContact> contacts) { this.contacts = contacts; }

    public List<CustomerAddress> getAddresses() { return addresses; }
    public void setAddresses(List<CustomerAddress> addresses) { this.addresses = addresses; }

    public List<CustomerBank> getBanks() { return banks; }
    public void setBanks(List<CustomerBank> banks) { this.banks = banks; }

    public List<CustomerOwner> getOwners() { return owners; }
    public void setOwners(List<CustomerOwner> owners) { this.owners = owners; }

    public List<CustomerTag> getTags() { return tags; }
    public void setTags(List<CustomerTag> tags) { this.tags = tags; }

    public List<CustomerExternalRef> getExternalRefs() { return externalRefs; }
    public void setExternalRefs(List<CustomerExternalRef> externalRefs) { this.externalRefs = externalRefs; }

    public String getDefaultContactName() { return defaultContactName; }
    public void setDefaultContactName(String defaultContactName) { this.defaultContactName = defaultContactName; }

    public String getDefaultContactMobile() { return defaultContactMobile; }
    public void setDefaultContactMobile(String defaultContactMobile) { this.defaultContactMobile = defaultContactMobile; }

    public String getChangeReason() { return changeReason; }
    public void setChangeReason(String changeReason) { this.changeReason = changeReason; }

    @Override
    public String toString()
    {
        return new ToStringBuilder(this, ToStringStyle.MULTI_LINE_STYLE)
                .append("id", getId())
                .append("customerCode", getCustomerCode())
                .append("customerName", getCustomerName())
                .append("shortName", getShortName())
                .append("customerType", getCustomerType())
                .append("customerLevel", getCustomerLevel())
                .append("industry", getIndustry())
                .append("creditCode", getCreditCode())
                .append("invoiceTitle", getInvoiceTitle())
                .append("taxRate", getTaxRate())
                .append("creditLimit", getCreditLimit())
                .append("paymentTerm", getPaymentTerm())
                .append("currency", getCurrency())
                .append("defaultWarehouseSiteId", getDefaultWarehouseSiteId())
                .append("isAlsoSupplier", getIsAlsoSupplier())
                .append("linkedSupplierId", getLinkedSupplierId())
                .append("ownerUserId", getOwnerUserId())
                .append("poolStatus", getPoolStatus())
                .append("status", getStatus())
                .append("delFlag", getDelFlag())
                .append("createBy", getCreateBy())
                .append("gmtCreate", getGmtCreate())
                .append("updateBy", getUpdateBy())
                .append("gmtModified", getGmtModified())
                .toString();
    }
}
