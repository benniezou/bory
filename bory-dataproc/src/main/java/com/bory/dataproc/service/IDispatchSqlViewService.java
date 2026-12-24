package com.bory.dataproc.service;

import com.bory.dataproc.domain.DispatchSqlView;
import com.bory.dataproc.domain.dto.SqlExecuteResult;

import java.util.List;
import java.util.Map;

/**
 * SQL视图Service接口
 *
 * @author bory
 */
public interface IDispatchSqlViewService
{
    /**
     * 查询SQL视图
     *
     * @param id SQL视图ID
     * @return SQL视图
     */
    DispatchSqlView selectDispatchSqlViewById(Long id);

    /**
     * 查询SQL视图列表
     *
     * @param sysSqlView SQL视图
     * @return SQL视图集合
     */
    List<DispatchSqlView> selectDispatchSqlViewList(DispatchSqlView sysSqlView);

    /**
     * 新增SQL视图
     *
     * @param sysSqlView SQL视图
     * @return 结果
     */
    int insertDispatchSqlView(DispatchSqlView sysSqlView);

    /**
     * 修改SQL视图
     *
     * @param sysSqlView SQL视图
     * @return 结果
     */
    int updateDispatchSqlView(DispatchSqlView sysSqlView);

    /**
     * 批量删除SQL视图
     *
     * @param ids 需要删除的SQL视图ID
     * @return 结果
     */
    int deleteDispatchSqlViewByIds(Long[] ids);

    /**
     * 删除SQL视图信息
     *
     * @param id SQL视图ID
     * @return 结果
     */
    int deleteDispatchSqlViewById(Long id);

    /**
     * 测试执行SQL视图
     *
     * @param id SQL视图ID
     * @param params 参数
     * @return 执行结果
     */
    SqlExecuteResult testSqlView(Long id, Map<String, Object> params);
}
