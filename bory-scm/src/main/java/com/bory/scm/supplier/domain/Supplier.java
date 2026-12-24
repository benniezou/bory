package com.bory.scm.supplier.domain;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.Date;
import java.util.List;

import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import com.baomidou.mybatisplus.extension.handlers.Jackson3TypeHandler;
import com.bory.common.annotation.Excel;
import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.apache.commons.lang3.builder.ToStringBuilder;
import org.apache.commons.lang3.builder.ToStringStyle;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;
import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * 供应商基本信息实体，对应数据库表 supplier
 * <p>
 * 主键是雪花 ID（库列为普通 bigint，不自增），供应商编码 supplier_code 由服务层
 * 向编码中心按 SUPPLIER 规则取号，永久唯一且不接受前端传入。
 * active_credit_code 是库端生成列（有效行信用代码唯一约束用），本实体不映射、不可写；
 * 软删除列是 is_deleted（tinyint，0 正常 / 1 删除），与全局配置的 del_flag 口径不同，
 * 因此在这里显式声明 {@link TableLogic}。
 * </p>
 *
 * @author bory
 * @date 2026-11-28
 */
@TableName(value = "supplier", autoResultMap = true)
public class Supplier implements Serializable
{
    private static final long serialVersionUID = 1L;

    /** 主键ID，雪花算法生成 */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 供应商编码：服务层按编码规则 SUPPLIER 生成，新增时忽略入参，修改时不可变更 */
    @Excel(name = "供应商编码")
    private String supplierCode;

    /** 供应商法定全称 */
    @NotBlank(message = "供应商法定全称不能为空")
    @Size(max = 200, message = "供应商法定全称长度不能超过200个字符")
    @Excel(name = "供应商全称")
    private String supplierName;

    /** 供应商简称 */
    @Size(max = 100, message = "供应商简称长度不能超过100个字符")
    @Excel(name = "供应商简称")
    private String shortName;

    /** 供应商类型：取字典 supplier_type（2/4/A-Z） */
    @Size(max = 30, message = "供应商类型长度不能超过30个字符")
    @Excel(name = "供应商类型")
    private String supplierType;

    /** 供应商等级：按系统字典维护 */
    @Size(max = 20, message = "供应商等级长度不能超过20个字符")
    @Excel(name = "供应商等级")
    private String supplierLevel;

    /** 统一社会信用代码：有效行唯一（库端 active_credit_code 生成列兜底） */
    @Size(max = 18, message = "统一社会信用代码长度不能超过18个字符")
    @Excel(name = "统一社会信用代码")
    private String creditCode;

    /** 企业登记状态：取字典 supplier_company_status（默认营业中） */
    @Size(max = 30, message = "企业登记状态长度不能超过30个字符")
    private String companyStatus;

    /** 成立日期 */
    @JsonFormat(pattern = "yyyy-MM-dd")
    @Excel(name = "成立日期", dateFormat = "yyyy-MM-dd")
    private Date establishedDate;

    /** 注册资本金额 */
    @DecimalMin(value = "0", message = "注册资本金额不能为负数")
    private BigDecimal registeredCapital;

    /** 注册资本币种 */
    @Size(max = 3, message = "注册资本币种长度不能超过3个字符")
    private String registeredCapitalCurrency;

    /** 营业执照注册地址 */
    @Size(max = 500, message = "营业执照注册地址长度不能超过500个字符")
    private String regAddress;

    /** 实际办公/经营地址 */
    @Size(max = 500, message = "实际办公地址长度不能超过500个字符")
    private String officeAddress;

    /** 官方网站 */
    @Size(max = 255, message = "官方网站长度不能超过255个字符")
    private String website;

    /** 邮政编码 */
    @Size(max = 12, message = "邮政编码长度不能超过12个字符")
    private String zipCode;

    /** 国家/地区代码：取字典 supplier_region（HKK/JPN/KOR/ROC/TWN/USA） */
    @Size(max = 3, message = "国家/地区代码长度不能超过3个字符")
    private String countryCode;

    /** 纳税人识别号 */
    @Size(max = 30, message = "纳税人识别号长度不能超过30个字符")
    private String taxpayerId;

    /** 纳税人类型：GENERAL/SMALL_SCALE/OTHER */
    @Size(max = 30, message = "纳税人类型长度不能超过30个字符")
    private String taxpayerType;

