package com.bory.crm.followup.vo;

import java.time.LocalDateTime;
import com.fasterxml.jackson.annotation.JsonFormat;

public record CrmTimelineItemVO(
        String itemType,
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime occurredAt,
        CrmFollowupPlanVO plan,
        CrmCustomerActivityVO activity)
{
    public static final String TYPE_PLAN = "PLAN";
    public static final String TYPE_ACTIVITY = "ACTIVITY";

    public static CrmTimelineItemVO plan(CrmFollowupPlanVO plan)
    {
        return new CrmTimelineItemVO(TYPE_PLAN, plan.plannedStartAt(), plan, null);
    }

    public static CrmTimelineItemVO activity(CrmCustomerActivityVO activity)
    {
        return new CrmTimelineItemVO(TYPE_ACTIVITY, activity.activityStartAt(), null, activity);
    }

    public Long itemId()
    {
        if (plan != null)
        {
            return plan.id();
        }
        return activity != null ? activity.id() : null;
    }
}
