package com.bory.crm.followup.vo;

import com.bory.crm.followup.domain.CrmCustomerActivityEmployee;

public record CrmActivityEmployeeVO(
        Long id,
        Long activityId,
        Long employeeId,
        String participantRole)
{
    public static CrmActivityEmployeeVO from(CrmCustomerActivityEmployee e)
    {
        if (e == null)
        {
            return null;
        }
        return new CrmActivityEmployeeVO(e.getId(), e.getActivityId(), e.getEmployeeId(), e.getParticipantRole());
    }
}
