package com.bory.crm.receivable.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import org.apache.ibatis.annotations.Param;
import com.bory.crm.receivable.domain.CrmReceivableSync;
import com.bory.crm.receivable.dto.CrmReceivableDtos;

/**
 * ERP 应收同步快照只读 Mapper：仅提供分页查询，不承载任何写入。
 */
public interface CrmReceivableSyncMapper extends BaseMapper<CrmReceivableSync>
{
    IPage<CrmReceivableSync> selectSyncPage(IPage<CrmReceivableSync> page,
            @Param("q") CrmReceivableDtos.ReceivableSyncQuery query, @Param("companyId") Long companyId);
}
