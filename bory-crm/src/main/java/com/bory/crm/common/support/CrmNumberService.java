package com.bory.crm.common.support;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;
import org.springframework.stereotype.Component;
import com.bory.system.number.service.BusinessNumberService;

/**
 * CRM 业务编号发号封装：统一走编码中心，与业务主表插入同事务。
 */
@Component
public class CrmNumberService
{
    private final BusinessNumberService businessNumberService;

    public CrmNumberService(BusinessNumberService businessNumberService)
    {
        this.businessNumberService = businessNumberService;
    }

    public String next(String businessType, Long businessId)
    {
        return next(businessType, businessId, LocalDate.now());
    }

    public String next(String businessType, Long businessId, LocalDate businessDate)
    {
        Map<String, Object> context = new HashMap<>();
        context.put("businessDate", businessDate == null ? LocalDate.now() : businessDate);
        return businessNumberService.generate(businessType, context, businessId);
    }
}
