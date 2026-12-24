package com.bory.dataproc.domain;

import com.fasterxml.jackson.annotation.JsonFormat;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

import com.baomidou.mybatisplus.annotation.*;
import com.bory.common.annotation.Excel;
import com.bory.common.core.domain.BaseEntity;

import java.util.Date;

/**
 * 数据映射执行日志对象 dat_run_log
 *
 * @author bory
 */
@TableName("dispatch_run_log")
public class DispatchLog extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 触发来源：界面手工执行 */
    public static final String TRIGGER_MANUAL = "MANUAL";

    /** 触发来源：Quartz 定时任务 */
    public static final String TRIGGER_JOB = "JOB";

    /** 触发来源：开放接口调用 */
    public static final String TRIGGER_API = "API";

    /** 触发来源：失败批次重跑（人工补偿，见 Q073/BORY-12-0148） */
    public static final String TRIGGER_REPLAY = "REPLAY";

    /** 日志ID(雪花ID) */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    
    @JsonSerialize(using = ToStringSerializer.class)

    private Long id;

    /** 映射配置ID；雪花ID 需按字符串下发，否则前端重跑/筛选会因 JS 精度丢失对不上 */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long dispatchId;

    /** 映射名称(冗余) */
    @Excel(name = "映射名称")
    private String dispatchName;

    /** 源数据源 */
    @Excel(name = "源数据源")
    private String sourceName;

    /** 目标数据源 */
    @Excel(name = "目标数据源")
    private String targetName;

    /** 目标表 */
    @Excel(name = "目标表")
    private String targetTable;

    /** 操作类型 */
    @Excel(name = "操作类型")
    private String operationType;

    /** 成功数量 */
    @Excel(name = "成功数量")
    private Integer successCount;

    /** 失败数量 */
    @Excel(name = "失败数量")
    private Integer failCount;

    /** 总数量 */
    @Excel(name = "总数量")
    private Integer totalCount;

    /** 状态(0成功 1失败 2运行中 3已取消) */
    @Excel(name = "状态", readConverterExp = "0=成功,1=失败,2=运行中,3=已取消")
    private String status;

    /** 错误信息 */
    private String errorMsg;

    /** 执行耗时(毫秒) */
    @Excel(name = "执行耗时(ms)")
    private Long executeTime;

    /** 开始时间 */
    @Excel(name = "开始时间", width = 30, dateFormat = "yyyy-MM-dd HH:mm:ss")
    private Date startTime;

    /** 结束时间 */
    @Excel(name = "结束时间", width = 30, dateFormat = "yyyy-MM-dd HH:mm:ss")
    private Date endTime;

    /** 本批从源端实际读取行数(与写入数分离, 可发现转换丢行) */
    @Excel(name = "读取行数")
    private Integer rowsRead;

    /** 提交批次数 */
    @Excel(name = "批次数")
    private Integer batchCount;

    /** 本次起始水位(界面文案「本次起点」) */
    @Excel(name = "本次起点")
    private String wmFrom;

    /** 本次推进到的水位(界面文案「已同步至」) */
    @Excel(name = "已同步至")
    private String wmTo;

    /** 执行阶段(PREPARING/READING/WRITING/DONE/CANCELED/FAILED) */
    @Excel(name = "阶段")
    private String phase;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getDispatchId() { return dispatchId; }
    public void setDispatchId(Long dispatchId) { this.dispatchId = dispatchId; }
    public String getDispatchName() { return dispatchName; }
    public void setDispatchName(String dispatchName) { this.dispatchName = dispatchName; }
    public String getSourceName() { return sourceName; }
    public void setSourceName(String sourceName) { this.sourceName = sourceName; }
    public String getTargetName() { return targetName; }
    public void setTargetName(String targetName) { this.targetName = targetName; }
    public String getTargetTable() { return targetTable; }
    public void setTargetTable(String targetTable) { this.targetTable = targetTable; }
    public String getOperationType() { return operationType; }
    public void setOperationType(String operationType) { this.operationType = operationType; }
    public Integer getSuccessCount() { return successCount; }
    public void setSuccessCount(Integer successCount) { this.successCount = successCount; }
    public Integer getFailCount() { return failCount; }
    public void setFailCount(Integer failCount) { this.failCount = failCount; }
    public Integer getTotalCount() { return totalCount; }
    public void setTotalCount(Integer totalCount) { this.totalCount = totalCount; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getErrorMsg() { return errorMsg; }
    public void setErrorMsg(String errorMsg) { this.errorMsg = errorMsg; }
    public Long getExecuteTime() { return executeTime; }
    public void setExecuteTime(Long executeTime) { this.executeTime = executeTime; }
    public Date getStartTime() { return startTime; }
    public void setStartTime(Date startTime) { this.startTime = startTime; }
    public Date getEndTime() { return endTime; }
    public void setEndTime(Date endTime) { this.endTime = endTime; }
    public Integer getRowsRead() { return rowsRead; }
    public void setRowsRead(Integer rowsRead) { this.rowsRead = rowsRead; }
    public Integer getBatchCount() { return batchCount; }
    public void setBatchCount(Integer batchCount) { this.batchCount = batchCount; }
    public String getWmFrom() { return wmFrom; }
    public void setWmFrom(String wmFrom) { this.wmFrom = wmFrom; }
    public String getWmTo() { return wmTo; }
    public void setWmTo(String wmTo) { this.wmTo = wmTo; }
    public String getPhase() { return phase; }
    public void setPhase(String phase) { this.phase = phase; }


    /** 写日志时的配置版本快照（dat_run_log.config_version NOT NULL） */
    private Integer configVersion;

    public Integer getConfigVersion() { return configVersion; }
    public void setConfigVersion(Integer configVersion) { this.configVersion = configVersion; }


    /** 触发来源：MANUAL/JOB/API/REPLAY */
    private String triggerSource;

    public String getTriggerSource() { return triggerSource; }
    public void setTriggerSource(String triggerSource) { this.triggerSource = triggerSource; }


    /** 触发人ID（sys_user.id） */
    private Long operatorId;

    public Long getOperatorId() { return operatorId; }
    public void setOperatorId(Long operatorId) { this.operatorId = operatorId; }


    /** 本次同步模式：FULL/INCR */
    private String syncMode;

    public String getSyncMode() { return syncMode; }
    public void setSyncMode(String syncMode) { this.syncMode = syncMode; }


    /** 水位是否推进（0否 1是）：失败批次不推水位 */
    private String isWmAdvanced;

    public String getIsWmAdvanced() { return isWmAdvanced; }
    public void setIsWmAdvanced(String isWmAdvanced) { this.isWmAdvanced = isWmAdvanced; }


    /** 取数定义快照 JSON */
    private String sourceSnapshot;

    public String getSourceSnapshot() { return sourceSnapshot; }
    public void setSourceSnapshot(String sourceSnapshot) { this.sourceSnapshot = sourceSnapshot; }


    /** 实际写入目标库行数 */
    private Integer writtenCount;

    public Integer getWrittenCount() { return writtenCount; }
    public void setWrittenCount(Integer writtenCount) { this.writtenCount = writtenCount; }


    /** 转换后被跳过行数 */
    private Integer skippedCount;

    public Integer getSkippedCount() { return skippedCount; }
    public void setSkippedCount(Integer skippedCount) { this.skippedCount = skippedCount; }


    /** 对账状态：PASS/DIFF/PENDING */
    private String reconcileStatus;

    public String getReconcileStatus() { return reconcileStatus; }
    public void setReconcileStatus(String reconcileStatus) { this.reconcileStatus = reconcileStatus; }


    /** 对账差异说明 */
    private String reconcileMsg;

    public String getReconcileMsg() { return reconcileMsg; }
    public void setReconcileMsg(String reconcileMsg) { this.reconcileMsg = reconcileMsg; }

}
