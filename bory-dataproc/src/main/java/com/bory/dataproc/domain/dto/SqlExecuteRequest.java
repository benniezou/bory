package com.bory.dataproc.domain.dto;

import java.util.Map;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;

/**
 * SQL执行请求DTO
 *
 * @author bory
 */
public class SqlExecuteRequest
{
    @NotEmpty(message = "数据源编码不能为空")
    /** 数据源名称（master/slave/erp） */
    private String sourceName;

    /** 数据库名称 */
    private String databaseName;

    @NotBlank(message = "SQL语句不能为空")
    /** SQL语句（支持 #{param} 占位符） */
    private String sql;

    /** 参数Map */
    private Map<String, Object> params;

    /** 分页参数 */
    private Integer pageNum = 1;
    private Integer pageSize = 100;

    /**
     * 只读模式：仅允许查询语句(SELECT/WITH/EXEC)，用于交互式SQL开发与视图测试，
     * 拒绝 INSERT/UPDATE/DELETE/DROP/TRUNCATE/ALTER/CREATE/MERGE 等写操作或 DDL。
     * 默认 false(供调度内部取数使用)；交互端由服务端强制置 true，客户端传值无效。
     */
    private boolean readOnly = false;

    public String getSourceName() { return sourceName; }
    public void setSourceName(String sourceName) { this.sourceName = sourceName; }
    public String getDatabaseName() { return databaseName; }
    public void setDatabaseName(String databaseName) { this.databaseName = databaseName; }
    public String getSql() { return sql; }
    public void setSql(String sql) { this.sql = sql; }
    public Map<String, Object> getParams() { return params; }
    public void setParams(Map<String, Object> params) { this.params = params; }
    public Integer getPageNum() { return pageNum; }
    public void setPageNum(Integer pageNum) { this.pageNum = pageNum; }
    public Integer getPageSize() { return pageSize; }
    public void setPageSize(Integer pageSize) { this.pageSize = pageSize; }
    public boolean isReadOnly() { return readOnly; }
    public void setReadOnly(boolean readOnly) { this.readOnly = readOnly; }
}
