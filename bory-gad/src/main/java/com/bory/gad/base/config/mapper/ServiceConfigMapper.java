package com.bory.gad.base.config.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.gad.base.config.domain.ServiceConfig;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface ServiceConfigMapper extends BaseMapper<ServiceConfig> {
}
