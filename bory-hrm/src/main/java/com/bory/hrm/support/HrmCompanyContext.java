package com.bory.hrm.support;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** V1 单公司上下文：公司来自配置，写入口不接受前端 companyId（spec §3.5）。 */
@Component
public class HrmCompanyContext {

    private final Long companyId;

    public HrmCompanyContext(@Value("${bory.hrm.company-id:1}") Long companyId) {
        this.companyId = companyId;
    }

    public Long getCompanyId() {
        return companyId;
    }
}
