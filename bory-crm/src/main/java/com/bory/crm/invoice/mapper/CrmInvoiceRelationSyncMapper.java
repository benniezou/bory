package com.bory.crm.invoice.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import org.apache.ibatis.annotations.Param;
import com.bory.crm.invoice.domain.CrmInvoiceRelationSync;
import com.bory.crm.invoice.dto.CrmInvoiceDtos;

public interface CrmInvoiceRelationSyncMapper extends BaseMapper<CrmInvoiceRelationSync>
{
    IPage<CrmInvoiceRelationSync> selectRelationPage(IPage<CrmInvoiceRelationSync> page,
            @Param("q") CrmInvoiceDtos.RelationQuery query, @Param("companyId") Long companyId);
}
