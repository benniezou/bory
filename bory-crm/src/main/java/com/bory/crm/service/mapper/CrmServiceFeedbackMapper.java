package com.bory.crm.service.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Param;
import com.bory.crm.service.domain.CrmServiceFeedback;

public interface CrmServiceFeedbackMapper extends BaseMapper<CrmServiceFeedback>
{
    /**
     * 查询当前服务单最大反馈序号（包含逻辑删除行，避免唯一键 (ticket_id, feedback_no) 冲突）。
     */
    int selectMaxFeedbackNo(@Param("ticketId") Long ticketId, @Param("companyId") Long companyId);
}
