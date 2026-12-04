package com.bory.dataproc.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.bory.common.core.domain.BaseEntity;

/**
 * 调度失败行明细对象 dispatch_run_error
 *
 * <p>一行同步失败/被跳过就是一条记录，挂在批次(dat_run_log.id)下面。
 * 与 {@link DispatchLog} 的 error_msg 分工不同：日志只留首条错误做概览，
 * 逐行的定位串和库里的原话都落在这张表，修主数据的人才看得见到底是哪行。</p>
 *
 * <p>本表没有逻辑删除列，也不参与删除：它是审计流水，只随批次保留期清理。</p>
 *
 * @author bory
 */
@TableName("dispatch_run_error")
public class DispatchRunError extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 错误类型：反查未命中 */
    public static final String TYPE_LOOKUP_MISS = "LOOKUP_MISS";

    /** 主键(雪花ID) */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    
    @JsonSerialize(using = ToStringSerializer.class)

    private Long id;

    /** 关联 dat_run_log.id(批次号) */
    private Long runLogId;

    /** 判重键列值拼成的行定位串 */
    private String rowKey;

    /** 错误类型(字典 dat_error_type，如 LOOKUP_MISS/REQUIRED_NULL/UK_CONFLICT) */
    private String errorType;

    /** 源库/入库原话 */
    private String errorMsg;

    /** 只存判重键列与出错列的 JSON，单值截 200 字符 */
    private String rowSnapshot;

    /** 重放批次；null 表示未重放 */
    private Long replayLogId;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getRunLogId() { return runLogId; }
    public void setRunLogId(Long runLogId) { this.runLogId = runLogId; }
    public String getRowKey() { return rowKey; }
    public void setRowKey(String rowKey) { this.rowKey = rowKey; }
    public String getErrorType() { return errorType; }
    public void setErrorType(String errorType) { this.errorType = errorType; }
    public String getErrorMsg() { return errorMsg; }
    public void setErrorMsg(String errorMsg) { this.errorMsg = errorMsg; }
    public String getRowSnapshot() { return rowSnapshot; }
    public void setRowSnapshot(String rowSnapshot) { this.rowSnapshot = rowSnapshot; }
    public Long getReplayLogId() { return replayLogId; }
    public void setReplayLogId(Long replayLogId) { this.replayLogId = replayLogId; }
}
