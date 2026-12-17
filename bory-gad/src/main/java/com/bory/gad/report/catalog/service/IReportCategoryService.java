package com.bory.gad.report.catalog.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.report.catalog.dto.ReportCategoryQuery;
import com.bory.gad.report.catalog.dto.ReportCategoryStatusRequest;
import com.bory.gad.report.catalog.dto.ReportCategoryUpsertRequest;
import com.bory.gad.report.catalog.vo.ReportCategoryVO;

/** 报表分类服务。 */
public interface IReportCategoryService {

    IPage<ReportCategoryVO> page(ReportCategoryQuery query);

    ReportCategoryVO detail(Long companyId, Long id);

    String create(ReportCategoryUpsertRequest request, String rawKey);

    void update(Long id, ReportCategoryUpsertRequest request, String rawKey);

    void changeStatus(Long companyId, Long id, ReportCategoryStatusRequest request, String rawKey);
}
