package com.bory.mold.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.mold.domain.Mold;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

/**
 * 模具主档 Mapper
 * <p>
 * 状态列只允许经 {@code updateStatusCas}（由 MoldStateServiceImpl 独占调用）变更，
 * 本接口不暴露通用 updateStatus，防止绕过状态机。
 * </p>
 *
 * @author bory
 * @date 2026-12-05
 */
@Mapper
public interface MoldMapper extends BaseMapper<Mold>
{
    /**
     * 状态/寿命变更前锁模具行，必须在 @Transactional 方法内调用。
     * <p>审计列另起别名回填：SELECT * 下 create_time/update_time 不会被自动映射到
     * BaseEntity 的 gmtCreate/gmtModified。生成列 mold_code_active 由 MyBatis 自动忽略。</p>
     */
    @Select("SELECT *, create_time AS gmt_create, update_time AS gmt_modified FROM mold WHERE id = #{id} AND del_flag = '0' FOR UPDATE")
    Mold selectByIdForUpdate(@Param("id") Long id);

    /**
     * 编号唯一性预检：查生成列 mold_code_active（软删后为 NULL，编号可复用）。
     */
    @Select("SELECT COUNT(*) FROM mold WHERE mold_code_active = #{moldCode}")
    long countByActiveMoldCode(@Param("moldCode") String moldCode);

    /**
     * 状态 CAS：where 条件带上原状态，rows=0 即表示已被并发改动或行已删除。
     */
    @Update("UPDATE mold SET status = #{target}, update_by = #{operator}, update_time = now() "
            + "WHERE id = #{id} AND status = #{from} AND del_flag = '0'")
    int updateStatusCas(@Param("id") Long id, @Param("from") String from,
            @Param("target") String target, @Param("operator") String operator);

    /**
     * 当前占用中的使用记录数（删除守卫：有 USING 不允许删除）。
     */
    @Select("SELECT COUNT(*) FROM mold_usage WHERE mold_id = #{moldId} AND status = 'USING' AND del_flag = '0'")
    long countActiveUsage(@Param("moldId") Long moldId);
}
