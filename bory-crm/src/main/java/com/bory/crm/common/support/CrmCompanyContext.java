package com.bory.crm.common.support;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * CRM 业务归属公司上下文：服务端统一取值，不接受前端指定。
 */
@Component
public class CrmCompanyContext
{
    private final Long companyId;

    public CrmCompanyContext(@Value("${bory.crm.company-id:1}") Long companyId)
    {
        this.companyId = companyId;
    }

    public Long currentCompanyId()
    {
        return companyId;
    }
}
