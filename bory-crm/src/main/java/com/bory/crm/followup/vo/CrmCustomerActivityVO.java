package com.bory.crm.followup.vo;

import java.time.LocalDateTime;
import java.util.List;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.bory.crm.followup.domain.CrmCustomerActivity;

public record CrmCustomerActivityVO(
        Long id,
        String activityNo,
        Long companyId,
        Long deptId,
        Long ownerEmployeeId,
        Long customerId,
        String customerName,
        Long followupPlanId,
        String activityType,
        String activityDirection,
        String subject,
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime activityStartAt,
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime activityEndAt,
        Integer durationMinutes,
        String activityLocation,
        String activityContent,
        String activityResult,
        String nextAction,
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime nextFollowupAt,
        String activityStatus,
        String voidReason,
        Long createBy,
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime createTime,
        Long updateBy,
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime updateTime,
        Integer version,
        List<CrmActivityContactVO> contacts,
        List<CrmActivityEmployeeVO> employees)
{
    public static CrmCustomerActivityVO from(CrmCustomerActivity e)
    {
        return from(e, null, List.of(), List.of());
    }

    public static CrmCustomerActivityVO from(CrmCustomerActivity e, String customerName,
            List<CrmActivityContactVO> contacts, List<CrmActivityEmployeeVO> employees)
    {
        if (e == null)
        {
            return null;
        }
        return new CrmCustomerActivityVO(e.getId(), e.getActivityNo(), e.getCompanyId(), e.getDeptId(),
                e.getOwnerEmployeeId(), e.getCustomerId(), customerName, e.getFollowupPlanId(), e.getActivityType(),
                e.getActivityDirection(), e.getSubject(), e.getActivityStartAt(), e.getActivityEndAt(),
                e.getDurationMinutes(), e.getActivityLocation(), e.getActivityContent(), e.getActivityResult(),
                e.getNextAction(), e.getNextFollowupAt(), e.getActivityStatus(), e.getVoidReason(), e.getCreateBy(),
                e.getCreateTime(), e.getUpdateBy(), e.getUpdateTime(), e.getVersion(),
                contacts == null ? List.of() : contacts, employees == null ? List.of() : employees);
    }
}
