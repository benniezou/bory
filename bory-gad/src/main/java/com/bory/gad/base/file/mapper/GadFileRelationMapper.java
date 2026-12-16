package com.bory.gad.base.file.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.gad.base.file.domain.GadFileRelation;
import org.apache.ibatis.annotations.Mapper;

/** GAD 公共附件关系 Mapper。 */
@Mapper
public interface GadFileRelationMapper extends BaseMapper<GadFileRelation> {
}
