package com.bory.gad.report.catalog.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.report.catalog.dto.ReportDefinitionVersionQuery;
import com.bory.gad.report.catalog.vo.ReportDefinitionVersionVO;

/** 报表版本历史查询服务（append-only 快照，只提供查询）。 */
public interface IReportDefinitionVersionService {

    IPage<ReportDefinitionVersionVO> page(ReportDefinitionVersionQuery query);

    ReportDefinitionVersionVO detail(Long companyId, Long id);
}
