package com.bory.crm.followup.vo;

import com.bory.crm.followup.domain.CrmCustomerActivityContact;

public record CrmActivityContactVO(
        Long id,
        Long activityId,
        Long contactId,
        String participantRole,
        Integer isPrimary)
{
    public static CrmActivityContactVO from(CrmCustomerActivityContact e)
    {
        if (e == null)
        {
            return null;
        }
        return new CrmActivityContactVO(e.getId(), e.getActivityId(), e.getContactId(), e.getParticipantRole(),
                e.getIsPrimary());
    }
}
