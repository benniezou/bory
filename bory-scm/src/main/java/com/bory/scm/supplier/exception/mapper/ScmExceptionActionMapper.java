package com.bory.scm.supplier.exception.mapper;

import java.util.List;

import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.scm.supplier.exception.domain.ScmExceptionAction;

public interface ScmExceptionActionMapper extends BaseMapper<ScmExceptionAction>
{
    @Select("SELECT COALESCE(MAX(action_no), 0) FROM scm_exception_action "
            + "WHERE exception_id = #{exceptionId}")
    Integer selectMaxActionNo(@Param("exceptionId") Long exceptionId);

    @Select("SELECT * FROM scm_exception_action WHERE exception_id = #{exceptionId} "
            + "ORDER BY action_no ASC, id ASC")
    List<ScmExceptionAction> selectByExceptionId(@Param("exceptionId") Long exceptionId);
}
