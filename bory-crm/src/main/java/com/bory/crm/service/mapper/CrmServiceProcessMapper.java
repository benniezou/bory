package com.bory.crm.service.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Param;
import com.bory.crm.service.domain.CrmServiceProcess;

public interface CrmServiceProcessMapper extends BaseMapper<CrmServiceProcess>
{
    /**
     * 查询当前服务单最大处理序号（包含逻辑删除行，避免唯一键 (ticket_id, process_no) 冲突）。
     */
    int selectMaxProcessNo(@Param("ticketId") Long ticketId, @Param("companyId") Long companyId);
}
