package com.bory.dataproc.domain;


import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

import com.baomidou.mybatisplus.annotation.*;
import com.bory.common.annotation.Excel;
import com.bory.common.core.domain.BaseEntity;

import java.util.List;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 数据标准-查询表对象 dispatch_data_standard（三级树第二级）
 *
 * <p>每个标准项关联一个数据源(dispatch_source)，其下挂载需要同步管理的数据库表(dispatch_source_table)。
 * 前端左侧树：数据管理(虚拟根) → 标准项(本表) → 数据库表(dispatch_source_table)。</p>
 *
 * @author bory
 */
@TableName("dispatch_data_standard")
public class DispatchStandard extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 主键ID */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @Excel(name = "ID")
    
    @JsonSerialize(using = ToStringSerializer.class)

    private Long id;

    /** 标准项名称（树节点显示文本） */
    @Excel(name = "标准项名称")
    @NotBlank(message = "标准项名称不能为空")
    @Size(max = 100, message = "标准项名称不能超过100个字符")
    private String name;

    /** 关联数据源ID(dispatch_source.id) */
    @Excel(name = "数据源ID")
    @JsonSerialize(using = ToStringSerializer.class)
    private Long sourceId;

    /** 数据源类型(MYSQL/ORACLE/SQLSERVER) */
    @Excel(name = "数据源类型")
    private String sourceType;

    /** 数据库/模式名 */
    @Excel(name = "数据库")
    private String dbSchema;

    /** 状态(0正常 1停用) */
    @Excel(name = "状态", readConverterExp = "0=正常,1=停用")
    private String status;

    /** 排序号 */
    private Integer sortOrder;

    /** 删除标志（0存在 2删除） */
    @TableLogic
    private String isDeleted = "0";

    // ========== 非数据库字段 ==========

    /** 数据源名称（关联查询填充） */
    @TableField(exist = false)
    private String sourceName;

    /** 数据源编码（关联查询填充） */
    @TableField(exist = false)
    private String sourceCode;

    /** 下属表列表（树展开时填充） */
    @TableField(exist = false)
    private List<DispatchSourceTable> tables;

    // ========== getter/setter ==========

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public Long getSourceId() { return sourceId; }
    public void setSourceId(Long sourceId) { this.sourceId = sourceId; }
    public String getSourceType() { return sourceType; }
    public void setSourceType(String sourceType) { this.sourceType = sourceType; }
    public String getDbSchema() { return dbSchema; }
    public void setDbSchema(String dbSchema) { this.dbSchema = dbSchema; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public Integer getSortOrder() { return sortOrder; }
    public void setSortOrder(Integer sortOrder) { this.sortOrder = sortOrder; }
    public String getIsDeleted() { return isDeleted; }
    public void setIsDeleted(String isDeleted) { this.isDeleted = isDeleted; }
    public String getSourceName() { return sourceName; }
    public void setSourceName(String sourceName) { this.sourceName = sourceName; }
    public String getSourceCode() { return sourceCode; }
    public void setSourceCode(String sourceCode) { this.sourceCode = sourceCode; }
    public List<DispatchSourceTable> getTables() { return tables; }
    public void setTables(List<DispatchSourceTable> tables) { this.tables = tables; }

}
