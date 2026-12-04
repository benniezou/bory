package com.bory.dataproc.service;

import com.bory.dataproc.domain.dto.DataMappingRequest;
import com.bory.dataproc.domain.dto.SqlExecuteRequest;
import com.bory.dataproc.domain.dto.SqlExecuteResult;

import java.util.List;
import java.util.Map;

/**
 * SQL执行器Service接口
 *
 * @author bory
 */
public interface IDispatchSqlExecutorService
{
    /**
     * 获取所有已配置的数据源列表
     */
    List<Map<String, Object>> listDataSources();

    /**
     * 获取指定数据源下的数据库列表
     */
    List<String> listDatabases(String sourceName);

    /**
     * 获取指定数据库下的表列表
     */
    List<String> listTables(String sourceName, String databaseName);

    /**
     * 获取指定表的列信息
     */
    List<Map<String, Object>> listTableColumns(String sourceName, String databaseName, String tableName);

    /**
     * 目标表上「必须由写入方给值」的列：NOT NULL、无默认值、库和引擎都不会自己填。
     * <p>这些列在同步映射里漏一条，第一次写入就是 MySQL 1364（Field 'x' doesn't have a default value），
     * 一行报错整批回滚。元数据判不出来的库种（如 SQL Server 不返回默认值/自增信息）返回 null，
     * 表示「判不了」，调用方不得当成「没问题」。</p>
     */
    List<String> requiredInputColumns(String sourceName, String databaseName, String tableName);

    /**
     * 执行SQL查询
     */
    SqlExecuteResult executeSql(SqlExecuteRequest request);

    /**
     * 视图保存期源端预检：按真跑同款形状让源库编译整条语句、一行不取，
     * 把「列名无效 / 函数入参类型不对 / 语法错」变成保存期的红字，而不是等批次整批回滚。
     * 源库暂时连不上时跳过(返回 null)，不拦保存。
     *
     * @return null 表示通过或已跳过；否则为可直接展示给用户的失败原因
     */
    String preflightViewSql(String sourceName, String databaseName, String sql);

    /**
     * 执行数据映射（从源数据源查询并写入目标数据源）
     */
    Map<String, Object> executeDataMapping(DataMappingRequest request);

    /**
     * 清空数据源/表结构元数据缓存。
     * 修改 dat_source 连接配置或目标表结构后调用，免去等待 di.cache.ttl 过期。
     */
    void clearMetadataCache();

    /**
     * 校验取数条件(WHERE 片段)是否可用：只允许一个布尔表达式，
     * 拒绝分号/注释/DDL-DML 关键字。不合法直接抛 ServiceException，合法返回规范化后的表达式。
     */
    String validateFilterExpr(String expr);

    /**
     * LOOKUP 反查取数：在指定数据源上跑一条已定形的只读 SELECT，占位值一律走绑定参数。
     *
     * <p>与 {@link #executeSql} 的区别是这里只给同步引擎内部用：不分页、不回显列定义、
     * 只按 {@code maxRows} 截断，SQL 文本由调用方(TargetLookupResolver)从白名单形状拼出，
     * 不含任何用户输入片段。</p>
     *
     * @param sourceName   数据源编码(dat_source.code)，LOOKUP 用目标数据源
     * @param databaseName 库名，空则用连接默认库
     * @param sql          只读 SELECT
     * @param params       绑定参数，顺序与 SQL 里的 ? 一致
     * @param maxRows      最多取回多少行(预载时传上限+1，用于判断「超上限就不缓存」)
     */
    List<Map<String, Object>> lookupRows(String sourceName, String databaseName, String sql, List<Object> params, int maxRows);

    /**
     * LOOKUP 表达式的保存期校验：先过 {@code TargetLookupResolver.parse} 的形状白名单，
     * 再过与视图测试同一条只读护栏。
     *
     * @return null 表示合法；否则为可直接展示给用户的失败原因
     */
    String validateLookupSql(String expression);
}
