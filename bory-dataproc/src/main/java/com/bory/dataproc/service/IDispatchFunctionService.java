package com.bory.dataproc.service;

import com.bory.dataproc.domain.DispatchFunction;

import java.util.List;

/**
 * 数据调度-字段处理函数库 Service接口
 *
 * @author bory
 */
public interface IDispatchFunctionService
{
    /** 查询函数 */
    DispatchFunction selectDispatchFunctionById(Long id);

    /** 查询函数列表 */
    List<DispatchFunction> selectDispatchFunctionList(DispatchFunction query);

    /** 查询启用中的函数列表(运行时/前端下拉用) */
    List<DispatchFunction> selectEnabledFunctionList();

    /** 新增函数 */
    int insertDispatchFunction(DispatchFunction function);

    /** 修改函数 */
    int updateDispatchFunction(DispatchFunction function);

    /** 批量删除函数 */
    int deleteDispatchFunctionByIds(Long[] ids);
}
