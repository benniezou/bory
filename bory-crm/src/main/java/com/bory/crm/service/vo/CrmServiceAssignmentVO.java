package com.bory.crm.service.vo;

import java.time.LocalDateTime;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.bory.crm.service.domain.CrmServiceAssignment;

public record CrmServiceAssignmentVO(
        Long id,
        Long companyId,
        Long ticketId,
        Integer assignmentNo,
        Long fromEmployeeId,
        Long toEmployeeId,
        Long fromDeptId,
        Long toDeptId,
        String assignmentReason,
        Long assignedBy,
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime assignedAt,
        Long createBy,
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime createTime,
        Long updateBy,
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime updateTime)
{
    public static CrmServiceAssignmentVO from(CrmServiceAssignment e)
    {
        if (e == null)
        {
            return null;
        }
        return new CrmServiceAssignmentVO(e.getId(), e.getCompanyId(), e.getTicketId(), e.getAssignmentNo(),
                e.getFromEmployeeId(), e.getToEmployeeId(), e.getFromDeptId(), e.getToDeptId(),
                e.getAssignmentReason(), e.getAssignedBy(), e.getAssignedAt(), e.getCreateBy(), e.getCreateTime(),
                e.getUpdateBy(), e.getUpdateTime());
    }
}