    /** 默认结算币种 */
    @Size(max = 3, message = "结算币种长度不能超过3个字符")
    @Excel(name = "结算币种")
    private String settlementCurrency;

    /** 付款条件：取字典 supplier_payment_terms */
    @Size(max = 100, message = "付款条件长度不能超过100个字符")
    private String paymentTerms;

    /** 运费支付方式：取字典 supplier_freight_pay */
    @Size(max = 10, message = "运费支付方式长度不能超过10个字符")
    private String freightPay;

    /** 运输方式：取字典 supplier_transport */
    @Size(max = 10, message = "运输方式长度不能超过10个字符")
    private String transportMode;

    /** 贸易条款，例如 EXW/FOB/CIF/DDP */
    @Size(max = 20, message = "贸易条款长度不能超过20个字符")
    private String tradeTerms;

    /**
     * 供应物料类别（JSON 数组）：库列是 MySQL json，
     * 由 MyBatis-Plus 的 Jackson3TypeHandler 负责数组与 JSON 文本互转，
     * 依赖类上的 autoResultMap = true 才能在查询结果里生效。
     */
    @TableField(typeHandler = Jackson3TypeHandler.class)
    private List<String> materialCategories;

    /** 主要产品或服务描述 */
    private String coreProductsDesc;

    /** 标准交货周期，单位：天 */
    @Min(value = 0, message = "标准交货周期不能为负数")
    private Integer deliveryLeadTime;

    /** 供应商状态：0启用，1停用 */
    @Pattern(regexp = "[01]", message = "供应商状态只能是0（启用）或1（停用）")
    @Excel(name = "状态", readConverterExp = "0=启用,1=停用")
    private String status;

    /** 备注 */
    @Size(max = 1000, message = "备注长度不能超过1000个字符")
    private String remark;

    /** 创建人用户ID */
    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    private Long createBy;

    /**
     * 创建时间：库端默认值 CURRENT_TIMESTAMP(3) 维护。
     * insert/update 都标 NEVER，避免请求体把审计时间倒填回去。
     */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @TableField(value = "create_time", insertStrategy = FieldStrategy.NEVER, updateStrategy = FieldStrategy.NEVER)
    @Excel(name = "创建时间", dateFormat = "yyyy-MM-dd HH:mm:ss")
    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    private Date gmtCreate;

    /** 修改人用户ID */
    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    private Long updateBy;

    /** 修改时间：库端 ON UPDATE CURRENT_TIMESTAMP(3) 维护 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @TableField(value = "update_time", insertStrategy = FieldStrategy.NEVER, updateStrategy = FieldStrategy.NEVER)
    private Date gmtModified;

    /** 删除标记：0正常，1已删除（库列 is_deleted） */
    @TableField("is_deleted")
    @TableLogic(value = "0", delval = "1")
    private Long deleted;

    /**
     * 乐观锁版本号：编辑保存带上则参与条件更新（版本不一致时更新 0 行），
     * 状态切换等 new Entity() 局部更新不传，拦截器自动跳过（DEF-005）
     */
    @Version
    private Integer version;

    /** 联系人列表，非数据库字段，仅详情查询时填充 */
    @TableField(exist = false)
    private List<SupplierContact> contacts;

    /** 银行账户列表，非数据库字段，仅详情查询时填充 */
    @TableField(exist = false)
    private List<SupplierBankAccount> bankAccounts;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getSupplierCode() { return supplierCode; }
    public void setSupplierCode(String supplierCode) { this.supplierCode = supplierCode; }

    public String getSupplierName() { return supplierName; }
    public void setSupplierName(String supplierName) { this.supplierName = supplierName; }

    public String getShortName() { return shortName; }
    public void setShortName(String shortName) { this.shortName = shortName; }

    public String getSupplierType() { return supplierType; }
    public void setSupplierType(String supplierType) { this.supplierType = supplierType; }

    public String getSupplierLevel() { return supplierLevel; }
    public void setSupplierLevel(String supplierLevel) { this.supplierLevel = supplierLevel; }

    public String getCreditCode() { return creditCode; }
    public void setCreditCode(String creditCode) { this.creditCode = creditCode; }

    public String getCompanyStatus() { return companyStatus; }
    public void setCompanyStatus(String companyStatus) { this.companyStatus = companyStatus; }

    public Date getEstablishedDate() { return establishedDate; }
    public void setEstablishedDate(Date establishedDate) { this.establishedDate = establishedDate; }

