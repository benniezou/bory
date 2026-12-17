package com.bory.gad.report.governance.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.report.governance.dto.ReportPermissionGrantRequest;
import com.bory.gad.report.governance.dto.ReportPermissionQuery;
import com.bory.gad.report.governance.dto.ReportPermissionRevokeRequest;
import com.bory.gad.report.governance.vo.ReportPermissionVO;

/** 报表访问授权（gad_report_permission）服务：访问权限与数据范围分离，授予/撤销，无物理删除。 */
public interface IReportPermissionService {

    IPage<ReportPermissionVO> page(ReportPermissionQuery query);

    ReportPermissionVO detail(Long companyId, Long id);

    String grant(ReportPermissionGrantRequest request, String rawKey);

    void revoke(Long id, ReportPermissionRevokeRequest request, String rawKey);
}
