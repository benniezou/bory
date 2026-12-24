package com.bory.crm.customer.mapper;

import java.time.LocalDateTime;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;
import com.bory.crm.customer.domain.CrmCustomerContact;

public interface CrmCustomerContactMapper extends BaseMapper<CrmCustomerContact>
{
    @Update("UPDATE crm_customer_contact SET is_primary = 0, update_by = #{operatorId}, update_time = #{now} "
            + "WHERE company_id = #{companyId} AND customer_id = #{customerId} AND del_flag = '0' "
            + "AND contact_status = 'ACTIVE' AND is_primary = 1 AND id <> #{excludeId}")
    int clearPrimary(@Param("companyId") Long companyId, @Param("customerId") Long customerId,
            @Param("excludeId") Long excludeId, @Param("operatorId") Long operatorId,
            @Param("now") LocalDateTime now);
}
