package com.bory.gad.report.run.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.report.run.dto.ReportScheduleQuery;
import com.bory.gad.report.run.dto.ReportScheduleStatusRequest;
import com.bory.gad.report.run.dto.ReportScheduleUpsertRequest;
import com.bory.gad.report.run.vo.ReportScheduleVO;

/** 报表定时运行计划服务。 */
public interface IReportScheduleService {

    IPage<ReportScheduleVO> page(ReportScheduleQuery query);

    ReportScheduleVO detail(Long companyId, Long id);

    String create(ReportScheduleUpsertRequest request, String rawKey);

    void update(Long id, ReportScheduleUpsertRequest request, String rawKey);

    void changeStatus(Long companyId, Long id, ReportScheduleStatusRequest request, String rawKey);
}
