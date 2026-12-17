package com.bory.gad.report.snapshot.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.report.snapshot.dto.ReportSnapshotDataAppendRequest;
import com.bory.gad.report.snapshot.dto.ReportSnapshotDataQuery;
import com.bory.gad.report.snapshot.vo.ReportSnapshotDataVO;

import java.util.List;

/** 统计快照明细（gad_report_snapshot_data）服务：仅追加，追加后不可修改/删除。 */
public interface IReportSnapshotDataService {

    IPage<ReportSnapshotDataVO> page(ReportSnapshotDataQuery query);

    ReportSnapshotDataVO detail(Long companyId, Long id);

    List<String> append(ReportSnapshotDataAppendRequest request, String rawKey);
}
