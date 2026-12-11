package com.bory.dataproc.domain;

import java.io.Serializable;
import java.util.Date;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.validation.constraints.NotBlank;
import org.apache.commons.lang3.builder.ToStringBuilder;
import org.apache.commons.lang3.builder.ToStringStyle;
import com.bory.common.annotation.Excel;
import com.bory.common.core.domain.entity.UserInfo;
import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * 看板登记实体类，对应数据库表 auth_dashboard
 * <p>
 * 记录大屏看板的编码、名称、绑定终端（IP/MAC）与首次链接地址；
 * 归属维度为 company_id + factory_id + plant_code。软删除列为 is_deleted，
 * active_flag 是库端生成列（仅用于活行唯一约束），本实体不映射、不可写。
 * </p>
 *
 * @author bory
 * @date 2026-10-02
 */
@TableName("auth_dashboard")
public class Dashboard implements Serializable
{
    private static final long serialVersionUID = 1L;

    /** 主键ID，使用雪花算法自动生成 */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 公司ID：法人主体维度 */
    @Excel(name = "公司ID")
    @JsonSerialize(using = ToStringSerializer.class)
    private Long companyId;

    /** 工厂ID：业务数据的归属维度 */
    @Excel(name = "工厂ID")
    @JsonSerialize(using = ToStringSerializer.class)
    private Long factoryId;

    /** 工厂编码：报表与对账快照，不参与关联 */
    @Excel(name = "工厂编码")
    private String plantCode;

    /** 看板编码（人工登记，服务层判重，活行唯一） */
    @NotBlank(message = "看板编码不能为空")
    @Excel(name = "看板编码")
    private String code;

    /** 看板名称 */
    @NotBlank(message = "看板名称不能为空")
    @Excel(name = "看板名称")
    private String name;

    /** 绑定终端IP（可空串，登记期后补） */
    @Excel(name = "IP地址")
    private String ipAddress;

    /** 绑定终端MAC（可空串，同上） */
    @Excel(name = "MAC地址")
    private String macAddress;

    /** 首次链接地址（大屏打开的URL） */
    @NotBlank(message = "首次链接地址不能为空")
    @Excel(name = "首次链接地址")
    private String firstLinkUrl;

    /** 状态：0-正常，1-停用 */
    @NotBlank(message = "状态不能为空")
    @Excel(name = "状态", readConverterExp = "0=正常,1=停用")
    private String status;

    /** 显示顺序 */
    @Excel(name = "显示顺序")
    private Integer sortOrder;

    /** 备注 */
    @Excel(name = "备注")
    private String remark;

    /** 创建人用户ID */
    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    private Long createBy;

    /** 创建人姓名（快照） */
    @Excel(name = "创建人")
    private String createName;

    /** 创建时间：填充器写入后不可被修改接口回写（审计时间不可倒填） */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @TableField(value = "create_time", updateStrategy = FieldStrategy.NEVER)
    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    private Date gmtCreate;

    /** 更新者用户ID */
    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    private Long updateBy;

    /** 更新人姓名（快照） */
    private String updateName;

    /** 更新时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @TableField("update_time")
    private Date gmtModified;

    /** 逻辑删除标记：0-有效，1-已删除（库列 is_deleted，tinyint） */
    @TableLogic(value = "0", delval = "1")
    @TableField("is_deleted")
    private Long deleted;

    /** 乐观锁版本号（本模块未注册 OptimisticLockerInnerInterceptor，仅作业务版本记录） */
    private Integer version;

    /** 创建人详细信息，非数据库字段 */
    @TableField(exist = false)
    private UserInfo createUser;

    /** 更新人详细信息，非数据库字段 */
    @TableField(exist = false)
    private UserInfo updateUser;

    public void setId(Long id) { this.id = id; }
    public Long getId() { return id; }

    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getCompanyId() { return companyId; }

    public void setFactoryId(Long factoryId) { this.factoryId = factoryId; }
    public Long getFactoryId() { return factoryId; }

    public void setPlantCode(String plantCode) { this.plantCode = plantCode; }
    public String getPlantCode() { return plantCode; }

    public void setCode(String code) { this.code = code; }
    public String getCode() { return code; }

    public void setName(String name) { this.name = name; }
    public String getName() { return name; }

    public void setIpAddress(String ipAddress) { this.ipAddress = ipAddress; }
    public String getIpAddress() { return ipAddress; }

    public void setMacAddress(String macAddress) { this.macAddress = macAddress; }
    public String getMacAddress() { return macAddress; }

    public void setFirstLinkUrl(String firstLinkUrl) { this.firstLinkUrl = firstLinkUrl; }
    public String getFirstLinkUrl() { return firstLinkUrl; }

    public void setStatus(String status) { this.status = status; }
    public String getStatus() { return status; }

    public void setSortOrder(Integer sortOrder) { this.sortOrder = sortOrder; }
    public Integer getSortOrder() { return sortOrder; }

    public void setRemark(String remark) { this.remark = remark; }
    public String getRemark() { return remark; }

    public void setCreateBy(Long createBy) { this.createBy = createBy; }
    public Long getCreateBy() { return createBy; }

    public void setCreateName(String createName) { this.createName = createName; }
    public String getCreateName() { return createName; }

    public void setGmtCreate(Date gmtCreate) { this.gmtCreate = gmtCreate; }
    public Date getGmtCreate() { return gmtCreate; }

    public void setUpdateBy(Long updateBy) { this.updateBy = updateBy; }
    public Long getUpdateBy() { return updateBy; }

    public void setUpdateName(String updateName) { this.updateName = updateName; }
    public String getUpdateName() { return updateName; }

    public void setGmtModified(Date gmtModified) { this.gmtModified = gmtModified; }
    public Date getGmtModified() { return gmtModified; }

    public void setDeleted(Long deleted) { this.deleted = deleted; }
    public Long getDeleted() { return deleted; }

    public void setVersion(Integer version) { this.version = version; }
    public Integer getVersion() { return version; }

    public void setCreateUser(UserInfo createUser) { this.createUser = createUser; }
    public UserInfo getCreateUser() { return createUser; }

    public void setUpdateUser(UserInfo updateUser) { this.updateUser = updateUser; }
    public UserInfo getUpdateUser() { return updateUser; }

    @Override
    public String toString() {
        return new ToStringBuilder(this, ToStringStyle.MULTI_LINE_STYLE)
                .append("id", getId())
                .append("companyId", getCompanyId())
                .append("factoryId", getFactoryId())
                .append("plantCode", getPlantCode())
                .append("code", getCode())
                .append("name", getName())
                .append("ipAddress", getIpAddress())
                .append("macAddress", getMacAddress())
                .append("firstLinkUrl", getFirstLinkUrl())
                .append("status", getStatus())
                .append("sortOrder", getSortOrder())
                .append("remark", getRemark())
                .append("createBy", getCreateBy())
                .append("createName", getCreateName())
                .append("gmtCreate", getGmtCreate())
                .append("updateBy", getUpdateBy())
                .append("updateName", getUpdateName())
                .append("gmtModified", getGmtModified())
                .append("deleted", getDeleted())
                .append("version", getVersion())
                .toString();
    }
}