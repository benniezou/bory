package com.bory.crm.receivable.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import org.apache.ibatis.annotations.Param;
import com.bory.crm.receivable.domain.CrmCollectionFollowup;
import com.bory.crm.receivable.dto.CrmReceivableDtos;

public interface CrmCollectionFollowupMapper extends BaseMapper<CrmCollectionFollowup>
{
    IPage<CrmCollectionFollowup> selectFollowupPage(IPage<CrmCollectionFollowup> page,
            @Param("q") CrmReceivableDtos.CollectionFollowupQuery query, @Param("companyId") Long companyId);
}
