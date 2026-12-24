package com.bory.sales.crm.mapper;

import java.math.BigDecimal;
import java.util.List;
import org.apache.ibatis.annotations.Param;
import com.bory.customer.contract.domain.vo.ContractLineOption;
import com.bory.sales.crm.dto.SalesCrmAddress;
import com.bory.sales.crm.dto.SalesCrmContact;
import com.bory.sales.crm.dto.SalesCrmContract;
import com.bory.sales.crm.dto.SalesCrmContractLine;
import com.bory.sales.crm.dto.SalesCrmCustomer;

public interface SalesCrmMapper
{
    SalesCrmCustomer selectCustomerById(@Param("companyId") Long companyId, @Param("id") Long id);

    SalesCrmCustomer selectCustomerByCode(@Param("companyId") Long companyId,
            @Param("customerCode") String customerCode);

    SalesCrmAddress selectDefaultShippingAddress(@Param("companyId") Long companyId,
            @Param("customerId") Long customerId);

    SalesCrmContact selectPrimaryContact(@Param("companyId") Long companyId,
            @Param("customerId") Long customerId);

    List<ContractLineOption> selectActiveLineOptions(@Param("companyId") Long companyId,
            @Param("customerId") Long customerId, @Param("materialId") Long materialId);

    BigDecimal sumOrderedQtyReadOnly(@Param("contractLineId") Long contractLineId);

    BigDecimal sumOrderedQtyForUpdate(@Param("contractLineId") Long contractLineId);

    SalesCrmContractLine selectContractLineForUpdate(@Param("companyId") Long companyId,
            @Param("lineId") Long lineId);

    SalesCrmContract selectContractById(@Param("companyId") Long companyId, @Param("id") Long id);
}
