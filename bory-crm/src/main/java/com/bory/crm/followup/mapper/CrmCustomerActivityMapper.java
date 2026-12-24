package com.bory.crm.followup.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import com.bory.crm.followup.domain.CrmCustomerActivity;
import com.bory.crm.followup.dto.CrmFollowupDtos;

public interface CrmCustomerActivityMapper extends BaseMapper<CrmCustomerActivity>
{
    IPage<CrmCustomerActivity> selectActivityPage(IPage<CrmCustomerActivity> page,
            @Param("q") CrmFollowupDtos.ActivityQuery query, @Param("companyId") Long companyId);

    @Select("SELECT COUNT(1) FROM crm_customer_activity WHERE followup_plan_id = #{planId} "
            + "AND company_id = #{companyId} AND activity_status = 'NORMAL' AND del_flag = '0'")
    int countNormalByPlan(@Param("planId") Long planId, @Param("companyId") Long companyId);
}
