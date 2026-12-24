package com.bory.dataproc.domain;

import java.io.Serializable;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;
import java.util.Date;
import java.util.List;

import com.baomidou.mybatisplus.annotation.*;
import com.fasterxml.jackson.annotation.JsonFormat;
import org.apache.commons.lang3.builder.ToStringBuilder;
import org.apache.commons.lang3.builder.ToStringStyle;
import com.bory.common.annotation.Excel;
import com.bory.common.core.domain.entity.UserInfo;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * 接口定义实体类，对应数据库表 auth_definition
 * <p>
 * 层级关系：公司(AuthCorp) → 应用(AuthInfo) → 接口定义(AuthDefinition) → 接口参数(AuthParam)
 * 每个接口定义归属于一个应用，包含接口路径、请求方式等信息，并可关联多个接口参数。
 * </p>
 *
 * @author bory
 * @date 2026-09-18
 */
@TableName("auth_definition")
public class AuthDefinition implements Serializable
{
    private static final long serialVersionUID = 1L;

    /** 主键ID，使用雪花算法自动生成 */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    
    @JsonSerialize(using = ToStringSerializer.class)

    private Long id;

    /** 接口名称 */
    @Excel(name = "接口名称")
    @NotBlank(message = "接口名称不能为空")
    @Size(max = 100, message = "接口名称不能超过100个字符")
    private String apiName;

    /** 所属应用ID，关联 auth_info.id */
    @Excel(name = "所属应用ID")
    @JsonSerialize(using = ToStringSerializer.class)
    @NotNull(message = "所属应用不能为空")
    private Long appId;

    /** 接口相对路径，拼接在公司的 baseUrl 之后 */
    @Excel(name = "相对路径")
    @Size(max = 255, message = "相对路径不能超过255个字符")
    private String apiUrl;

    /** 请求方式，如 GET、POST、PUT、DELETE 等 */
    @Excel(name = "请求方式")
    @Pattern(regexp = "^(?i)(GET|POST|PUT|DELETE|PATCH)?$", message = "请求方式只支持 GET/POST/PUT/DELETE/PATCH")
    private String requestMethod;

    /** 是否启用状态 */
    @Excel(name = "是否启用")
    private String status ;

    /** 逻辑删除标记：0-正常，1-已删除 */
    @TableLogic(value = "0", delval = "1")
    private Long deleted;

    /** 创建者用户ID */
    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    private Long createBy;

    /** 创建时间：填充器写入后不可被修改接口回写（审计时间不可倒填） */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @TableField(value = "create_time", updateStrategy = FieldStrategy.NEVER)
    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    private Date gmtCreate;

    /** 更新者用户ID */
    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    private Long updateBy;

    /** 更新时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @TableField("update_time")
    private Date gmtModified;

    /** 所属应用信息，非数据库字段，用于列表展示 */
    @TableField(exist = false)
    private AuthInfo app;

    /** 创建人详细信息，非数据库字段，由 UserInfoHelper 填充 */
    @TableField(exist = false)
    private UserInfo createUser;

    /** 更新人详细信息，非数据库字段，由 UserInfoHelper 填充 */
    @TableField(exist = false)
    private UserInfo updateUser;

    /** 接口参数列表，非数据库字段，查询时通过 apiId 关联查询填充；@Valid 级联校验每个参数项 */
    @TableField(exist = false)
    private List<@jakarta.validation.Valid AuthParam> apiParamList;

    /** 设置主键ID */
    public void setId(Long id) { this.id = id; }
    /** 获取主键ID */
    public Long getId() { return id; }
    /** 设置接口名称 */
    public void setApiName(String apiName) { this.apiName = apiName; }
    /** 获取接口名称 */
    public String getApiName() { return apiName; }
    /** 设置所属应用ID */
    public void setAppId(Long appId) { this.appId = appId; }
    /** 获取所属应用ID */
    public Long getAppId() { return appId; }
    /** 设置接口相对路径 */
    public void setApiUrl(String definition) { this.apiUrl = definition; }
    /** 获取接口相对路径 */
    public String getApiUrl() { return apiUrl; }
    /** 设置请求方式 */
    public void setRequestMethod(String requestMethod) { this.requestMethod = requestMethod; }
    /** 获取请求方式 */
    public String getRequestMethod() { return requestMethod; }
    /** 获取启用状态 */
    public String getStatus() { return status; }
    /** 设置启用状态 */
    public void setStatus(String status) { this.status = status; }
    /** 设置逻辑删除标记 */
    public void setDeleted(Long deleted) { this.deleted = deleted; }
    /** 获取逻辑删除标记 */
    public Long getDeleted() { return deleted; }

    /** 获取接口参数列表 */
    public List<AuthParam> getApiParamList() { return apiParamList; }
    /** 设置接口参数列表 */
    public void setApiParamList(List<AuthParam> apiParamList) { this.apiParamList = apiParamList; }
    /** 获取所属应用信息 */
    public AuthInfo getApp() { return app; }
    /** 设置所属应用信息 */
    public void setApp(AuthInfo app) { this.app = app; }
    /** 获取创建人信息 */
    public UserInfo getCreateUser() { return createUser; }
    /** 设置创建人信息 */
    public void setCreateUser(UserInfo createUser) { this.createUser = createUser; }
    /** 获取更新人信息 */
    public UserInfo getUpdateUser() { return updateUser; }
    /** 设置更新人信息 */
    public void setUpdateUser(UserInfo updateUser) { this.updateUser = updateUser; }
    /** 获取创建者用户ID */
    public Long getCreateBy() { return createBy; }
    /** 设置创建者用户ID */
    public void setCreateBy(Long createBy) { this.createBy = createBy; }
    /** 获取创建时间 */
    public Date getGmtCreate() { return gmtCreate; }
    /** 设置创建时间 */
    public void setGmtCreate(Date gmtCreate) { this.gmtCreate = gmtCreate; }
    /** 获取更新者用户ID */
    public Long getUpdateBy() { return updateBy; }
    /** 设置更新者用户ID */
    public void setUpdateBy(Long updateBy) { this.updateBy = updateBy; }
    /** 获取更新时间 */
    public Date getGmtModified() { return gmtModified; }
    /** 设置更新时间 */
    public void setGmtModified(Date gmtModified) { this.gmtModified = gmtModified; }

    /**
     * 生成对象的字符串表示，用于调试和日志输出
     */
    @Override
    public String toString() {
        return new ToStringBuilder(this, ToStringStyle.MULTI_LINE_STYLE)
                .append("id", getId())
                .append("apiName", getApiName())
                .append("appId", getAppId())
                .append("definition", getApiUrl())
                .append("requestMethod", getRequestMethod())
                .append("status", getStatus())
                .append("createBy", getCreateBy())
                .append("gmtCreate", getGmtCreate())
                .append("updateBy", getUpdateBy())
                .append("gmtModified", getGmtModified())
                .append("deleted", getDeleted())
                .append("apiParamList", getApiParamList())
                .toString();
    }
}