package com.bory.crm.receivable.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import org.apache.ibatis.annotations.Param;
import com.bory.crm.receivable.domain.CrmReceiptAllocationSync;
import com.bory.crm.receivable.dto.CrmReceivableDtos;

/**
 * ERP 到账分配同步快照只读 Mapper：仅提供分页查询，不承载任何写入。
 */
public interface CrmReceiptAllocationSyncMapper extends BaseMapper<CrmReceiptAllocationSync>
{
    IPage<CrmReceiptAllocationSync> selectAllocationPage(IPage<CrmReceiptAllocationSync> page,
            @Param("q") CrmReceivableDtos.ReceiptAllocationSyncQuery query, @Param("companyId") Long companyId);
}
