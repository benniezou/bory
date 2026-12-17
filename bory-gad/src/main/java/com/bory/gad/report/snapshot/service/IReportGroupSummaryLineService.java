package com.bory.gad.report.snapshot.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.report.snapshot.dto.ReportGroupSummaryLineAppendRequest;
import com.bory.gad.report.snapshot.dto.ReportGroupSummaryLineQuery;
import com.bory.gad.report.snapshot.vo.ReportGroupSummaryLineVO;

import java.util.List;

/** 集团汇总明细（gad_report_group_summary_line）服务：仅追加，按币种分列/折算视图分离。 */
public interface IReportGroupSummaryLineService {

    IPage<ReportGroupSummaryLineVO> page(ReportGroupSummaryLineQuery query);

    ReportGroupSummaryLineVO detail(Long companyId, Long id);

    List<String> append(ReportGroupSummaryLineAppendRequest request, String rawKey);
}
