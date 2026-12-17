package com.bory.gad.report.run.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.report.run.dto.ReportRunActionRequest;
import com.bory.gad.report.run.dto.ReportRunCreateRequest;
import com.bory.gad.report.run.dto.ReportRunQuery;
import com.bory.gad.report.run.vo.ReportRunVO;

/** 报表运行记录服务。 */
public interface IReportRunService {

    IPage<ReportRunVO> page(ReportRunQuery query);

    ReportRunVO detail(Long companyId, Long id);

    String create(ReportRunCreateRequest request, String rawKey);

    void start(Long companyId, Long id, ReportRunActionRequest request, String rawKey);

    void complete(Long companyId, Long id, ReportRunActionRequest request, String rawKey);

    void fail(Long companyId, Long id, ReportRunActionRequest request, String rawKey);

    void cancel(Long companyId, Long id, ReportRunActionRequest request, String rawKey);
}
