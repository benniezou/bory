package com.bory.dataproc.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.dataproc.domain.DispatchStandard;

import java.util.List;

/**
 * 数据标准-查询表 Mapper接口
 *
 * @author bory
 */
public interface DispatchStandardMapper extends BaseMapper<DispatchStandard>
{
    /**
     * 查询数据标准列表（关联数据源名称）
     *
     * @param diDataStandard 查询条件
     * @return 标准项集合
     */
    List<DispatchStandard> selectDispatchStandardJoinList(DispatchStandard diDataStandard);
}
