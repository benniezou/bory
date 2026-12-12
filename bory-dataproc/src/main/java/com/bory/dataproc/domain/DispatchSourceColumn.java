package com.bory.dataproc.domain;

import com.fasterxml.jackson.annotation.JsonFormat;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;
import java.util.Date;

import com.baomidou.mybatisplus.annotation.*;
import com.bory.common.annotation.Excel;
import com.bory.common.core.domain.BaseEntity;
import com.bory.common.core.domain.entity.UserInfo;

/**
 * 列转换信息对象 dispatch_source_column
 *
 * @author bory
 */
@TableName("dispatch_source_column")
public class DispatchSourceColumn extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 主键ID */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @Excel(name = "列ID")
    
    @JsonSerialize(using = ToStringSerializer.class)

    private Long id;

    /** 数据源表ID */
    @Excel(name = "数据源表ID")
    @jakarta.validation.constraints.NotNull(message = "数据源表不能为空")
    private Long tableId;

    /** 源列名 */
    @Excel(name = "源列名")
    @jakarta.validation.constraints.NotBlank(message = "源列名不能为空")
    @jakarta.validation.constraints.Size(max = 128, message = "源列名不能超过128个字符")
    private String code;

    /** 列显示名称 */
    @Excel(name = "列显示名称")
    @jakarta.validation.constraints.NotBlank(message = "列显示名称不能为空")
    @jakarta.validation.constraints.Size(max = 100, message = "列显示名称不能超过100个字符")
    private String name;

    /** 源数据类型 */
    @Excel(name = "源数据类型")
    private String sourceType;

    /** 目标列名 */
    @Excel(name = "目标列名")
    private String targetColumn;

    /** 目标数据类型 */
    @Excel(name = "目标数据类型")
    private String targetType;

    /** 转换表达式 */
    private String transformExpr;

    /** 默认值 */
    private String defaultValue;

    /** 是否主键列 */
    @Excel(name = "是否主键", readConverterExp = "0=否,1=是")
    private Integer isPk;

    /** 是否必填 */
    @Excel(name = "是否必填", readConverterExp = "0=否,1=是")
    private Integer isRequired;

    /** 是否启用 */
    @Excel(name = "是否启用", readConverterExp = "0=否,1=是")
    private Integer isEnabled;

    /** 排序号 */
    private Integer sortOrder;

    /** 字段业务注释 */
    private String columnComment;

    /** 数据长度 */
    private Integer dataLength;

    /** 删除标志（0存在 2删除）；本库 dispatch_source_column 有 is_deleted NOT NULL，实体此前没有该字段 */
    @TableLogic
    private String isDeleted = "0";

    /** 创建人信息 */
    @TableField(exist = false)
    private UserInfo createUser;

    /** 更新人信息 */
    @TableField(exist = false)
    private UserInfo updateUser;

    /** 联合搜索关键字(非数据库字段，同时搜索源列名和目标列名) */
    @TableField(exist = false)
    private String keyword;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getTableId() { return tableId; }
    public void setTableId(Long tableId) { this.tableId = tableId; }
    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getSourceType() { return sourceType; }
    public void setSourceType(String sourceType) { this.sourceType = sourceType; }
    public String getTargetColumn() { return targetColumn; }
    public void setTargetColumn(String targetColumn) { this.targetColumn = targetColumn; }
    public String getTargetType() { return targetType; }
    public void setTargetType(String targetType) { this.targetType = targetType; }
    public String getTransformExpr() { return transformExpr; }
    public void setTransformExpr(String transformExpr) { this.transformExpr = transformExpr; }
    public String getDefaultValue() { return defaultValue; }
    public void setDefaultValue(String defaultValue) { this.defaultValue = defaultValue; }
    public Integer getIsPk() { return isPk; }
    public void setIsPk(Integer isPk) { this.isPk = isPk; }
    public Integer getIsRequired() { return isRequired; }
    public void setIsRequired(Integer isRequired) { this.isRequired = isRequired; }
    public Integer getIsEnabled() { return isEnabled; }
    public void setIsEnabled(Integer isEnabled) { this.isEnabled = isEnabled; }
    public Integer getSortOrder() { return sortOrder; }
    public void setSortOrder(Integer sortOrder) { this.sortOrder = sortOrder; }
    public String getColumnComment() { return columnComment; }
    public void setColumnComment(String columnComment) { this.columnComment = columnComment; }
    public Integer getDataLength() { return dataLength; }
    public void setDataLength(Integer dataLength) { this.dataLength = dataLength; }
    public UserInfo getCreateUser() { return createUser; }
    public void setCreateUser(UserInfo createUser) { this.createUser = createUser; }
    public UserInfo getUpdateUser() { return updateUser; }
    public void setUpdateUser(UserInfo updateUser) { this.updateUser = updateUser; }
    public String getKeyword() { return keyword; }
    public void setKeyword(String keyword) { this.keyword = keyword; }

}
