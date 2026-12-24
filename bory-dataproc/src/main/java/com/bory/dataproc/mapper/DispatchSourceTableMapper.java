package com.bory.dataproc.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.dataproc.domain.DispatchSourceTable;

import java.util.List;

/**
 * 数据源表登记 Mapper接口
 *
 * @author bory
 */
public interface DispatchSourceTableMapper extends BaseMapper<DispatchSourceTable>
{
    /**
     * 查询数据源表列表(关联数据源名称)
     *
     * @param sysSourceTable 查询条件
     * @return 数据源表集合
     */
    List<DispatchSourceTable> selectDispatchSourceTableJoinList(DispatchSourceTable sysSourceTable);
}
