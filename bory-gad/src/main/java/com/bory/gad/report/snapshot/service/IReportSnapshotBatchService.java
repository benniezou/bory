package com.bory.gad.report.snapshot.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.report.snapshot.dto.ReportSnapshotBatchActionRequest;
import com.bory.gad.report.snapshot.dto.ReportSnapshotBatchCreateRequest;
import com.bory.gad.report.snapshot.dto.ReportSnapshotBatchQuery;
import com.bory.gad.report.snapshot.vo.ReportSnapshotBatchVO;

/** 统计快照批次（gad_report_snapshot_batch）服务：仅提供查询/创建/完成/失败，无修改/删除。 */
public interface IReportSnapshotBatchService {

    IPage<ReportSnapshotBatchVO> page(ReportSnapshotBatchQuery query);

    ReportSnapshotBatchVO detail(Long companyId, Long id);

    String create(ReportSnapshotBatchCreateRequest request, String rawKey);

    void complete(Long companyId, Long id, ReportSnapshotBatchActionRequest request,
                  String rawKey);

    void fail(Long companyId, Long id, ReportSnapshotBatchActionRequest request, String rawKey);
}
