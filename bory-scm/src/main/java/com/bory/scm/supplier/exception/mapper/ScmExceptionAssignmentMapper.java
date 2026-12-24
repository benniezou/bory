package com.bory.scm.supplier.exception.mapper;

import java.util.List;

import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.scm.supplier.exception.domain.ScmExceptionAssignment;

public interface ScmExceptionAssignmentMapper extends BaseMapper<ScmExceptionAssignment>
{
    @Select("SELECT COALESCE(MAX(assignment_round), 0) FROM scm_exception_assignment "
            + "WHERE exception_id = #{exceptionId}")
    Integer selectMaxRound(@Param("exceptionId") Long exceptionId);

    @Select("SELECT * FROM scm_exception_assignment WHERE exception_id = #{exceptionId} "
            + "ORDER BY assignment_round ASC, id ASC")
    List<ScmExceptionAssignment> selectByExceptionId(@Param("exceptionId") Long exceptionId);
}
