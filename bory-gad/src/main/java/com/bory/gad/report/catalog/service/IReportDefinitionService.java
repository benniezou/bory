package com.bory.gad.report.catalog.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.report.catalog.dto.ReportDefinitionNewVersionRequest;
import com.bory.gad.report.catalog.dto.ReportDefinitionPublishRequest;
import com.bory.gad.report.catalog.dto.ReportDefinitionQuery;
import com.bory.gad.report.catalog.dto.ReportDefinitionStatusRequest;
import com.bory.gad.report.catalog.dto.ReportDefinitionUpsertRequest;
import com.bory.gad.report.catalog.vo.ReportDefinitionVO;

/** 报表定义服务。 */
public interface IReportDefinitionService {

    IPage<ReportDefinitionVO> page(ReportDefinitionQuery query);

    ReportDefinitionVO detail(Long companyId, Long id);

    String create(ReportDefinitionUpsertRequest request, String rawKey);

    void update(Long id, ReportDefinitionUpsertRequest request, String rawKey);

    void changeStatus(Long companyId, Long id, ReportDefinitionStatusRequest request, String rawKey);

    String publish(Long companyId, Long id, ReportDefinitionPublishRequest request, String rawKey);

    String newVersion(Long companyId, Long id, ReportDefinitionNewVersionRequest request,
                      String rawKey);
}
