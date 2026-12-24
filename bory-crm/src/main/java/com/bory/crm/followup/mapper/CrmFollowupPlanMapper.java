package com.bory.crm.followup.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import org.apache.ibatis.annotations.Param;
import com.bory.crm.followup.domain.CrmFollowupPlan;
import com.bory.crm.followup.dto.CrmFollowupDtos;

public interface CrmFollowupPlanMapper extends BaseMapper<CrmFollowupPlan>
{
    IPage<CrmFollowupPlan> selectPlanPage(IPage<CrmFollowupPlan> page,
            @Param("q") CrmFollowupDtos.PlanQuery query, @Param("companyId") Long companyId);
}
