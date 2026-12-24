package com.bory.crm.receivable.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import org.apache.ibatis.annotations.Param;
import com.bory.crm.receivable.domain.CrmPaymentRecord;
import com.bory.crm.receivable.dto.CrmReceivableDtos;

public interface CrmPaymentRecordMapper extends BaseMapper<CrmPaymentRecord>
{
    IPage<CrmPaymentRecord> selectPaymentPage(IPage<CrmPaymentRecord> page,
            @Param("q") CrmReceivableDtos.PaymentQuery query, @Param("companyId") Long companyId);
}
