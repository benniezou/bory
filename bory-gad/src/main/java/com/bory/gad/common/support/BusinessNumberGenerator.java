package com.bory.gad.common.support;

import com.bory.common.exception.ServiceException;
import com.bory.system.number.service.BusinessNumberService;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.util.HashMap;
import java.util.Map;

/**
 * 业务编号取号：统一走平台编码引擎（sys_number_rule），业务代码不自己拼号段。
 *
 * <p>与调用方同事务：主表插入失败时流水一并回滚，允许出现空号但不出现重号。
 * 规则缺失时直接失败，不能退化成随机号——编号是业务可读的对外标识。
 */
@Component
public class BusinessNumberGenerator {

    private final ObjectProvider<BusinessNumberService> numberServiceProvider;

    public BusinessNumberGenerator(ObjectProvider<BusinessNumberService> numberServiceProvider) {
        this.numberServiceProvider = numberServiceProvider;
    }

    public String next(String businessType, Long businessId) {
        return next(businessType, businessId, null);
    }

    /** @param companyCode 仅当规则按公司分流水时需要 */
    public String next(String businessType, Long businessId, String companyCode) {
        BusinessNumberService service = numberServiceProvider.getIfAvailable();
        if (service == null) {
            throw new ServiceException("统一编码服务未接入，无法生成" + businessType + "编号");
        }
        Map<String, Object> context = new HashMap<String, Object>();
        if (StringUtils.hasText(companyCode)) {
            context.put("companyCode", companyCode);
        }
        String number = service.generate(businessType, context, businessId);
        if (!StringUtils.hasText(number)) {
            throw new ServiceException("统一编码服务返回空编号");
        }
        return number;
    }
}
