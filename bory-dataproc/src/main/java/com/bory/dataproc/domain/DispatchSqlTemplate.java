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
 * SQL模板对象 dispatch_sql_template
 *
 * @author bory
 */
@TableName("dispatch_sql_template")
public class DispatchSqlTemplate extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    
    @JsonSerialize(using = ToStringSerializer.class)

    private Long id;

    @Excel(name = "模板名称")
    @NotBlank(message = "模板名称不能为空")
    @Size(max = 100, message = "模板名称不能超过100个字符")
    private String name;

    @Excel(name = "分类")
    private String category;

    @Excel(name = "数据源名称")
    private String sourceName;

    @Excel(name = "数据库名称")
    private String databaseName;

    @Excel(name = "SQL语句")
    @NotBlank(message = "SQL语句不能为空")
    @Size(max = 20000, message = "SQL语句不能超过20000个字符")
    private String sqlContent;

    @Excel(name = "模板描述")
    private String description;

    private Integer isPublic = 0;

    private Integer sortOrder = 0;

    @TableLogic
    private String isDeleted = "0";

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }
    public String getSourceName() { return sourceName; }
    public void setSourceName(String sourceName) { this.sourceName = sourceName; }
    public String getDatabaseName() { return databaseName; }
    public void setDatabaseName(String databaseName) { this.databaseName = databaseName; }
    public String getSqlContent() { return sqlContent; }
    public void setSqlContent(String sqlContent) { this.sqlContent = sqlContent; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public Integer getIsPublic() { return isPublic; }
    public void setIsPublic(Integer isPublic) { this.isPublic = isPublic; }
    public Integer getSortOrder() { return sortOrder; }
    public void setSortOrder(Integer sortOrder) { this.sortOrder = sortOrder; }
    public String getIsDeleted() { return isDeleted; }
    public void setIsDeleted(String isDeleted) { this.isDeleted = isDeleted; }

}
