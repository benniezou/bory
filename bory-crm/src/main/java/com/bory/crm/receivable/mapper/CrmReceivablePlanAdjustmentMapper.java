package com.bory.crm.receivable.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import org.apache.ibatis.annotations.Param;
import com.bory.crm.receivable.domain.CrmReceivablePlanAdjustment;
import com.bory.crm.receivable.dto.CrmReceivableDtos;

public interface CrmReceivablePlanAdjustmentMapper extends BaseMapper<CrmReceivablePlanAdjustment>
{
    IPage<CrmReceivablePlanAdjustment> selectAdjustmentPage(IPage<CrmReceivablePlanAdjustment> page,
            @Param("q") CrmReceivableDtos.AdjustmentQuery query, @Param("companyId") Long companyId);

    CrmReceivablePlanAdjustment selectForUpdate(@Param("id") Long id, @Param("companyId") Long companyId);
}
