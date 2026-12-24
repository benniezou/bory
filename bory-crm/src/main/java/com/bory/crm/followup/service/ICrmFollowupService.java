package com.bory.crm.followup.service;

import java.util.List;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.crm.followup.domain.CrmCustomerActivity;
import com.bory.crm.followup.domain.CrmFollowupPlan;
import com.bory.crm.followup.dto.CrmFollowupDtos;
import com.bory.crm.followup.vo.CrmCustomerActivityVO;
import com.bory.crm.followup.vo.CrmFollowupPlanVO;
import com.bory.crm.followup.vo.CrmTimelineItemVO;

public interface ICrmFollowupService
{
    IPage<CrmFollowupPlanVO> pagePlans(Page<CrmFollowupPlan> page, CrmFollowupDtos.PlanQuery query);

    CrmFollowupPlanVO getPlan(Long id);

    CrmFollowupPlanVO createPlan(CrmFollowupDtos.PlanSaveRequest request, Long operatorId);

    CrmFollowupPlanVO updatePlan(Long id, CrmFollowupDtos.PlanSaveRequest request, Long operatorId);

    CrmFollowupPlanVO startPlan(Long id, Long operatorId);

    CrmFollowupPlanVO completePlan(Long id, CrmFollowupDtos.PlanCompleteRequest request, Long operatorId);

    CrmFollowupPlanVO cancelPlan(Long id, CrmFollowupDtos.PlanCancelRequest request, Long operatorId);

    IPage<CrmCustomerActivityVO> pageActivities(Page<CrmCustomerActivity> page, CrmFollowupDtos.ActivityQuery query);

    CrmCustomerActivityVO getActivity(Long id);

    CrmCustomerActivityVO createActivity(CrmFollowupDtos.ActivitySaveRequest request, Long operatorId);

    CrmCustomerActivityVO updateActivity(Long id, CrmFollowupDtos.ActivitySaveRequest request, Long operatorId);

    CrmCustomerActivityVO voidActivity(Long id, CrmFollowupDtos.VoidRequest request, Long operatorId);

    List<CrmTimelineItemVO> timeline(Long customerId, Integer limit);
}
