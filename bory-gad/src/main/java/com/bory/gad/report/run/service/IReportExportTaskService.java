package com.bory.gad.report.run.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.report.run.dto.ReportExportTaskActionRequest;
import com.bory.gad.report.run.dto.ReportExportTaskCreateRequest;
import com.bory.gad.report.run.dto.ReportExportTaskQuery;
import com.bory.gad.report.run.vo.ReportExportTaskVO;

/** 报表导出任务服务。 */
public interface IReportExportTaskService {

    IPage<ReportExportTaskVO> page(ReportExportTaskQuery query);

    ReportExportTaskVO detail(Long companyId, Long id);

    String create(ReportExportTaskCreateRequest request, String rawKey);

    void start(Long companyId, Long id, ReportExportTaskActionRequest request, String rawKey);

    void complete(Long companyId, Long id, ReportExportTaskActionRequest request, String rawKey);

    void fail(Long companyId, Long id, ReportExportTaskActionRequest request, String rawKey);

    void cancel(Long companyId, Long id, ReportExportTaskActionRequest request, String rawKey);

    void expire(Long companyId, Long id, ReportExportTaskActionRequest request, String rawKey);
}
