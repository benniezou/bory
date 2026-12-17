package com.bory.gad.base.sequence.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.gad.base.sequence.domain.GadCodeSequence;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * GAD 公共编码流水 Mapper。
 *
 * <p>只提供查询与更新，不提供物理删除入口：流水只增不减、编码生成后不回收。
 */
@Mapper
public interface GadCodeSequenceMapper extends BaseMapper<GadCodeSequence> {

    String COLUMNS = "id, sequence_key, sequence_scope, company_id, code_prefix, current_value,"
            + " step_value, version_no, created_by, created_at, updated_by, updated_at";

    /** 按 (sequence_key, sequence_scope) 查询流水定义。 */
    @Select("SELECT " + COLUMNS + " FROM gad_code_sequence"
            + " WHERE sequence_key = #{sequenceKey} AND sequence_scope = #{sequenceScope} LIMIT 1")
    GadCodeSequence selectByScope(@Param("sequenceKey") String sequenceKey,
                                  @Param("sequenceScope") String sequenceScope);

    /** 事务内锁定流水行（SELECT ... FOR UPDATE），并发生成编码必须走行锁。 */
    @Select("SELECT " + COLUMNS + " FROM gad_code_sequence"
            + " WHERE sequence_key = #{sequenceKey} AND sequence_scope = #{sequenceScope} LIMIT 1 FOR UPDATE")
    GadCodeSequence selectByScopeForUpdate(@Param("sequenceKey") String sequenceKey,
                                           @Param("sequenceScope") String sequenceScope);
}
