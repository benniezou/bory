package com.bory.crm.customer.mapper;

import java.time.LocalDateTime;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;
import com.bory.crm.customer.domain.CrmCustomerAddress;

public interface CrmCustomerAddressMapper extends BaseMapper<CrmCustomerAddress>
{
    @Update("UPDATE crm_customer_address SET is_default = 0, update_by = #{operatorId}, update_time = #{now} "
            + "WHERE company_id = #{companyId} AND customer_id = #{customerId} AND address_type = #{addressType} "
            + "AND del_flag = '0' AND address_status = 'ACTIVE' AND is_default = 1 AND id <> #{excludeId}")
    int clearDefault(@Param("companyId") Long companyId, @Param("customerId") Long customerId,
            @Param("addressType") String addressType, @Param("excludeId") Long excludeId,
            @Param("operatorId") Long operatorId, @Param("now") LocalDateTime now);
}
