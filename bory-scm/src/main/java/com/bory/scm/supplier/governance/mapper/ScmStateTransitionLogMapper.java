package com.bory.scm.supplier.governance.mapper;

import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.scm.supplier.governance.domain.ScmStateTransitionLog;

public interface ScmStateTransitionLogMapper extends BaseMapper<ScmStateTransitionLog>
{
    @Select("SELECT COALESCE(MAX(transition_no), 0) FROM scm_state_transition_log "
            + "WHERE aggregate_type = #{aggregateType} AND aggregate_id = #{aggregateId} FOR UPDATE")
    Integer selectMaxTransitionNo(@Param("aggregateType") String aggregateType,
            @Param("aggregateId") Long aggregateId);
}
