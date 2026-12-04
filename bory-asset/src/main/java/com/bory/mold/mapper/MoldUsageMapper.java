package com.bory.mold.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.mold.domain.MoldUsage;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * 模具生产使用 Mapper（design §4.2.4）
 * <p>
 * 「同一模具仅一条 USING」由生成列 active_mold_id + uk_mold_active 在库端兜底，
 * 插入冲突由 Service 转成「该模具已被上模占用」业务异常。
 * 下模/冲销按下模固定锁序 **mold → usage** 使用 selectByIdForUpdate。
 * </p>
 *
 * @author bory
 * @date 2026-12-05
 */
@Mapper
public interface MoldUsageMapper extends BaseMapper<MoldUsage>
{
    /**
     * 下模/冲销锁使用记录行，必须在 @Transactional 方法内、且已锁 mold 之后调用。
     * <p>审计列另起别名回填：SELECT * 下 create_time/update_time 不会被自动映射到
     * BaseEntity 的 gmtCreate/gmtModified。生成列 active_mold_id 由 MyBatis 自动忽略。</p>
     */
    @Select("SELECT *, create_time AS gmt_create, update_time AS gmt_modified FROM mold_usage "
            + "WHERE id = #{id} AND del_flag = '0' FOR UPDATE")
    MoldUsage selectByIdForUpdate(@Param("id") Long id);
}
