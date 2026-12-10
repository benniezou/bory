package com.bory.fms.mapper;

import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.fms.domain.FmGlPeriod;

public interface FmGlPeriodMapper extends BaseMapper<FmGlPeriod>
{
    /** 锁定期间行：过账/冲销/结账共用，串行化同一期间的余额写入 */
    @Select("SELECT * FROM fm_gl_period WHERE id = #{id} FOR UPDATE")
    FmGlPeriod selectForUpdate(@Param("id") Long id);
}
