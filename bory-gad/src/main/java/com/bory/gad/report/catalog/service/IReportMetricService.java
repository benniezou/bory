package com.bory.gad.report.catalog.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.report.catalog.dto.ReportMetricQuery;
import com.bory.gad.report.catalog.dto.ReportMetricStatusRequest;
import com.bory.gad.report.catalog.dto.ReportMetricUpsertRequest;
import com.bory.gad.report.catalog.vo.ReportMetricVO;

/** 报表指标定义服务。 */
public interface IReportMetricService {

    IPage<ReportMetricVO> page(ReportMetricQuery query);

    ReportMetricVO detail(Long companyId, Long id);

    String create(ReportMetricUpsertRequest request, String rawKey);

    void update(Long id, ReportMetricUpsertRequest request, String rawKey);

    void changeStatus(Long companyId, Long id, ReportMetricStatusRequest request, String rawKey);
}
