package com.bory.fms.gl.mapper;

import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.fms.gl.domain.GlPeriod;

public interface GlPeriodMapper extends BaseMapper<GlPeriod>
{
    /** 锁定期间行：过账/冲销/结账共用，串行化同一期间的余额写入 */
    @Select("SELECT * FROM fm_gl_period WHERE id = #{id} FOR UPDATE")
    GlPeriod selectForUpdate(@Param("id") Long id);
}
