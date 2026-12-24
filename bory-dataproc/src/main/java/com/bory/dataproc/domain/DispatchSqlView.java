package com.bory.dataproc.domain;

import com.fasterxml.jackson.annotation.JsonFormat;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;
import java.util.Date;

import com.baomidou.mybatisplus.annotation.*;
import com.bory.common.annotation.Excel;
import com.bory.common.core.domain.BaseEntity;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * SQL视图对象 dispatch_sql_view
 *
 * @author bory
 */
@TableName("dispatch_sql_view")
public class DispatchSqlView extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 视图ID(雪花ID) */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    
    @JsonSerialize(using = ToStringSerializer.class)

    private Long id;

    /** 视图名称 */
    @Excel(name = "视图名称")
    @NotBlank(message = "视图名称不能为空")
    @Size(max = 100, message = "视图名称不能超过100个字符")
    private String name;

    /** 所属分组ID */
    private Long groupId;

    /** 数据源(master/slave/erp) */
    @Excel(name = "数据源")
    @Size(max = 64, message = "数据源名称不能超过64个字符")
    private String sourceName;

    /** 数据库名 */
    @Excel(name = "数据库名")
    private String databaseName;

    /** SQL语句(支持#{param}占位符) */
    private String sqlContent;

    /** 参数配置JSON */
    private String paramConfig;

    /** 描述 */
    private String description;

    /** 是否公开(0否 1是) */
    private Integer isPublic;

    /** 排序号 */
    private Integer sortOrder;

    /** 删除标志（0存在 2删除） */
    @TableLogic
    private String isDeleted = "0";

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public Long getGroupId() { return groupId; }
    public void setGroupId(Long groupId) { this.groupId = groupId; }
    public String getSourceName() { return sourceName; }
    public void setSourceName(String sourceName) { this.sourceName = sourceName; }
    public String getDatabaseName() { return databaseName; }
    public void setDatabaseName(String databaseName) { this.databaseName = databaseName; }
    public String getSqlContent() { return sqlContent; }
    public void setSqlContent(String sqlContent) { this.sqlContent = sqlContent; }
    public String getParamConfig() { return paramConfig; }
    public void setParamConfig(String paramConfig) { this.paramConfig = paramConfig; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public Integer getIsPublic() { return isPublic; }
    public void setIsPublic(Integer isPublic) { this.isPublic = isPublic; }
    public Integer getSortOrder() { return sortOrder; }
    public void setSortOrder(Integer sortOrder) { this.sortOrder = sortOrder; }
    public String getIsDeleted() { return isDeleted; }
    public void setIsDeleted(String isDeleted) { this.isDeleted = isDeleted; }

}
