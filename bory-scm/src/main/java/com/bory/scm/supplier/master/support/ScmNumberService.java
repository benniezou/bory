package com.bory.scm.supplier.master.support;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;

import org.springframework.stereotype.Component;
import com.bory.system.number.service.BusinessNumberService;

/**
 * SCM 业务编号发号封装：统一走编码中心，与业务保存同事务。
 */
@Component
public class ScmNumberService
{
    private final BusinessNumberService businessNumberService;

    public ScmNumberService(BusinessNumberService businessNumberService)
    {
        this.businessNumberService = businessNumberService;
    }

    public String next(String businessType, Long businessId)
    {
        Map<String, Object> context = new HashMap<>();
        context.put("businessDate", LocalDate.now());
        return businessNumberService.generate(businessType, context, businessId);
    }
}
