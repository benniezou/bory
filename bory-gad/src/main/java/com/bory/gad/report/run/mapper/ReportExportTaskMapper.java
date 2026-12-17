package com.bory.gad.report.run.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.gad.report.run.domain.ReportExportTask;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/** GAD报表导出任务 Mapper：状态机流转以 lockById 行锁串行化，再配合 CAS 条件更新。 */
@Mapper
public interface ReportExportTaskMapper extends BaseMapper<ReportExportTask> {

    @Select("SELECT * FROM gad_report_export_task WHERE id = #{id} FOR UPDATE")
    ReportExportTask lockById(@Param("id") Long id);
}
