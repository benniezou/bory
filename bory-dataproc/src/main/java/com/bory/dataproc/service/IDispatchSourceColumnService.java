package com.bory.dataproc.service;

import java.util.List;
import com.bory.dataproc.domain.DispatchSourceColumn;

/**
 * 列转换信息 Service接口
 *
 * @author bory
 */
public interface IDispatchSourceColumnService
{
    /**
     * 查询列转换信息
     *
     * @param id 列ID
     * @return 列转换信息
     */
    DispatchSourceColumn selectDispatchSourceColumnById(Long id);

    /**
     * 根据表ID查询所有列映射
     *
     * @param tableId 数据源表ID
     * @return 列转换信息集合
     */
    List<DispatchSourceColumn> selectDispatchSourceColumnByTableId(Long tableId);

    /**
     * 查询列转换信息列表
     *
     * @param sysSourceColumn 查询条件
     * @return 列转换信息集合
     */
    List<DispatchSourceColumn> selectDispatchSourceColumnList(DispatchSourceColumn sysSourceColumn);

    /**
     * 新增列转换信息
     *
     * @param sysSourceColumn 列转换信息
     * @return 结果
     */
    int insertDispatchSourceColumn(DispatchSourceColumn sysSourceColumn);

    /**
     * 修改列转换信息
     *
     * @param sysSourceColumn 列转换信息
     * @return 结果
     */
    int updateDispatchSourceColumn(DispatchSourceColumn sysSourceColumn);

    /**
     * 删除列转换信息
     *
     * @param ids 列ID数组
     * @return 结果
     */
    int deleteDispatchSourceColumnByIds(Long[] ids);
}
