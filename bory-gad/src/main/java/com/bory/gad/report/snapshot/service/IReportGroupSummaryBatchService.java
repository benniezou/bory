package com.bory.gad.report.snapshot.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.report.snapshot.dto.ReportGroupSummaryBatchActionRequest;
import com.bory.gad.report.snapshot.dto.ReportGroupSummaryBatchCreateRequest;
import com.bory.gad.report.snapshot.dto.ReportGroupSummaryBatchQuery;
import com.bory.gad.report.snapshot.vo.ReportGroupSummaryBatchVO;

/** 集团报表汇总批次（gad_report_group_summary_batch）服务：集团级汇总，无公司列，无修改/删除。 */
public interface IReportGroupSummaryBatchService {

    IPage<ReportGroupSummaryBatchVO> page(ReportGroupSummaryBatchQuery query);

    ReportGroupSummaryBatchVO detail(Long id);

    String create(ReportGroupSummaryBatchCreateRequest request, String rawKey);

    void complete(Long id, ReportGroupSummaryBatchActionRequest request, String rawKey);

    void fail(Long id, ReportGroupSummaryBatchActionRequest request, String rawKey);
}
