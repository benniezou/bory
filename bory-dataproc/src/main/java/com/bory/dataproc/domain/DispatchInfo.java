package com.bory.dataproc.domain;

import com.fasterxml.jackson.annotation.JsonFormat;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

import com.baomidou.mybatisplus.annotation.*;
import com.bory.common.annotation.Excel;
import com.bory.common.core.domain.BaseEntity;

import java.util.Date;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;

/**
 * 数据映射配置对象 dispatch_info
 *
 * @author bory
 */
@TableName("dispatch_info")
public class DispatchInfo extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 映射ID(雪花ID) */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    
    @JsonSerialize(using = ToStringSerializer.class)

    private Long id;

    /** 映射配置名称 */
    @Excel(name = "映射名称")
    private String name;

    /** 所属分组ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long groupId;

    /** 源数据源 */
    @Excel(name = "源数据源")
    private String sourceName;

    /** 源数据库 */
    private String sourceDatabase;

    /** 源表名 */
    @Excel(name = "源表名")
    private String sourceTable;

    /** 目标数据源 */
    @Excel(name = "目标数据源")
    private String targetSourceName;

    /** 目标数据库 */
    private String targetDatabase;

    /** 目标表名 */
    @Excel(name = "目标表名")
    private String targetTable;

    /** 字段规则JSON */
    private String fieldRules;

    /** 操作类型(INSERT/UPDATE/UPSERT) */
    @Excel(name = "操作类型")
    private String operationType;

    /** 更新条件字段(目标列名)；逗号分隔即复合判重键，按书写顺序逐列匹配 */
    private String updateKey;

    /** 源端业务主键(用于匹配目标行，若为空则回退到 updateKey 从映射后取值)；复合键时须与 updateKey 同序等长 */
    private String sourceOutKey;

    /** 定时执行表达式 */
    @Excel(name = "执行表达式")
    private String cronExpression;

    /** 状态(0正常 1暂停) */
    @Excel(name = "状态")
    private String status;

    /** 传输申请单号 */
    @Excel(name = "申请单号")
    private String code;

    /** 申请人 */
    @Excel(name = "申请人")
    private String applicant;

    /** 源类型:SOURCE=数据源原始表,SQLDEV=数据开发SQL视图,STANDARD=数据标准登记表(兼容旧 TABLE/VIEW) */
    private String sourceType;

    /** 源SQL视图ID(dat_sql_view.id)，source_type=SQLDEV时用 */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long sourceViewId;

    /** 源数据源ID(dat_source.id)，source_type=SOURCE时用 */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long sourceId;

    /** 数据标准登记表ID(dat_source_table.id)，source_type=STANDARD时用 */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long sourceTableId;

    /** 取数条件(源查询结果的 WHERE 片段，只同步满足条件的行；空=整表搬) */
    @Excel(name = "取数条件")
    private String filterExpr;

    @Pattern(regexp = "\\s*(?i:FULL|INCR)?\\s*", message = "同步模式只支持 FULL(全量) 或 INCR(增量)")
    /** 同步模式: FULL全量/INCR增量(只搬水位之后的数据) */
    @Excel(name = "同步模式")
    private String syncMode;

    /** 增量标记列(源端列名): 按日期选时间列, 按递增编号选自增id/序列号这类数值列 */
    private String wmColumn;

    /** 增量方式: TIME按日期(时间列)/NUMBER按递增编号(数值列)/AUTO自动判定/TEXT文本 */
    private String wmDataType;

    /** 首次水位起点(空=从最早数据开始, 仅首次增量生效) */
    private String wmInit;

    /** 当前水位(界面文案「已同步至」): 上次成功同步到的位置, 成功后由后端推进; 时间可带小数秒(非零毫秒存 .SSS) */
    @Excel(name = "已同步至")
    private String wmCurrent;

    @Min(value = 0, message = "安全回看秒数应在 0~86400 之间")
    @Max(value = 86400, message = "安全回看秒数应在 0~86400 之间")
    /** 按日期增量的安全回看秒数(>0 时按 >= 回捞边界行, 防同秒并发写入漏行); 按递增编号时后端强制归零 */
    private Integer wmSafeLagSec;

    @Min(value = 100, message = "单批行数应在 100~50000 之间")
    @Max(value = 50000, message = "单批行数应在 100~50000 之间")
    /** 单批读取/写入行数(流式游标每攒够这么多行提交一次) */
    private Integer batchSize;

    @Min(value = 0, message = "单次执行行数上限不能为负数(0 表示不限)")
    /** 单次执行行数上限(0=不限, 用于限流试跑) */
    private Integer maxRowsPerRun;

    /** 目标表缺列时自动ALTER补列: 0关闭(推荐, 缺失即报错) 1开启 */
    private String autoAddColumn;

    /** 上次成功执行时间 */
    private Date lastSyncTime;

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
    public String getSourceDatabase() { return sourceDatabase; }
    public void setSourceDatabase(String sourceDatabase) { this.sourceDatabase = sourceDatabase; }
    public String getSourceTable() { return sourceTable; }
    public void setSourceTable(String sourceTable) { this.sourceTable = sourceTable; }
    public String getTargetSourceName() { return targetSourceName; }
    public void setTargetSourceName(String targetSourceName) { this.targetSourceName = targetSourceName; }
    public String getTargetDatabase() { return targetDatabase; }
    public void setTargetDatabase(String targetDatabase) { this.targetDatabase = targetDatabase; }
    public String getTargetTable() { return targetTable; }
    public void setTargetTable(String targetTable) { this.targetTable = targetTable; }
    public String getFieldRules() { return fieldRules; }
    public void setFieldRules(String fieldRules) { this.fieldRules = fieldRules; }
    public String getOperationType() { return operationType; }
    public void setOperationType(String operationType) { this.operationType = operationType; }
    public String getUpdateKey() { return updateKey; }
    public void setUpdateKey(String updateKey) { this.updateKey = updateKey; }
    public String getSourceOutKey() { return sourceOutKey; }
    public void setSourceOutKey(String sourceOutKey) { this.sourceOutKey = sourceOutKey; }
    public String getCronExpression() { return cronExpression; }
    public void setCronExpression(String cronExpression) { this.cronExpression = cronExpression; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }
    public String getApplicant() { return applicant; }
    public void setApplicant(String applicant) { this.applicant = applicant; }
    public String getSourceType() { return sourceType; }
    public void setSourceType(String sourceType) { this.sourceType = sourceType; }
    public Long getSourceViewId() { return sourceViewId; }
    public void setSourceViewId(Long sourceViewId) { this.sourceViewId = sourceViewId; }
    public Long getSourceId() { return sourceId; }
    public void setSourceId(Long sourceId) { this.sourceId = sourceId; }
    public Long getSourceTableId() { return sourceTableId; }
    public void setSourceTableId(Long sourceTableId) { this.sourceTableId = sourceTableId; }
    public String getFilterExpr() { return filterExpr; }
    public void setFilterExpr(String filterExpr) { this.filterExpr = filterExpr; }
    public String getSyncMode() { return syncMode; }
    public void setSyncMode(String syncMode) { this.syncMode = syncMode; }
    public String getWmColumn() { return wmColumn; }
    public void setWmColumn(String wmColumn) { this.wmColumn = wmColumn; }
    public String getWmDataType() { return wmDataType; }
    public void setWmDataType(String wmDataType) { this.wmDataType = wmDataType; }
    public String getWmInit() { return wmInit; }
    public void setWmInit(String wmInit) { this.wmInit = wmInit; }
    public String getWmCurrent() { return wmCurrent; }
    public void setWmCurrent(String wmCurrent) { this.wmCurrent = wmCurrent; }
    public Integer getWmSafeLagSec() { return wmSafeLagSec; }
    public void setWmSafeLagSec(Integer wmSafeLagSec) { this.wmSafeLagSec = wmSafeLagSec; }
    public Integer getBatchSize() { return batchSize; }
    public void setBatchSize(Integer batchSize) { this.batchSize = batchSize; }
    public Integer getMaxRowsPerRun() { return maxRowsPerRun; }
    public void setMaxRowsPerRun(Integer maxRowsPerRun) { this.maxRowsPerRun = maxRowsPerRun; }
    public String getAutoAddColumn() { return autoAddColumn; }
    public void setAutoAddColumn(String autoAddColumn) { this.autoAddColumn = autoAddColumn; }
    public Date getLastSyncTime() { return lastSyncTime; }
    public void setLastSyncTime(Date lastSyncTime) { this.lastSyncTime = lastSyncTime; }
    public String getIsDeleted() { return isDeleted; }
    public void setIsDeleted(String isDeleted) { this.isDeleted = isDeleted; }


    /** 配置版本（dispatch_info.config_version NOT NULL 无默认值）：保存即 +1 并追加 dispatch_version */
    private Integer configVersion;

    public Integer getConfigVersion() { return configVersion; }
    public void setConfigVersion(Integer configVersion) { this.configVersion = configVersion; }

}
