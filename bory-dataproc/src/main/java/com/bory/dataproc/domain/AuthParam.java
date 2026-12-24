package com.bory.dataproc.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import org.apache.commons.lang3.builder.ToStringBuilder;
import org.apache.commons.lang3.builder.ToStringStyle;
import com.bory.common.annotation.Excel;

import java.io.Serializable;

/**
 * 接口参数实体类，对应数据库表 auth_param
 * <p>
 * 层级关系的最底层实体，每个参数归属于一个接口定义(AuthDefinition)。
 * 描述接口的请求参数信息，包括参数名、位置、类型、是否必填、默认值等。
 * 使用 @TableLogic 逻辑删除，删除接口定义时会级联删除关联的参数。
 * </p>
 *
 * @author bory
 * @date 2026-09-18
 */
@TableName("auth_param")
public class AuthParam implements Serializable
{
    private static final long serialVersionUID = 1L;

    /** 主键ID，使用雪花算法自动生成 */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    
    @JsonSerialize(using = ToStringSerializer.class)

    private Long id;

    /** 接口定义ID，关联 auth_definition.id */
    @Excel(name = "接口定义ID", readConverterExp = "关=联auth_definition.id")
    private Long apiId;

    /** 参数名称 */
    @Excel(name = "参数名称")
    @jakarta.validation.constraints.NotBlank(message = "参数名称不能为空")
    @jakarta.validation.constraints.Size(max = 100, message = "参数名称不能超过100个字符")
    private String paramName;

    /** 参数位置，如 header、query、body 等 */
    @Excel(name = "参数位置")
    @jakarta.validation.constraints.Size(max = 32, message = "参数位置不能超过32个字符")
    private String paramLocation;

    /** 参数默认值 */
    @Excel(name = "默认参数值")
    private String defaultValue = "";

    /** 参数类型，如 String、Integer、Boolean 等 */
    @Excel(name = "参数类型")
    private String paramType = "";

    /** 排序号，控制参数的展示顺序 */
    @Excel(name = "排序号")
    private Long sortOrder = 0L;

    /** 是否必填标记 */
    @Excel(name = "是否必填")
    private String required = "0";

    /** 逻辑删除标记：0-正常，1-已删除 */
    @TableLogic(value = "0", delval = "1")
    private Long deleted;

    /** 关联的接口定义信息，非数据库字段，用于详情展示 */
    @TableField(exist = false)
    private AuthDefinition definition;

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

    /** 设置接口定义ID */
    public void setApiId(Long apiId) 
    {
        this.apiId = apiId;
    }

    /** 获取接口定义ID */
    public Long getApiId() 
    {
        return apiId;
    }

    /** 设置参数名称 */
    public void setParamName(String paramName) 
    {
        this.paramName = paramName;
    }

    /** 获取参数名称 */
    public String getParamName() 
    {
        return paramName;
    }

    /** 设置参数位置 */
    public void setParamLocation(String paramLocation) 
    {
        this.paramLocation = paramLocation;
    }

    /** 获取参数位置 */
    public String getParamLocation() 
    {
        return paramLocation;
    }

    /** 设置参数默认值 */
    public void setDefaultValue(String defaultValue) 
    {
        this.defaultValue = defaultValue;
    }

    /** 获取参数默认值 */
    public String getDefaultValue() 
    {
        return defaultValue;
    }

    /** 设置参数类型 */
    public void setParamType(String paramType) 
    {
        this.paramType = paramType;
    }

    /** 获取参数类型 */
    public String getParamType() 
    {
        return paramType;
    }

    /** 设置排序号 */
    public void setSortOrder(Long sortOrder) 
    {
        this.sortOrder = sortOrder;
    }

    /** 获取排序号 */
    public Long getSortOrder() 
    {
        return sortOrder;
    }

    /** 设置是否必填 */
    public void setRequired(String required)
    {
        this.required = required;
    }

    /** 获取是否必填 */
    public String getRequired()
    {
        return required;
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

    /** 获取关联的接口定义信息 */
    public AuthDefinition getDefinition()
    {
        return definition;
    }

    /** 设置关联的接口定义信息 */
    public void setDefinition(AuthDefinition definition)
    {
        this.definition = definition;
    }

    /**
     * 生成对象的字符串表示，用于调试和日志输出
     */
    @Override
    public String toString() {
        return new ToStringBuilder(this,ToStringStyle.MULTI_LINE_STYLE)
            .append("id", getId())
            .append("apiId", getApiId())
            .append("paramName", getParamName())
            .append("paramLocation", getParamLocation())
            .append("defaultValue", getDefaultValue())
            .append("paramType", getParamType())
            .append("sortOrder", getSortOrder())
            .append("required", getRequired())
            .append("deleted", getDeleted())
            .toString();
    }
}
