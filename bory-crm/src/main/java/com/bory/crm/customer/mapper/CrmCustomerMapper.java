package com.bory.crm.customer.mapper;

import java.time.LocalDateTime;
import java.util.List;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import com.bory.crm.customer.domain.CrmCustomer;
import com.bory.crm.customer.dto.CrmCustomerDtos;
import com.bory.crm.customer.vo.CrmCustomerOptionVO;

public interface CrmCustomerMapper extends BaseMapper<CrmCustomer>
{
    IPage<CrmCustomer> selectCustomerPage(IPage<CrmCustomer> page, @Param("q") CrmCustomerDtos.Query query,
            @Param("companyId") Long companyId);

    List<CrmCustomerOptionVO> selectCustomerOptions(@Param("q") CrmCustomerDtos.Query query,
            @Param("companyId") Long companyId);

    @Select("SELECT * FROM crm_customer WHERE id = #{id} AND company_id = #{companyId} AND del_flag = '0' FOR UPDATE")
    CrmCustomer selectForUpdate(@Param("id") Long id, @Param("companyId") Long companyId);

    @Update("UPDATE crm_customer SET last_activity_at = #{activityTime}, update_by = #{operatorId}, update_time = NOW(3) "
            + "WHERE id = #{customerId} AND company_id = #{companyId} AND del_flag = '0' "
            + "AND (last_activity_at IS NULL OR last_activity_at < #{activityTime})")
    int touchLastActivity(@Param("customerId") Long customerId, @Param("companyId") Long companyId,
            @Param("activityTime") LocalDateTime activityTime, @Param("operatorId") Long operatorId);
}
