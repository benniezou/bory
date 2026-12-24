package com.bory.dataproc.domain.dto;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Pattern;

/**
 * 数据映射请求DTO
 *
 * @author bory
 */
public class DataMappingRequest
{
    @NotEmpty(message = "数据源编码不能为空")
    /** 源数据源名称 */
    private String sourceName;

    /** 源数据库名称 */
    private String sourceDatabase;

    @NotBlank(message = "源查询SQL不合法: SQL语句不能为空")
    /** 源SQL语句 */
    private String sourceSql;

    /** 源SQL参数 */
    private Map<String, Object> sourceParams;

    @NotEmpty(message = "数据源编码不能为空")
    /** 目标数据源名称 */
    private String targetSourceName;

    /** 目标数据库名称 */
    private String targetDatabase;

    @Pattern(regexp = "\\s*[A-Za-z0-9_.]+\\s*", message = "非法的目标表名")
    /** 目标表名 */
    private String targetTable;

    /** 字段映射：key=目标字段，value=源字段 */
    private Map<String, String> fieldMapping;

    /** 操作类型：INSERT/UPDATE/UPSERT */
    private String operationType = "INSERT";

    /** 更新条件字段(目标列名，UPDATE/UPSERT 时使用)；逗号分隔即复合判重键，按书写顺序逐列匹配 */
    private String updateKey;

    /** 源端业务主键(用于匹配目标行，若为空则回退到 updateKey 从映射后取值)；复合键时须与 updateKey 同序等长 */
    private String sourceOutKey;

    /** 操作人ID：组织域受控写入需要记录操作人；为空时回退当前登录态(服务端内部编排用，不参与序列化) */
    @JsonIgnore
    private transient Long operatorId;

    /** 试跑：只读源、只校验目标，产出执行计划不写入任何数据 */
    private boolean dryRun;

    /**
     * 行转换器：写入前对源行做字段映射+函数处理，返回目标列键的已转换行。
     * 服务端内部编排使用，不参与 JSON 序列化。
     */
    @JsonIgnore
    private transient Function<Map<String, Object>, Map<String, Object>> rowTransformer;

    // ==================== 增量与性能策略(dat_dispatch 同步策略列驱动) ====================

    /** 同步模式: FULL全量 / INCR增量(只取水位之后的数据) */
    private String syncMode;

    /** 增量水位列(源端输出列名，用于生成 WHERE 谓词与推进水位) */
    private String wmColumn;

    /** 水位列类型: AUTO/TIME/NUMBER/TEXT，决定绑定参数与比较方式 */
    private String wmDataType;

    /** 起始水位(字符串)，为空表示首次(不加水位谓词，等价全量首跑) */
    private String wmFrom;

    /** 安全回看秒数：>0 时用 >= (wmFrom - lag) 回捞边界行，防同秒并发写入漏行 */
    private Integer wmSafeLagSec;

    /** 单批读取/写入行数(流式游标攒够即提交)，为空取全局默认 */
    private Integer batchSize;

    /** 单次执行行数上限(0/为空=不限) */
    private Integer maxRowsPerRun;

    /** 目标表缺列时自动补列: 0关闭(缺失即报错) 1开启(整轮只补一次) */
    private String autoAddColumn;

    /** 取数条件：套在源查询结果上的 WHERE 片段(不含 WHERE 关键字)，空=不加过滤 */
    private String filterExpr;

    /** 进度回调：每提交一批回传一次快照(服务端内部编排用，不参与序列化) */
    @JsonIgnore
    private transient Consumer<MappingProgressInfo> progressListener;

    /** 取消信号：每批开始前探测，返回 true 则停止读取并提交已完成部分(服务端内部编排用) */
    @JsonIgnore
    private transient Supplier<Boolean> cancelSignal;

