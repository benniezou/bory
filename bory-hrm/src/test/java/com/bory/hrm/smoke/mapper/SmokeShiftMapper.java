package com.bory.hrm.smoke.mapper;

import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.hrm.smoke.domain.SmokeShift;

public interface SmokeShiftMapper extends BaseMapper<SmokeShift>
{
    @Select("SELECT VERSION()")
    String selectDbVersion();

    @Select("SELECT COUNT(*) FROM information_schema.tables WHERE table_schema = DATABASE() AND table_name = 'smoke_shift'")
    int countSmokeTable();

    @Select("SELECT create_by FROM smoke_shift WHERE id = #{id}")
    Long selectCreateByRaw(@Param("id") Long id);

    @Select("SELECT update_by FROM smoke_shift WHERE id = #{id}")
    Long selectUpdateByRaw(@Param("id") Long id);

    @Select("SELECT del_flag FROM smoke_shift WHERE id = #{id}")
    Integer selectDelFlagRaw(@Param("id") Long id);

    @Select("SELECT COUNT(*) FROM smoke_shift WHERE id = #{id}")
    int countRawById(@Param("id") Long id);

    @Select("SELECT @@sql_mode")
    String selectSqlMode();
}
