package com.bory.gad.report.snapshot.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.gad.report.snapshot.domain.ReportGroupSummaryBatch;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface ReportGroupSummaryBatchMapper extends BaseMapper<ReportGroupSummaryBatch> {

    /** 行锁读取集团汇总批次，用于状态流转 CAS 前校验。 */
    @Select("SELECT * FROM gad_report_group_summary_batch WHERE id = #{id} FOR UPDATE")
    ReportGroupSummaryBatch lockById(@Param("id") Long id);
}
