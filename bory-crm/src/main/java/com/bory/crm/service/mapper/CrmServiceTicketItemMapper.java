package com.bory.crm.service.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Param;
import com.bory.crm.service.domain.CrmServiceTicketItem;

public interface CrmServiceTicketItemMapper extends BaseMapper<CrmServiceTicketItem>
{
    /**
     * 物理删除问题明细：唯一键 (ticket_id, line_no) 不含 del_flag，编辑替换明细时需先物理清理旧行。
     */
    int deleteByTicket(@Param("ticketId") Long ticketId, @Param("companyId") Long companyId);
}
