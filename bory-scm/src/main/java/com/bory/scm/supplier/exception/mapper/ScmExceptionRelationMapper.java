package com.bory.scm.supplier.exception.mapper;

import java.util.List;

import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.scm.supplier.exception.domain.ScmExceptionRelation;

public interface ScmExceptionRelationMapper extends BaseMapper<ScmExceptionRelation>
{
    @Select("SELECT * FROM scm_exception_relation WHERE exception_id = #{exceptionId} "
            + "AND related_exception_id = #{relatedExceptionId} "
            + "AND relation_type = #{relationType} LIMIT 1")
    ScmExceptionRelation selectByTriple(@Param("exceptionId") Long exceptionId,
            @Param("relatedExceptionId") Long relatedExceptionId,
            @Param("relationType") String relationType);

    @Select("SELECT * FROM scm_exception_relation WHERE exception_id = #{exceptionId} "
            + "AND relation_type = #{relationType}")
    List<ScmExceptionRelation> selectByExceptionAndType(@Param("exceptionId") Long exceptionId,
            @Param("relationType") String relationType);

    @Select("SELECT * FROM scm_exception_relation WHERE exception_id = #{exceptionId} "
            + "ORDER BY id ASC")
    List<ScmExceptionRelation> selectByExceptionId(@Param("exceptionId") Long exceptionId);
}
