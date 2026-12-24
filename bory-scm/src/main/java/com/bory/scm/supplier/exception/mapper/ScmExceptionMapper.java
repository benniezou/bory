package com.bory.scm.supplier.exception.mapper;

import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.scm.supplier.exception.domain.ScmException;

public interface ScmExceptionMapper extends BaseMapper<ScmException>
{
    @Select("SELECT * FROM scm_exception WHERE source_system = #{sourceSystem} "
            + "AND source_event_id = #{sourceEventId} AND rule_id = #{ruleId} LIMIT 1")
    ScmException selectBySourceEvent(@Param("sourceSystem") String sourceSystem,
            @Param("sourceEventId") String sourceEventId, @Param("ruleId") Long ruleId);

    @Select("SELECT * FROM scm_exception WHERE id = #{id} FOR UPDATE")
    ScmException selectByIdForUpdate(@Param("id") Long id);
}
