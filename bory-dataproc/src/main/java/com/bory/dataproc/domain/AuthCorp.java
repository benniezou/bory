package com.bory.dataproc.domain;

import com.baomidou.mybatisplus.annotation.FieldStrategy;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import org.apache.commons.lang3.builder.ToStringBuilder;
import org.apache.commons.lang3.builder.ToStringStyle;
import com.bory.common.annotation.Excel;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.io.Serializable;
import java.util.Date;
import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * 公司信息实体类，对应数据库表 auth_corp
 * <p>
 * Link 模块层级结构的顶层实体，代表一个接入的公司/组织。
 * 每个公司下可包含多个应用(AuthInfo)，每个应用再包含多个接口定义(AuthDefinition)。
 * 注意：该类直接实现 Serializable 而非继承 BaseEntity，因为审计字段类型需要 Long 类型的 createBy/updateBy。
 * </p>
 *
 * @author bory
 * @date 2026-09-18
 */
@TableName("auth_corp")
public class AuthCorp implements Serializable
{
    private static final long serialVersionUID = 1L;

    /** 主键ID，使用雪花算法自动生成 */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    
    @JsonSerialize(using = ToStringSerializer.class)

    private Long id;

    /** 公司名称 */
    @Excel(name = "公司名称")
    @NotBlank(message = "公司名称不能为空")
    @Size(max = 100, message = "公司名称不能超过100个字符")
    private String corpName;

    /** 三方平台企业标识，用于在第三方平台中唯一标识该企业 */
    @Excel(name = "三方平台企业标识")
    @NotBlank(message = "三方平台企业标识不能为空")
    @Size(max = 100, message = "三方平台企业标识不能超过100个字符")
    private String corpId;

    /** API基础地址，调用接口时拼接的 baseURL */
    @Excel(name = "API基础地址")
    @Size(max = 255, message = "API基础地址不能超过255个字符")
    private String baseUrl;

    /** 接口类型，区分不同三方平台的接口分类 */
    @Excel(name = "接口类型")
    private String apiType;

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

    /** 创建人名称，非数据库字段，用于列表展示 */
    @TableField(exist = false)
    private String createByName;

    /** 更新人名称，非数据库字段，用于列表展示 */
    @TableField(exist = false)
    private String updateByName;

    /** 设置主键ID */
    public void setId(Long id) 
    {
        this.id = id;
    }

    /** 获取主键ID */
    public Long getId() 
    {
        return id;
    }

    /** 设置公司名称 */
    public void setCorpName(String corpName) 
    {
        this.corpName = corpName;
    }

    /** 获取公司名称 */
    public String getCorpName() 
    {
        return corpName;
    }

    /** 设置三方平台企业标识 */
    public void setCorpId(String corpId) 
    {
        this.corpId = corpId;
    }

    /** 获取三方平台企业标识 */
    public String getCorpId() 
    {
        return corpId;
    }

    /** 设置API基础地址 */
    public void setBaseUrl(String baseUrl) 
    {
        this.baseUrl = baseUrl;
    }

    /** 获取API基础地址 */
    public String getBaseUrl() 
    {
        return baseUrl;
    }

    /** 设置接口类型 */
    public void setApiType(String apiType) 
    {
        this.apiType = apiType;
    }

    /** 获取接口类型 */
    public String getApiType() 
    {
        return apiType;
    }

    /** 设置逻辑删除标记 */
    public void setDeleted(Long deleted) 
    {
        this.deleted = deleted;
    }

    /** 获取逻辑删除标记 */
    public Long getDeleted() 
    {
        return deleted;
    }

    /** 获取创建者用户ID */
    public Long getCreateBy() {
        return createBy;
    }

    /** 设置创建者用户ID */
    public void setCreateBy(Long createBy) {
        this.createBy = createBy;
    }

    /** 获取创建时间 */
    public Date getGmtCreate() {
        return gmtCreate;
    }

    /** 设置创建时间 */
    public void setGmtCreate(Date gmtCreate) {
        this.gmtCreate = gmtCreate;
    }

    /** 获取更新者用户ID */
    public Long getUpdateBy() {
        return updateBy;
    }

    /** 设置更新者用户ID */
    public void setUpdateBy(Long updateBy) {
        this.updateBy = updateBy;
    }

    /** 获取更新时间 */
    public Date getGmtModified() {
        return gmtModified;
    }

    /** 设置更新时间 */
    public void setGmtModified(Date gmtModified)
    {
        this.gmtModified = gmtModified;
    }

    /** 获取创建人名称 */
    public String getCreateByName()
    {
        return createByName;
    }

    /** 设置创建人名称 */
    public void setCreateByName(String createByName)
    {
        this.createByName = createByName;
    }

    /** 获取更新人名称 */
    public String getUpdateByName()
    {
        return updateByName;
    }

    /** 设置更新人名称 */
    public void setUpdateByName(String updateByName)
    {
        this.updateByName = updateByName;
    }

    /**
     * 生成对象的字符串表示，用于调试和日志输出
     */
    @Override
    public String toString() {
        return new ToStringBuilder(this,ToStringStyle.MULTI_LINE_STYLE)
            .append("id", getId())
            .append("corpName", getCorpName())
            .append("corpId", getCorpId())
            .append("baseUrl", getBaseUrl())
            .append("apiType", getApiType())
            .append("createBy", getCreateBy())
            .append("gmtCreate", getGmtCreate())
            .append("updateBy", getUpdateBy())
            .append("gmtModified", getGmtModified())
            .append("deleted", getDeleted())
            .toString();
    }
}
