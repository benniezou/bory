package com.bory.gad.report.snapshot.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.gad.report.snapshot.domain.ReportSnapshotBatch;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface ReportSnapshotBatchMapper extends BaseMapper<ReportSnapshotBatch> {

    /** 行锁读取快照批次，用于状态流转 CAS 前校验。 */
    @Select("SELECT * FROM gad_report_snapshot_batch WHERE id = #{id} FOR UPDATE")
    ReportSnapshotBatch lockById(@Param("id") Long id);
}
