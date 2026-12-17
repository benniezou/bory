package com.bory.gad.dorm.daily.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.gad.dorm.daily.domain.DormException;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface DormExceptionMapper extends BaseMapper<DormException> {
}
