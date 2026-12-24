package com.bory.dataproc.domain.dto;

import java.util.List;
import java.util.Map;

/**
 * SQL执行结果DTO
 *
 * @author bory
 */
public class SqlExecuteResult
{
    /** 列名列表 */
    private List<String> columns;

    /** 数据行列表 */
    private List<Map<String, Object>> rows;

    /** 总记录数 */
    private Long total;

    /** 执行耗时（毫秒） */
    private Long executeTime;

    /** 影响行数（INSERT/UPDATE/DELETE） */
    private Integer affectedRows;

    /** 是否成功 */
    private Boolean success = true;

    /** 错误信息 */
    private String errorMsg;

    public List<String> getColumns() { return columns; }
    public void setColumns(List<String> columns) { this.columns = columns; }
    public List<Map<String, Object>> getRows() { return rows; }
    public void setRows(List<Map<String, Object>> rows) { this.rows = rows; }
    public Long getTotal() { return total; }
    public void setTotal(Long total) { this.total = total; }
    public Long getExecuteTime() { return executeTime; }
    public void setExecuteTime(Long executeTime) { this.executeTime = executeTime; }
    public Integer getAffectedRows() { return affectedRows; }
    public void setAffectedRows(Integer affectedRows) { this.affectedRows = affectedRows; }
    public Boolean getSuccess() { return success; }
    public void setSuccess(Boolean success) { this.success = success; }
    public String getErrorMsg() { return errorMsg; }
    public void setErrorMsg(String errorMsg) { this.errorMsg = errorMsg; }
}
