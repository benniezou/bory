package com.bory.scm.supplier.exception.mapper;

import java.util.List;

import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.scm.supplier.exception.domain.ScmExceptionEscalation;

public interface ScmExceptionEscalationMapper extends BaseMapper<ScmExceptionEscalation>
{
    @Select("SELECT COALESCE(MAX(escalation_round), 0) FROM scm_exception_escalation "
            + "WHERE exception_id = #{exceptionId}")
    Integer selectMaxRound(@Param("exceptionId") Long exceptionId);

    @Select("SELECT * FROM scm_exception_escalation WHERE exception_id = #{exceptionId} "
            + "ORDER BY escalation_round ASC, id ASC")
    List<ScmExceptionEscalation> selectByExceptionId(@Param("exceptionId") Long exceptionId);
}
