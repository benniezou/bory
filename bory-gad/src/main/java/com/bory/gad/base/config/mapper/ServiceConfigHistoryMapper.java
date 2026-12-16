package com.bory.gad.base.config.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.gad.base.config.domain.ServiceConfigHistory;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface ServiceConfigHistoryMapper extends BaseMapper<ServiceConfigHistory> {
}