    public BigDecimal getRegisteredCapital() { return registeredCapital; }
    public void setRegisteredCapital(BigDecimal registeredCapital) { this.registeredCapital = registeredCapital; }

    public String getRegisteredCapitalCurrency() { return registeredCapitalCurrency; }
    public void setRegisteredCapitalCurrency(String registeredCapitalCurrency) { this.registeredCapitalCurrency = registeredCapitalCurrency; }

    public String getRegAddress() { return regAddress; }
    public void setRegAddress(String regAddress) { this.regAddress = regAddress; }

    public String getOfficeAddress() { return officeAddress; }
    public void setOfficeAddress(String officeAddress) { this.officeAddress = officeAddress; }

    public String getWebsite() { return website; }
    public void setWebsite(String website) { this.website = website; }

    public String getZipCode() { return zipCode; }
    public void setZipCode(String zipCode) { this.zipCode = zipCode; }

    public String getCountryCode() { return countryCode; }
    public void setCountryCode(String countryCode) { this.countryCode = countryCode; }

    public String getTaxpayerId() { return taxpayerId; }
    public void setTaxpayerId(String taxpayerId) { this.taxpayerId = taxpayerId; }

    public String getTaxpayerType() { return taxpayerType; }
    public void setTaxpayerType(String taxpayerType) { this.taxpayerType = taxpayerType; }

    public String getSettlementCurrency() { return settlementCurrency; }
    public void setSettlementCurrency(String settlementCurrency) { this.settlementCurrency = settlementCurrency; }

    public String getPaymentTerms() { return paymentTerms; }
    public void setPaymentTerms(String paymentTerms) { this.paymentTerms = paymentTerms; }

    public String getFreightPay() { return freightPay; }
    public void setFreightPay(String freightPay) { this.freightPay = freightPay; }

    public String getTransportMode() { return transportMode; }
    public void setTransportMode(String transportMode) { this.transportMode = transportMode; }

    public String getTradeTerms() { return tradeTerms; }
    public void setTradeTerms(String tradeTerms) { this.tradeTerms = tradeTerms; }

    public List<String> getMaterialCategories() { return materialCategories; }
    public void setMaterialCategories(List<String> materialCategories) { this.materialCategories = materialCategories; }

    public String getCoreProductsDesc() { return coreProductsDesc; }
    public void setCoreProductsDesc(String coreProductsDesc) { this.coreProductsDesc = coreProductsDesc; }

    public Integer getDeliveryLeadTime() { return deliveryLeadTime; }
    public void setDeliveryLeadTime(Integer deliveryLeadTime) { this.deliveryLeadTime = deliveryLeadTime; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }

    public Long getCreateBy() { return createBy; }
    public void setCreateBy(Long createBy) { this.createBy = createBy; }

    public Date getGmtCreate() { return gmtCreate; }
    public void setGmtCreate(Date gmtCreate) { this.gmtCreate = gmtCreate; }

    public Long getUpdateBy() { return updateBy; }
    public void setUpdateBy(Long updateBy) { this.updateBy = updateBy; }

    public Date getGmtModified() { return gmtModified; }
    public void setGmtModified(Date gmtModified) { this.gmtModified = gmtModified; }

    public Long getDeleted() { return deleted; }
    public void setDeleted(Long deleted) { this.deleted = deleted; }

    public Integer getVersion() { return version; }
    public void setVersion(Integer version) { this.version = version; }

    public List<SupplierContact> getContacts() { return contacts; }
    public void setContacts(List<SupplierContact> contacts) { this.contacts = contacts; }

    public List<SupplierBankAccount> getBankAccounts() { return bankAccounts; }
    public void setBankAccounts(List<SupplierBankAccount> bankAccounts) { this.bankAccounts = bankAccounts; }

    @Override
    public String toString()
    {
        return new ToStringBuilder(this, ToStringStyle.MULTI_LINE_STYLE)
                .append("id", getId())
                .append("supplierCode", getSupplierCode())
                .append("supplierName", getSupplierName())
                .append("shortName", getShortName())
                .append("supplierType", getSupplierType())
                .append("supplierLevel", getSupplierLevel())
                .append("creditCode", getCreditCode())
                .append("status", getStatus())
                .append("createBy", getCreateBy())
                .append("gmtCreate", getGmtCreate())
                .append("updateBy", getUpdateBy())
                .append("gmtModified", getGmtModified())
                .append("deleted", getDeleted())
                .append("version", getVersion())
                .toString();
    }
}
