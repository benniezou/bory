package com.bory.gad.report.governance.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.report.governance.dto.ReportAccessAuditQuery;
import com.bory.gad.report.governance.dto.ReportAccessAuditRecordRequest;
import com.bory.gad.report.governance.vo.ReportAccessAuditVO;

/** 报表访问审计（gad_report_access_audit）服务：只追加，不提供修改/删除。 */
public interface IReportAccessAuditService {

    IPage<ReportAccessAuditVO> page(ReportAccessAuditQuery query);

    ReportAccessAuditVO detail(Long companyId, Long id);

    String record(ReportAccessAuditRecordRequest request, String rawKey);
}
