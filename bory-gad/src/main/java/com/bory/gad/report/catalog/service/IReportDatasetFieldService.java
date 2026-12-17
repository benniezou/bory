package com.bory.gad.report.catalog.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.report.catalog.dto.ReportDatasetFieldQuery;
import com.bory.gad.report.catalog.dto.ReportDatasetFieldStatusRequest;
import com.bory.gad.report.catalog.dto.ReportDatasetFieldUpsertRequest;
import com.bory.gad.report.catalog.vo.ReportDatasetFieldVO;

/** 报表数据集字段（字段白名单）服务。 */
public interface IReportDatasetFieldService {

    IPage<ReportDatasetFieldVO> page(ReportDatasetFieldQuery query);

    ReportDatasetFieldVO detail(Long companyId, Long id);

    String create(ReportDatasetFieldUpsertRequest request, String rawKey);

    void update(Long id, ReportDatasetFieldUpsertRequest request, String rawKey);

    void changeStatus(Long companyId, Long id, ReportDatasetFieldStatusRequest request, String rawKey);
}
