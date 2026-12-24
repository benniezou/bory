package com.bory.scm.supplier.domain;

import java.io.Serializable;
import java.util.Date;

import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.apache.commons.lang3.builder.ToStringBuilder;
import org.apache.commons.lang3.builder.ToStringStyle;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * 供应商银行账户实体，对应数据库表 supplier_bank_account
 * <p>
 * 账号不落明文：写入时由服务层用 AES-256-GCM 加密后存 bank_account_ciphertext，
 * 同时写末四位 bank_account_last4（页面识别用）与 HMAC-SHA256 指纹 bank_account_hash
 * （同供应商内重复账号校验用）。密文与指纹都标了 @JsonIgnore，出参只暴露末四位。
 * 前端提交账号明文走 {@link #bankAccountNo}（只写不读）；编辑时留空表示沿用原账号。
 * 一个供应商最多一个「启用的默认结算账户」，库端用生成列 active_default_supplier_id 兜底。
 * </p>
 *
 * @author bory
 * @date 2026-11-28
 */
@TableName("supplier_bank_account")
public class SupplierBankAccount implements Serializable
{
    private static final long serialVersionUID = 1L;

    /** 主键ID，雪花算法生成 */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 供应商ID，关联 supplier.id；修改时不允许变更归属 */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long supplierId;

    /** 银行账户名称，通常为供应商对公名称 */
    @NotBlank(message = "银行账户名称不能为空")
    @Size(max = 200, message = "银行账户名称长度不能超过200个字符")
    private String accountName;

    /** 开户银行名称 */
    @NotBlank(message = "开户银行名称不能为空")
    @Size(max = 150, message = "开户银行名称长度不能超过150个字符")
    private String bankName;

    /** 开户支行 */
    @Size(max = 150, message = "开户支行长度不能超过150个字符")
    private String bankBranch;

    /** 银行账号密文（AES-256-GCM），不可通过接口读取 */
    @JsonIgnore
    private byte[] bankAccountCiphertext;

    /** 银行账号末四位，用于识别展示 */
    @Size(max = 4, message = "银行账号末四位长度不能超过4个字符")
    private String bankAccountLast4;

    /** 银行账号 HMAC-SHA256 指纹，用于重复校验，不存明文哈希 */
    @JsonIgnore
    private String bankAccountHash;

    /** 银行联行号/清算代码 */
    @Size(max = 20, message = "银行联行号长度不能超过20个字符")
    private String bankCode;

    /** 账户币种 */
    @Size(max = 3, message = "账户币种长度不能超过3个字符")
    private String currency;

    /** 是否默认结算账户：0否，1是（同一供应商仅允许一个启用的默认账户） */
    @Min(value = 0, message = "是否默认账户只能是0或1")
    @Max(value = 1, message = "是否默认账户只能是0或1")
    private Integer isDefault;

    /** 账户状态：0启用，1停用（停用的账户不能作为默认账户） */
    @Pattern(regexp = "[01]", message = "账户状态只能是0（启用）或1（停用）")
    private String accountStatus;

    /** 备注 */
    @Size(max = 500, message = "备注长度不能超过500个字符")
    private String remark;

    /** 创建人用户ID */
    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    private Long createBy;

    /** 创建人姓名快照 */
    private String createName;

    /** 创建时间：库端默认值维护，insert/update 均不接受请求体回写 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @TableField(value = "create_time", insertStrategy = FieldStrategy.NEVER, updateStrategy = FieldStrategy.NEVER)
    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    private Date gmtCreate;

    /** 修改人用户ID */
    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    private Long updateBy;

    /** 修改人姓名快照 */
    private String updateName;

    /** 修改时间：库端 ON UPDATE 维护 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @TableField(value = "update_time", insertStrategy = FieldStrategy.NEVER, updateStrategy = FieldStrategy.NEVER)
    private Date gmtModified;

    /** 删除标记：0正常，1已删除（库列 is_deleted） */
    @TableField("is_deleted")
    @TableLogic(value = "0", delval = "1")
    private Long deleted;

    /**
     * 乐观锁版本号：编辑保存带上则参与条件更新（版本不一致时更新 0 行），
     * 切换默认账户等局部更新不传，拦截器自动跳过（DEF-005）
     */
    @Version
    private Integer version;

    /**
     * 银行账号明文：仅接收前端输入，永不随响应下发（WRITE_ONLY）。
     * 新增必填；修改留空表示沿用库里的原账号。
     */
    @TableField(exist = false)
    @Size(max = 64, message = "银行账号长度不能超过64个字符")
    private String bankAccountNo;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getSupplierId() { return supplierId; }
    public void setSupplierId(Long supplierId) { this.supplierId = supplierId; }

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

    public String getCurrency() { return currency; }
    public void setCurrency(String currency) { this.currency = currency; }

    public Integer getIsDefault() { return isDefault; }
    public void setIsDefault(Integer isDefault) { this.isDefault = isDefault; }

    public String getAccountStatus() { return accountStatus; }
    public void setAccountStatus(String accountStatus) { this.accountStatus = accountStatus; }

    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }

    public Long getCreateBy() { return createBy; }
    public void setCreateBy(Long createBy) { this.createBy = createBy; }

    public String getCreateName() { return createName; }
    public void setCreateName(String createName) { this.createName = createName; }

    public Date getGmtCreate() { return gmtCreate; }
    public void setGmtCreate(Date gmtCreate) { this.gmtCreate = gmtCreate; }

    public Long getUpdateBy() { return updateBy; }
    public void setUpdateBy(Long updateBy) { this.updateBy = updateBy; }

    public String getUpdateName() { return updateName; }
    public void setUpdateName(String updateName) { this.updateName = updateName; }

    public Date getGmtModified() { return gmtModified; }
    public void setGmtModified(Date gmtModified) { this.gmtModified = gmtModified; }

    public Long getDeleted() { return deleted; }
    public void setDeleted(Long deleted) { this.deleted = deleted; }

    public Integer getVersion() { return version; }
    public void setVersion(Integer version) { this.version = version; }

    /** 明文账号只写不读：注释详见字段声明 */
    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
    public String getBankAccountNo() { return bankAccountNo; }
    public void setBankAccountNo(String bankAccountNo) { this.bankAccountNo = bankAccountNo; }

    @Override
    public String toString()
    {
        return new ToStringBuilder(this, ToStringStyle.MULTI_LINE_STYLE)
                .append("id", getId())
                .append("supplierId", getSupplierId())
                .append("accountName", getAccountName())
                .append("bankName", getBankName())
                .append("bankBranch", getBankBranch())
                .append("bankAccountLast4", getBankAccountLast4())
                .append("bankCode", getBankCode())
                .append("currency", getCurrency())
                .append("isDefault", getIsDefault())
                .append("accountStatus", getAccountStatus())
                .append("createBy", getCreateBy())
                .append("gmtCreate", getGmtCreate())
                .append("updateBy", getUpdateBy())
                .append("gmtModified", getGmtModified())
                .append("deleted", getDeleted())
                .append("version", getVersion())
                .toString();
    }
}