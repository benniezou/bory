package com.bory.gad.report.run.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.gad.report.run.domain.ReportRunFile;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/** GAD报表运行结果文件 Mapper：停用以 lockById 行锁串行化，再配合 CAS 条件更新。 */
@Mapper
public interface ReportRunFileMapper extends BaseMapper<ReportRunFile> {

    @Select("SELECT * FROM gad_report_run_file WHERE id = #{id} FOR UPDATE")
    ReportRunFile lockById(@Param("id") Long id);
}
