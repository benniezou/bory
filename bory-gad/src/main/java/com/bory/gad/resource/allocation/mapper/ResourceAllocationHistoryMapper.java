package com.bory.gad.resource.allocation.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.gad.resource.allocation.domain.ResourceAllocationHistory;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface ResourceAllocationHistoryMapper extends BaseMapper<ResourceAllocationHistory> {
}
