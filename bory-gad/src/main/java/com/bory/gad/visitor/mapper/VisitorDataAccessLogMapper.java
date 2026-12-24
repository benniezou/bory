package com.bory.gad.visitor.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.gad.visitor.domain.VisitorDataAccessLog;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface VisitorDataAccessLogMapper extends BaseMapper<VisitorDataAccessLog> {
}
