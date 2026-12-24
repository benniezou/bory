package com.bory.crm.service.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Param;
import com.bory.crm.service.domain.CrmServiceAssignment;

public interface CrmServiceAssignmentMapper extends BaseMapper<CrmServiceAssignment>
{
    /**
     * 查询当前服务单最大分派序号（包含逻辑删除行，避免唯一键 (ticket_id, assignment_no) 冲突）。
     */
    int selectMaxAssignmentNo(@Param("ticketId") Long ticketId, @Param("companyId") Long companyId);
}
