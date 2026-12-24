package com.bory.crm.followup.vo;

import java.time.LocalDateTime;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.bory.crm.followup.domain.CrmFollowupPlan;

public record CrmFollowupPlanVO(
        Long id,
        String planNo,
        Long companyId,
        Long deptId,
        Long ownerEmployeeId,
        Long customerId,
        String customerName,
        Long contactId,
        Long sourceActivityId,
        String planType,
        String planTitle,
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime plannedStartAt,
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime plannedEndAt,
        Integer remindEnabled,
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime remindAt,
        String priority,
        String planContent,
        String planStatus,
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime startedAt,
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime completedAt,
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime cancelledAt,
        String cancelReason,
        String remarks,
        boolean overdue,
        Long createBy,
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime createTime,
        Long updateBy,
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime updateTime,
        Integer version)
{
    private static final String PENDING = "PENDING";
    private static final String IN_PROGRESS = "IN_PROGRESS";

    public static CrmFollowupPlanVO from(CrmFollowupPlan e)
    {
        return from(e, null);
    }

    public static CrmFollowupPlanVO from(CrmFollowupPlan e, String customerName)
    {
        if (e == null)
        {
            return null;
        }
        boolean overdue = isOverdue(e, LocalDateTime.now());
        return new CrmFollowupPlanVO(e.getId(), e.getPlanNo(), e.getCompanyId(), e.getDeptId(),
                e.getOwnerEmployeeId(), e.getCustomerId(), customerName, e.getContactId(), e.getSourceActivityId(),
                e.getPlanType(), e.getPlanTitle(), e.getPlannedStartAt(), e.getPlannedEndAt(), e.getRemindEnabled(),
                e.getRemindAt(), e.getPriority(), e.getPlanContent(), e.getPlanStatus(), e.getStartedAt(),
                e.getCompletedAt(), e.getCancelledAt(), e.getCancelReason(), e.getRemarks(), overdue, e.getCreateBy(),
                e.getCreateTime(), e.getUpdateBy(), e.getUpdateTime(), e.getVersion());
    }

    private static boolean isOverdue(CrmFollowupPlan e, LocalDateTime now)
    {
        if (!PENDING.equals(e.getPlanStatus()) && !IN_PROGRESS.equals(e.getPlanStatus()))
        {
            return false;
        }
        LocalDateTime due = e.getPlannedEndAt() != null ? e.getPlannedEndAt() : e.getPlannedStartAt();
        return due != null && due.isBefore(now);
    }
}
