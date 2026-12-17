package com.bory.gad.report.run.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.report.run.dto.ReportRunFileActionRequest;
import com.bory.gad.report.run.dto.ReportRunFileBindRequest;
import com.bory.gad.report.run.dto.ReportRunFileQuery;
import com.bory.gad.report.run.vo.ReportRunFileVO;

/** 报表运行结果文件服务。 */
public interface IReportRunFileService {

    IPage<ReportRunFileVO> page(ReportRunFileQuery query);

    ReportRunFileVO detail(Long companyId, Long id);

    String bind(ReportRunFileBindRequest request, String rawKey);

    void invalidate(Long companyId, Long id, ReportRunFileActionRequest request, String rawKey);
}
