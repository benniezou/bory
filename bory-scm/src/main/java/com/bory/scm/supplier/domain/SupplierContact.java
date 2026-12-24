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
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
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
 * 供应商联系人实体，对应数据库表 supplier_contact
 * <p>
 * 一个供应商最多一个「启用的主要联系人」：库端用生成列 active_primary_supplier_id
 * （is_deleted = 0 且 contact_status = '0' 且 is_primary = 1 时取 supplier_id）建唯一索引兜底，
 * 服务层在写入前先把同供应商的其他主要联系人降级，避免直接撞唯一索引。
 * 生成列不映射、不可写；软删除列是 is_deleted（0 正常 / 1 删除），此处显式声明。
 * </p>
 *
 * @author bory
 * @date 2026-11-28
 */
@TableName("supplier_contact")
public class SupplierContact implements Serializable
{
    private static final long serialVersionUID = 1L;

    /** 主键ID，雪花算法生成 */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 供应商ID，关联 supplier.id；修改时不允许变更归属 */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long supplierId;

    /** 联系人姓名 */
    @NotBlank(message = "联系人姓名不能为空")
    @Size(max = 80, message = "联系人姓名长度不能超过80个字符")
    private String contactName;

    /** 职务 */
    @Size(max = 80, message = "联系人职务长度不能超过80个字符")
    private String contactPosition;

    /** 联系人角色：PURCHASE/QUALITY/FINANCE/SALES/GENERAL/OTHER */
    @Size(max = 30, message = "联系人角色长度不能超过30个字符")
    private String contactRole;

    /** 所属部门 */
    @Size(max = 100, message = "所属部门长度不能超过100个字符")
    private String departmentName;

    /** 联系电话 */
    @Size(max = 30, message = "联系电话长度不能超过30个字符")
    private String phone;

    /** 手机号码 */
    @Size(max = 30, message = "手机号码长度不能超过30个字符")
    private String mobile;

    /** 电子邮箱 */
    @Email(message = "电子邮箱格式不正确")
    @Size(max = 120, message = "电子邮箱长度不能超过120个字符")
    private String email;

    /** 传真 */
    @Size(max = 30, message = "传真长度不能超过30个字符")
    private String fax;

    /** 是否主要联系人：0否，1是（同一供应商仅允许一个启用的主要联系人） */
    @Min(value = 0, message = "是否主要联系人只能是0或1")
    @Max(value = 1, message = "是否主要联系人只能是0或1")
    private Integer isPrimary;

    /** 联系人状态：0启用，1停用（停用的联系人不能作为主要联系人） */
    @Pattern(regexp = "[01]", message = "联系人状态只能是0（启用）或1（停用）")
    private String contactStatus;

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
     * 切换主要联系人等局部更新不传，拦截器自动跳过（DEF-005）
     */
    @Version
    private Integer version;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getSupplierId() { return supplierId; }
    public void setSupplierId(Long supplierId) { this.supplierId = supplierId; }

    public String getContactName() { return contactName; }
    public void setContactName(String contactName) { this.contactName = contactName; }

    public String getContactPosition() { return contactPosition; }
    public void setContactPosition(String contactPosition) { this.contactPosition = contactPosition; }

    public String getContactRole() { return contactRole; }
    public void setContactRole(String contactRole) { this.contactRole = contactRole; }

    public String getDepartmentName() { return departmentName; }
    public void setDepartmentName(String departmentName) { this.departmentName = departmentName; }

    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }

    public String getMobile() { return mobile; }
    public void setMobile(String mobile) { this.mobile = mobile; }

    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }

    public String getFax() { return fax; }
    public void setFax(String fax) { this.fax = fax; }

    public Integer getIsPrimary() { return isPrimary; }
    public void setIsPrimary(Integer isPrimary) { this.isPrimary = isPrimary; }

    public String getContactStatus() { return contactStatus; }
    public void setContactStatus(String contactStatus) { this.contactStatus = contactStatus; }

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

    @Override
    public String toString()
    {
        return new ToStringBuilder(this, ToStringStyle.MULTI_LINE_STYLE)
                .append("id", getId())
                .append("supplierId", getSupplierId())
                .append("contactName", getContactName())
                .append("contactPosition", getContactPosition())
                .append("contactRole", getContactRole())
                .append("isPrimary", getIsPrimary())
                .append("contactStatus", getContactStatus())
                .append("createBy", getCreateBy())
                .append("gmtCreate", getGmtCreate())
                .append("updateBy", getUpdateBy())
                .append("gmtModified", getGmtModified())
                .append("deleted", getDeleted())
                .append("version", getVersion())
                .toString();
    }
}