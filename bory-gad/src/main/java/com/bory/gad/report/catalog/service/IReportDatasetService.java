package com.bory.gad.report.catalog.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.report.catalog.dto.ReportDatasetQuery;
import com.bory.gad.report.catalog.dto.ReportDatasetStatusRequest;
import com.bory.gad.report.catalog.dto.ReportDatasetUpsertRequest;
import com.bory.gad.report.catalog.vo.ReportDatasetVO;

/** 报表数据集服务。 */
public interface IReportDatasetService {

    IPage<ReportDatasetVO> page(ReportDatasetQuery query);

    ReportDatasetVO detail(Long companyId, Long id);

    String create(ReportDatasetUpsertRequest request, String rawKey);

    void update(Long id, ReportDatasetUpsertRequest request, String rawKey);

    void changeStatus(Long companyId, Long id, ReportDatasetStatusRequest request, String rawKey);
}