    public String getSourceName() { return sourceName; }
    public void setSourceName(String sourceName) { this.sourceName = sourceName; }
    public String getSourceDatabase() { return sourceDatabase; }
    public void setSourceDatabase(String sourceDatabase) { this.sourceDatabase = sourceDatabase; }
    public String getSourceSql() { return sourceSql; }
    public void setSourceSql(String sourceSql) { this.sourceSql = sourceSql; }
    public Map<String, Object> getSourceParams() { return sourceParams; }
    public void setSourceParams(Map<String, Object> sourceParams) { this.sourceParams = sourceParams; }
    public String getTargetSourceName() { return targetSourceName; }
    public void setTargetSourceName(String targetSourceName) { this.targetSourceName = targetSourceName; }
    public String getTargetDatabase() { return targetDatabase; }
    public void setTargetDatabase(String targetDatabase) { this.targetDatabase = targetDatabase; }
    public String getTargetTable() { return targetTable; }
    public void setTargetTable(String targetTable) { this.targetTable = targetTable; }
    public Map<String, String> getFieldMapping() { return fieldMapping; }
    public void setFieldMapping(Map<String, String> fieldMapping) { this.fieldMapping = fieldMapping; }
    public String getOperationType() { return operationType; }
    public void setOperationType(String operationType) { this.operationType = operationType; }
    public String getUpdateKey() { return updateKey; }
    public void setUpdateKey(String updateKey) { this.updateKey = updateKey; }
    public String getSourceOutKey() { return sourceOutKey; }
    public void setSourceOutKey(String sourceOutKey) { this.sourceOutKey = sourceOutKey; }
    public Function<Map<String, Object>, Map<String, Object>> getRowTransformer() { return rowTransformer; }
    public void setRowTransformer(Function<Map<String, Object>, Map<String, Object>> rowTransformer) { this.rowTransformer = rowTransformer; }
    public boolean isDryRun() { return dryRun; }
    public void setDryRun(boolean dryRun) { this.dryRun = dryRun; }
    public Long getOperatorId() { return operatorId; }
    public void setOperatorId(Long operatorId) { this.operatorId = operatorId; }
    public String getSyncMode() { return syncMode; }
    public void setSyncMode(String syncMode) { this.syncMode = syncMode; }
    public String getWmColumn() { return wmColumn; }
    public void setWmColumn(String wmColumn) { this.wmColumn = wmColumn; }
    public String getWmDataType() { return wmDataType; }
    public void setWmDataType(String wmDataType) { this.wmDataType = wmDataType; }
    public String getWmFrom() { return wmFrom; }
    public void setWmFrom(String wmFrom) { this.wmFrom = wmFrom; }
    public Integer getWmSafeLagSec() { return wmSafeLagSec; }
    public void setWmSafeLagSec(Integer wmSafeLagSec) { this.wmSafeLagSec = wmSafeLagSec; }
    public Integer getBatchSize() { return batchSize; }
    public void setBatchSize(Integer batchSize) { this.batchSize = batchSize; }
    public Integer getMaxRowsPerRun() { return maxRowsPerRun; }
    public void setMaxRowsPerRun(Integer maxRowsPerRun) { this.maxRowsPerRun = maxRowsPerRun; }
    public String getAutoAddColumn() { return autoAddColumn; }
    public void setAutoAddColumn(String autoAddColumn) { this.autoAddColumn = autoAddColumn; }
    public String getFilterExpr() { return filterExpr; }
    public void setFilterExpr(String filterExpr) { this.filterExpr = filterExpr; }
    public Consumer<MappingProgressInfo> getProgressListener() { return progressListener; }
    public void setProgressListener(Consumer<MappingProgressInfo> progressListener) { this.progressListener = progressListener; }
    public Supplier<Boolean> getCancelSignal() { return cancelSignal; }
    public void setCancelSignal(Supplier<Boolean> cancelSignal) { this.cancelSignal = cancelSignal; }

    // ==================== 行级错误(LOOKUP 反查未命中) ====================

    /**
     * 一条被丢弃的行：落 dat_run_error 的四列，字段名与表列一一对应。
     * rowSnapshot 由登记方拼成 JSON 文本，请求对象不引 JSON 依赖。
     */
    public static final class RowError
    {
        /** 错误类型(dat_error_type 字典值，如 LOOKUP_MISS) */
        public final String errorType;
        /** 行定位串(判重键列值拼成) */
        public final String rowKey;
        /** 库里的原话，不改写 */
        public final String errorMsg;
        /** 出错列快照 JSON */
        public final String rowSnapshot;

        RowError(String errorType, String rowKey, String errorMsg, String rowSnapshot)
        {
            this.errorType = errorType;
            this.rowKey = rowKey;
            this.errorMsg = errorMsg;
            this.rowSnapshot = rowSnapshot;
        }
    }

    /** 单次运行最多留多少条行级错误：计数永远精确，明细只留前这么多条，免得万级未命中把堆撑爆 */
    public static final int MAX_ROW_ERRORS = 1000;

    /** 本次运行的行级错误明细(单批次作用域，由调用方连着 execLog.getId() 落库) */
    @JsonIgnore
    private final transient List<RowError> rowErrors = new ArrayList<>();

    /** 当前这一行的丢弃原因：转换器 return null 时登记，引擎读取后清空 */
    @JsonIgnore
    private transient RowError pendingDrop;

    /** 转换器丢弃一行时调用：既计入本批明细，也让引擎知道这不是普通的空映射 */
    public void dropRow(String errorType, String rowKey, String errorMsg, String rowSnapshot)
    {
        RowError error = new RowError(errorType, rowKey, errorMsg, rowSnapshot);
        pendingDrop = error;
        if (rowErrors.size() < MAX_ROW_ERRORS)
        {
            rowErrors.add(error);
        }
    }

    /** 引擎在 mapped==null 分支取走本次丢弃原因(取完即清，下一行不会串用) */
    public RowError takePendingDrop()
    {
        RowError error = pendingDrop;
        pendingDrop = null;
        return error;
    }

    public List<RowError> getRowErrors() { return rowErrors; }
}
