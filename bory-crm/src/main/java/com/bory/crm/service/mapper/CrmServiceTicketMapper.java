package com.bory.crm.service.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import org.apache.ibatis.annotations.Param;
import com.bory.crm.service.domain.CrmServiceTicket;
import com.bory.crm.service.dto.CrmServiceDtos;

public interface CrmServiceTicketMapper extends BaseMapper<CrmServiceTicket>
{
    IPage<CrmServiceTicket> selectTicketPage(IPage<CrmServiceTicket> page,
            @Param("q") CrmServiceDtos.Query query, @Param("companyId") Long companyId);

    CrmServiceTicket selectForUpdate(@Param("id") Long id, @Param("companyId") Long companyId);
}
