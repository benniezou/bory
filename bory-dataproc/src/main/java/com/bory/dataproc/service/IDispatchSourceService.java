package com.bory.dataproc.service;

import java.util.List;
import java.util.Map;

import com.bory.dataproc.domain.DispatchSource;

/**
 * 数据源管理 Service接口
 *
 * @author bory
 */
public interface IDispatchSourceService
{

    /**
     * 查询远程数据库的数据库(库/schema)列表，供登记表时先选库
     *
     * @param sourceId 数据源ID
     * @return 数据库名列表
     */
    List<String> selectRemoteDatabases(Long sourceId);

    /**
     * 查询远程数据库中的表列表
     *
     * @param sourceId 数据源ID
     * @param database 数据库名(可空，空则回退连接默认库/跨库枚举)
     * @return 表名列表
     */
    List<Map<String, String>> selectRemoteTables(Long sourceId, String database);

    /**
     * 查询远程数据库表中的列信息
     *
     * @param sourceId  数据源ID
     * @param database  数据库名(可空)
     * @param tableName 远程表名
     * @return 列信息列表（列名、类型、是否可空等）
     */
    List<Map<String, Object>> selectRemoteTableColumns(Long sourceId, String database, String tableName);
    /**
     * 查询数据源
     *
     * @param id 数据源ID
     * @return 数据源
     */
    DispatchSource selectDispatchSourceById(Long id);

    /**
     * 查询数据源列表
     *
     * @param sysSource 查询条件
     * @return 数据源集合
     */
    List<DispatchSource> selectDispatchSourceList(DispatchSource sysSource);

    /**
     * 新增数据源
     *
     * @param sysSource 数据源
     * @return 结果
     */
    int insertDispatchSource(DispatchSource sysSource);

    /**
     * 修改数据源
     *
     * @param sysSource 数据源
     * @return 结果
     */
    int updateDispatchSource(DispatchSource sysSource);

    /**
     * 删除数据源(级联删除关联的表和列)
     *
     * @param ids 数据源ID数组
     * @return 结果
     */
    int deleteDispatchSourceByIds(Long[] ids);

    /**
     * 测试数据源连接是否可用
     *
     * @param sysSource 数据源连接信息
     * @return 测试结果信息（success, message）
     */
    Map<String, Object> testConnection(DispatchSource sysSource);
}
