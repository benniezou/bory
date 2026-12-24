package com.bory.gad.report.run.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.gad.report.run.domain.ReportRun;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/** GAD报表运行记录 Mapper：状态机流转以 lockById 行锁串行化，再配合 CAS 条件更新。 */
@Mapper
public interface ReportRunMapper extends BaseMapper<ReportRun> {

    @Select("SELECT * FROM gad_report_run WHERE id = #{id} FOR UPDATE")
    ReportRun lockById(@Param("id") Long id);
}
