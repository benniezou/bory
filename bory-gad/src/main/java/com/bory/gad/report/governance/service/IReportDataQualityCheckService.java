package com.bory.gad.report.governance.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.report.governance.dto.ReportDataQualityCheckQuery;
import com.bory.gad.report.governance.dto.ReportDataQualityCheckRecordRequest;
import com.bory.gad.report.governance.vo.ReportDataQualityCheckVO;

/** 报表数据质量检查（gad_report_data_quality_check）服务：仅登记，不回写源业务数据。 */
public interface IReportDataQualityCheckService {

    IPage<ReportDataQualityCheckVO> page(ReportDataQualityCheckQuery query);

    ReportDataQualityCheckVO detail(Long companyId, Long id);

    String record(ReportDataQualityCheckRecordRequest request, String rawKey);
}
