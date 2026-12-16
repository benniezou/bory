package com.bory.gad.visitor.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.gad.visitor.domain.VisitorIdentity;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface VisitorIdentityMapper extends BaseMapper<VisitorIdentity> {
}
