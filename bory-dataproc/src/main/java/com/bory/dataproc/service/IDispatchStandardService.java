package com.bory.dataproc.service;

import java.util.List;
import com.bory.dataproc.domain.DispatchStandard;

/**
 * 数据标准-查询表 Service接口
 *
 * @author bory
 */
public interface IDispatchStandardService
{
    /**
     * 查询数据标准项
     *
     * @param id 主键
     * @return 标准项
     */
    DispatchStandard selectDispatchStandardById(Long id);

    /**
     * 查询数据标准列表（关联数据源）
     *
     * @param diDataStandard 查询条件
     * @return 标准项集合
     */
    List<DispatchStandard> selectDispatchStandardList(DispatchStandard diDataStandard);

    /**
     * 查询数据标准树（含子表）
     *
     * @param diDataStandard 查询条件
     * @return 树结构数据
     */
    List<DispatchStandard> selectDispatchStandardTree(DispatchStandard diDataStandard);

    /**
     * 新增数据标准项
     *
     * @param diDataStandard 标准项
     * @return 结果
     */
    int insertDispatchStandard(DispatchStandard diDataStandard);

    /**
     * 修改数据标准项
     *
     * @param diDataStandard 标准项
     * @return 结果
     */
    int updateDispatchStandard(DispatchStandard diDataStandard);

    /**
     * 删除数据标准项（级联清除下属表的 std_id）
     *
     * @param ids 主键数组
     * @return 结果
     */
    int deleteDispatchStandardByIds(Long[] ids);

    /**
     * 同步指定已登记表的字段：清空旧字段并从远程数据源重新采集
     *
     * @param tableId 数据源表ID(dat_source_table.id)
     * @return 采集到的字段数量
     */
    int syncColumns(Long tableId);
}
