package com.bory.dataproc.domain;

import com.fasterxml.jackson.annotation.JsonFormat;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

import com.baomidou.mybatisplus.annotation.*;
import com.bory.common.annotation.Excel;
import com.bory.common.core.domain.BaseEntity;
import com.bory.common.core.domain.entity.UserInfo;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.List;
import java.util.Date;

/**
 * 数据源表登记对象 dispatch_source_table
 *
 * @author bory
 */
@TableName("dispatch_source_table")
public class DispatchSourceTable extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 主键ID */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @Excel(name = "表ID")
    
    @JsonSerialize(using = ToStringSerializer.class)

    private Long id;

    /** 数据源ID */
    @Excel(name = "数据源ID")
    @NotNull(message = "数据源不能为空")
    private Long sourceId;

    /** 目标数据源ID */
    @Excel(name = "目标数据源ID")
    private Long targetSourceId;

    /** 模块 */
    @Excel(name = "模块")
    @NotBlank(message = "模块编码不能为空")
    @Size(max = 64, message = "模块编码不能超过64个字符")
    private String code;

    /** 表显示名称 */
    @Excel(name = "表显示名称")
    @NotBlank(message = "表显示名称不能为空")
    @Size(max = 100, message = "表显示名称不能超过100个字符")
    private String name;

    /** 目标表名 */
    @Excel(name = "目标表名")
    @Size(max = 128, message = "目标表名不能超过128个字符")
    private String targetTable;

    /** 是否启用同步 */
    @Excel(name = "是否启用同步", readConverterExp = "0=否,1=是")
    private Integer syncEnabled;

    /** 同步方向 */
    @Excel(name = "同步方向", readConverterExp = "I=导入,O=导出,B=双向")
    @Pattern(regexp = "^(?i)(I|O|B)?$", message = "同步方向只支持 I(导入)/O(导出)/B(双向)")
    private String syncDirection;

    /** 过滤条件 */
    private String whereCondition;

    /** 最后同步时间（只同步该时间之前的数据） */
    @Excel(name = "最后同步时间", width = 30, dateFormat = "yyyy-MM-dd HH:mm:ss")
    private Date lastSyncTime;

    /** 遗留字段：旧五级树数据组ID（di_data_group 已废弃删除，列保留但不再使用） */
    private Long groupId;

    /** 数据标准项ID（三级树第二级 dispatch_data_standard.id） */
    private Long stdId;

    /** 源数据库/服务名(五级树第3级) */
    private String sourceDatabase;

    /** 表级同步周期cron(建单时自动带出) */
    private String syncCron;

    /** 主键列名 */
    private String pkColumn;

    /** 表注释 */
    private String tableComment;

    /** 删除标志（0存在 2删除） */
    @TableLogic
    private String isDeleted = "0";

    /** 创建人信息 */
    @TableField(exist = false)
    private UserInfo createUser;

    /** 更新人信息 */
    @TableField(exist = false)
    private UserInfo updateUser;

    /** 数据源名称(非数据库字段) */
    @TableField(exist = false)
    private String sourceName;

    /** 联合搜索关键字(非数据库字段，同时搜索源表名和目标表名) */
    @TableField(exist = false)
    private String keyword;

    /** 列转换信息列表(非数据库字段) */
    @TableField(exist = false)
    private List<DispatchSourceColumn> columns;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getSourceId() { return sourceId; }
    public void setSourceId(Long sourceId) { this.sourceId = sourceId; }
    public Long getTargetSourceId() { return targetSourceId; }
    public void setTargetSourceId(Long targetSourceId) { this.targetSourceId = targetSourceId; }
    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getTargetTable() { return targetTable; }
    public void setTargetTable(String targetTable) { this.targetTable = targetTable; }
    public Integer getSyncEnabled() { return syncEnabled; }
    public void setSyncEnabled(Integer syncEnabled) { this.syncEnabled = syncEnabled; }
    public String getSyncDirection() { return syncDirection; }
    public void setSyncDirection(String syncDirection) { this.syncDirection = syncDirection; }
    public String getWhereCondition() { return whereCondition; }
    public void setWhereCondition(String whereCondition) { this.whereCondition = whereCondition; }
    public Date getLastSyncTime() { return lastSyncTime; }
    public void setLastSyncTime(Date lastSyncTime) { this.lastSyncTime = lastSyncTime; }
    public Long getGroupId() { return groupId; }
    public void setGroupId(Long groupId) { this.groupId = groupId; }
    public Long getStdId() { return stdId; }
    public void setStdId(Long stdId) { this.stdId = stdId; }
    public String getSourceDatabase() { return sourceDatabase; }
    public void setSourceDatabase(String sourceDatabase) { this.sourceDatabase = sourceDatabase; }
    public String getSyncCron() { return syncCron; }
    public void setSyncCron(String syncCron) { this.syncCron = syncCron; }
    public String getPkColumn() { return pkColumn; }
    public void setPkColumn(String pkColumn) { this.pkColumn = pkColumn; }
    public String getTableComment() { return tableComment; }
    public void setTableComment(String tableComment) { this.tableComment = tableComment; }
    public String getIsDeleted() { return isDeleted; }
    public void setIsDeleted(String isDeleted) { this.isDeleted = isDeleted; }
    public UserInfo getCreateUser() { return createUser; }
    public void setCreateUser(UserInfo createUser) { this.createUser = createUser; }
    public UserInfo getUpdateUser() { return updateUser; }
    public void setUpdateUser(UserInfo updateUser) { this.updateUser = updateUser; }
    public String getSourceName() { return sourceName; }
    public void setSourceName(String sourceName) { this.sourceName = sourceName; }
    public String getKeyword() { return keyword; }
    public void setKeyword(String keyword) { this.keyword = keyword; }
    public List<DispatchSourceColumn> getColumns() { return columns; }
    public void setColumns(List<DispatchSourceColumn> columns) { this.columns = columns; }

}
