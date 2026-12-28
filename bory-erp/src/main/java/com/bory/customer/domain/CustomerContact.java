package com.bory.customer.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.bory.common.core.domain.BaseEntity;
import jakarta.validation.constraints.Email;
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
 * 客户联系人实体，对应数据库表 customer_contact
 * <p>
 * 一个客户最多一个「首要联系人」：服务层写入前把同客户其他联系人 is_default 降级为 0，
 * 库端由生成列 uk_contact_default 兜底（软删后自动释放唯一键）。
 * 删除为逻辑删除（del_flag 0/2）；列名 position 是 MySQL 关键字，映射时加反引号。
 * </p>
 *
 * @author bory
 * @date 2026-11-29
 */
@TableName("customer_contact")
public class CustomerContact extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 部分字段更新校验组：不要求未提交的必填字段非空，仅拦截显式非法值 */
    public interface PartialUpdate {}

    /** 主键ID，雪花算法生成 */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    @NotNull(message = "联系人ID不能为空", groups = PartialUpdate.class)
    private Long id;

    /** 客户ID，关联 customer.id；修改时不允许变更归属 */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long customerId;

    /** 联系人姓名 */
    @NotBlank(message = "联系人姓名不能为空")
    @Pattern(regexp = "(?s).*\\S.*", message = "联系人姓名不能为空", groups = PartialUpdate.class)
    @Size(max = 64, message = "联系人姓名长度不能超过64个字符", groups = {Default.class, PartialUpdate.class})
    private String contactName;

    /** 性别 */
    @Size(max = 8, message = "性别长度不能超过8个字符", groups = {Default.class, PartialUpdate.class})
    private String gender;

    /** 角色定位：取字典 erp_contact_role（1关键决策人 2采购经办 3技术研发 4财务收货） */
    @Size(max = 1, message = "角色定位长度不能超过1个字符", groups = {Default.class, PartialUpdate.class})
    private String roleType;

    /** 职位 */
    @TableField("`position`")
    @Size(max = 64, message = "职位长度不能超过64个字符", groups = {Default.class, PartialUpdate.class})
    private String position;

    /** 部门 */
    @Size(max = 64, message = "部门长度不能超过64个字符", groups = {Default.class, PartialUpdate.class})
    private String department;

    /** 手机号/座机 */
    @NotBlank(message = "手机号/座机不能为空")
    @Pattern(regexp = "(?s).*\\S.*", message = "手机号/座机不能为空", groups = PartialUpdate.class)
    @Size(max = 32, message = "手机号/座机长度不能超过32个字符", groups = {Default.class, PartialUpdate.class})
    private String mobile;

    /** 微信号 */
    @Size(max = 64, message = "微信号长度不能超过64个字符", groups = {Default.class, PartialUpdate.class})
    private String wechat;

    /** 邮箱 */
    @Email(message = "邮箱格式不正确", groups = {Default.class, PartialUpdate.class})
    @Size(max = 128, message = "邮箱长度不能超过128个字符", groups = {Default.class, PartialUpdate.class})
    private String email;

    /** 是否首要联系人：0否，1是（同一客户仅允许一个首要联系人） */
    @Pattern(regexp = "[01]", message = "是否首要联系人只能是0（否）或1（是）", groups = {Default.class, PartialUpdate.class})
    private String isDefault;

    /** 状态：0启用，1停用 */
    @Pattern(regexp = "[01]", message = "联系人状态只能是0（启用）或1（停用）", groups = {Default.class, PartialUpdate.class})
    private String status;

    /** 删除标志：0存在，2删除 */
    @TableField("del_flag")
    @TableLogic
    private String delFlag;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getCustomerId() { return customerId; }
    public void setCustomerId(Long customerId) { this.customerId = customerId; }

    public String getContactName() { return contactName; }
    public void setContactName(String contactName) { this.contactName = contactName; }

    public String getRoleType() { return roleType; }
    public void setRoleType(String roleType) { this.roleType = roleType; }

    public String getGender() { return gender; }
    public void setGender(String gender) { this.gender = gender; }

    public String getPosition() { return position; }
    public void setPosition(String position) { this.position = position; }

    public String getDepartment() { return department; }
    public void setDepartment(String department) { this.department = department; }

    public String getMobile() { return mobile; }
    public void setMobile(String mobile) { this.mobile = mobile; }

    public String getWechat() { return wechat; }
    public void setWechat(String wechat) { this.wechat = wechat; }

    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }

    public String getIsDefault() { return isDefault; }
    public void setIsDefault(String isDefault) { this.isDefault = isDefault; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public String getDelFlag() { return delFlag; }
    public void setDelFlag(String delFlag) { this.delFlag = delFlag; }

    @Override
    public String toString()
    {
        return new ToStringBuilder(this, ToStringStyle.MULTI_LINE_STYLE)
                .append("id", getId())
                .append("customerId", getCustomerId())
                .append("contactName", getContactName())
                .append("gender", getGender())
                .append("roleType", getRoleType())
                .append("position", getPosition())
                .append("department", getDepartment())
                .append("mobile", getMobile())
                .append("wechat", getWechat())
                .append("email", getEmail())
                .append("isDefault", getIsDefault())
                .append("status", getStatus())
                .append("createBy", getCreateBy())
                .append("gmtCreate", getGmtCreate())
                .append("updateBy", getUpdateBy())
                .append("gmtModified", getGmtModified())
                .toString();
    }
}
