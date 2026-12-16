package com.bory.gad.base.audit.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.base.audit.domain.GadOperationAudit;
import com.bory.gad.base.audit.dto.AuditQuery;
import com.bory.gad.base.audit.vo.OperationAuditVO;

/** GAD 公共操作审计服务：供其他业务模块直接调用 record 落审计，并提供分页查询。 */
public interface IOperationAuditService {

    Long record(GadOperationAudit log);

    IPage<OperationAuditVO> page(AuditQuery query);

    OperationAuditVO detail(Long companyId, Long id);
}
