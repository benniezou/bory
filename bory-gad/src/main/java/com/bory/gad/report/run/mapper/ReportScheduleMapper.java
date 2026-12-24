package com.bory.gad.report.run.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.gad.report.run.domain.ReportSchedule;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/** GAD报表定时运行计划 Mapper：编辑/状态流转以 lockById 行锁串行化，再配合 CAS 条件更新。 */
@Mapper
public interface ReportScheduleMapper extends BaseMapper<ReportSchedule> {

    @Select("SELECT * FROM gad_report_schedule WHERE id = #{id} FOR UPDATE")
    ReportSchedule lockById(@Param("id") Long id);
}
