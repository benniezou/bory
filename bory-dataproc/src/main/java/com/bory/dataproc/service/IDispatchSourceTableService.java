package com.bory.dataproc.service;

import java.util.List;
import com.bory.dataproc.domain.DispatchSourceTable;

/**
 * 数据源表登记 Service接口
 *
 * @author bory
 */
public interface IDispatchSourceTableService
{
    /**
     * 查询数据源表(含列映射信息)
     *
     * @param id 表ID
     * @return 数据源表
     */
    DispatchSourceTable selectDispatchSourceTableById(Long id);

    /**
     * 查询数据源表列表(关联数据源名称)
     *
     * @param sysSourceTable 查询条件
     * @return 数据源表集合
     */
    List<DispatchSourceTable> selectDispatchSourceTableList(DispatchSourceTable sysSourceTable);

    /**
     * 新增数据源表
     *
     * @param sysSourceTable 数据源表
     * @return 结果
     */
    int insertDispatchSourceTable(DispatchSourceTable sysSourceTable);

    /**
     * 修改数据源表
     *
     * @param sysSourceTable 数据源表
     * @return 结果
     */
    int updateDispatchSourceTable(DispatchSourceTable sysSourceTable);

    /**
     * 删除数据源表(级联删除关联的列映射)
     *
     * @param ids 表ID数组
     * @return 结果
     */
    int deleteDispatchSourceTableByIds(Long[] ids);
}
