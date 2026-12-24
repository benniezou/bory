package com.bory.customer.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.bory.common.core.domain.BaseEntity;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.apache.commons.lang3.builder.ToStringBuilder;
import org.apache.commons.lang3.builder.ToStringStyle;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * 客户银行账户实体，对应数据库表 customer_bank
 * <p>
 * 账号不落明文：写入时由服务层用 AES-256-GCM 加密后存 bank_account_ciphertext，
 * 同时写末四位 bank_account_last4（页面识别用）与 HMAC-SHA256 指纹 bank_account_hash。
 * 密文与指纹都标了 @JsonIgnore，出参只暴露末四位；明文入参 bankAccountNo 只写不读。
 * 删除为逻辑删除（del_flag 0/2），默认账户唯一性由生成列 uk_bank_default 兜底。
 * </p>
 *
 * @author bory
 * @date 2026-11-30
 */
@TableName("customer_bank")
public class CustomerBank extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 主键ID，雪花算法生成 */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 客户ID，关联 customer.id；修改时不允许变更归属 */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long customerId;

    /** 开户名称（必填校验在 Service 新增分支，修改时允许不传） */
    @Size(max = 200, message = "开户名称长度不能超过200个字符")
    private String accountName;

    /** 开户银行（必填校验在 Service 新增分支，修改时允许不传） */
    @Size(max = 150, message = "开户银行长度不能超过150个字符")
    private String bankName;

    /** 开户支行 */
    @Size(max = 150, message = "开户支行长度不能超过150个字符")
    private String bankBranch;

    /** 银行账号密文（AES-256-GCM，不出参） */
    @JsonIgnore
    private byte[] bankAccountCiphertext;

    /** 银行账号末四位（页面识别用） */
    private String bankAccountLast4;

    /** 银行账号 HMAC 指纹（重复校验用，不出参） */
    @JsonIgnore
    private String bankAccountHash;

    /** 银行行号/联行号 */
    @Size(max = 20, message = "银行行号长度不能超过20个字符")
    private String bankCode;

    /** SWIFT代码 */
    @Size(max = 32, message = "SWIFT代码长度不能超过32个字符")
    private String swiftCode;

    /** 账户币种 */
    @Size(max = 3, message = "账户币种长度不能超过3个字符")
    private String currency;

    /** 是否默认账户：0否，1是（同一客户仅允许一个默认账户） */
    @Pattern(regexp = "[01]", message = "是否默认账户只能是0（否）或1（是）")
    private String isDefault;

    /** 状态：0启用，1停用 */
    @Pattern(regexp = "[01]", message = "账户状态只能是0（启用）或1（停用）")
    private String status;

    /** 删除标志：0存在，2删除 */
    @TableField("del_flag")
    @TableLogic
    private String delFlag;

    /** 账号明文，仅写接口入参，不落库、不出参 */
    @TableField(exist = false)
    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
    private String bankAccountNo;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getCustomerId() { return customerId; }
    public void setCustomerId(Long customerId) { this.customerId = customerId; }

    public String getAccountName() { return accountName; }
    public void setAccountName(String accountName) { this.accountName = accountName; }

    public String getBankName() { return bankName; }
    public void setBankName(String bankName) { this.bankName = bankName; }

    public String getBankBranch() { return bankBranch; }
    public void setBankBranch(String bankBranch) { this.bankBranch = bankBranch; }

    public byte[] getBankAccountCiphertext() { return bankAccountCiphertext; }
    public void setBankAccountCiphertext(byte[] bankAccountCiphertext) { this.bankAccountCiphertext = bankAccountCiphertext; }

    public String getBankAccountLast4() { return bankAccountLast4; }
    public void setBankAccountLast4(String bankAccountLast4) { this.bankAccountLast4 = bankAccountLast4; }

    public String getBankAccountHash() { return bankAccountHash; }
    public void setBankAccountHash(String bankAccountHash) { this.bankAccountHash = bankAccountHash; }

    public String getBankCode() { return bankCode; }
    public void setBankCode(String bankCode) { this.bankCode = bankCode; }

    public String getSwiftCode() { return swiftCode; }
    public void setSwiftCode(String swiftCode) { this.swiftCode = swiftCode; }

    public String getCurrency() { return currency; }
    public void setCurrency(String currency) { this.currency = currency; }

    public String getIsDefault() { return isDefault; }
    public void setIsDefault(String isDefault) { this.isDefault = isDefault; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public String getDelFlag() { return delFlag; }
    public void setDelFlag(String delFlag) { this.delFlag = delFlag; }

    public String getBankAccountNo() { return bankAccountNo; }
    public void setBankAccountNo(String bankAccountNo) { this.bankAccountNo = bankAccountNo; }

    @Override
    public String toString()
    {
        return new ToStringBuilder(this, ToStringStyle.MULTI_LINE_STYLE)
                .append("id", getId())
                .append("customerId", getCustomerId())
                .append("accountName", getAccountName())
                .append("bankName", getBankName())
                .append("bankBranch", getBankBranch())
                .append("bankAccountLast4", getBankAccountLast4())
                .append("bankCode", getBankCode())
                .append("swiftCode", getSwiftCode())
                .append("currency", getCurrency())
                .append("isDefault", getIsDefault())
                .append("status", getStatus())
                .append("createBy", getCreateBy())
                .append("gmtCreate", getGmtCreate())
                .append("updateBy", getUpdateBy())
                .append("gmtModified", getGmtModified())
                .toString();
    }
}
