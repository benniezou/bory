package com.bory.crm.receivable.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import org.apache.ibatis.annotations.Param;
import com.bory.crm.receivable.domain.CrmReceiptSync;
import com.bory.crm.receivable.dto.CrmReceivableDtos;

/**
 * ERP 到账同步快照只读 Mapper：仅提供分页查询，不承载任何写入。
 */
public interface CrmReceiptSyncMapper extends BaseMapper<CrmReceiptSync>
{
    IPage<CrmReceiptSync> selectReceiptPage(IPage<CrmReceiptSync> page,
            @Param("q") CrmReceivableDtos.ReceiptSyncQuery query, @Param("companyId") Long companyId);
}
