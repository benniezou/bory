package com.bory.gad.visitor.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.gad.visitor.domain.VisitorCategory;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface VisitorCategoryMapper extends BaseMapper<VisitorCategory> {
}
