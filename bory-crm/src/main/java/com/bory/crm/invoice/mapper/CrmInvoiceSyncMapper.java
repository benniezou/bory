package com.bory.crm.invoice.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import org.apache.ibatis.annotations.Param;
import com.bory.crm.invoice.domain.CrmInvoiceSync;
import com.bory.crm.invoice.dto.CrmInvoiceDtos;

public interface CrmInvoiceSyncMapper extends BaseMapper<CrmInvoiceSync>
{
    IPage<CrmInvoiceSync> selectSyncPage(IPage<CrmInvoiceSync> page,
            @Param("q") CrmInvoiceDtos.SyncQuery query, @Param("companyId") Long companyId);
}
