package com.bory.dataproc.service;

import com.bory.dataproc.domain.DispatchGroup;

import java.util.List;

/**
 * 数据调度-分组树 Service接口
 *
 * @author bory
 */
public interface IDispatchGroupService
{
    /** 查询分组 */
    DispatchGroup selectDispatchGroupById(Long id);

    /** 查询分组列表(平铺) */
    List<DispatchGroup> selectDispatchGroupList(DispatchGroup group);

    /** 查询分组树 */
    List<DispatchGroup> selectDispatchGroupTree(DispatchGroup group);

    /** 新增分组 */
    int insertDispatchGroup(DispatchGroup group);

    /** 修改分组 */
    int updateDispatchGroup(DispatchGroup group);

    /** 批量删除分组 */
    int deleteDispatchGroupByIds(Long[] ids);
}
