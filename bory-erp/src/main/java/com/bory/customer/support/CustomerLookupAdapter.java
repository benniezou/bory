package com.bory.customer.support;

import com.bory.pm.service.CustomerLookup;
import com.bory.sales.crm.dto.SalesCrmCustomer;
import com.bory.sales.crm.mapper.SalesCrmMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/**
 * 客户主档只读端口的客户域实现
 * <p>
 * 供 bory-plm 项目域以依赖反转方式读取客户编码/名称快照，避免 plm 直接依赖 bory-erp。
 * </p>
 *
 * @author bory
 * @date 2026-12-16
 */
@Service
public class CustomerLookupAdapter implements CustomerLookup
{
    private final SalesCrmMapper salesCrmMapper;
    private final Long companyId;

    public CustomerLookupAdapter(SalesCrmMapper salesCrmMapper,
            @Value("${bory.crm.company-id:1}") Long companyId)
    {
        this.salesCrmMapper = salesCrmMapper;
        this.companyId = companyId;
    }

    @Override
    public CustomerSnapshot findById(Long customerId)
    {
        if (customerId == null)
        {
            return null;
        }
        SalesCrmCustomer customer = salesCrmMapper.selectCustomerById(companyId, customerId);
        if (customer == null)
        {
            return null;
        }
        return new CustomerSnapshot(customer.getId(), customer.getCustomerCode(), customer.getCustomerName());
    }
}
