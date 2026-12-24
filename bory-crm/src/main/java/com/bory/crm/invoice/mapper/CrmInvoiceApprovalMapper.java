package com.bory.crm.invoice.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Param;
import com.bory.crm.invoice.domain.CrmInvoiceApproval;

public interface CrmInvoiceApprovalMapper extends BaseMapper<CrmInvoiceApproval>
{
    /**
     * 查询申请当前最大审批轮次；无记录时返回 0。
     */
    int selectMaxApprovalRound(@Param("applicationId") Long applicationId, @Param("companyId") Long companyId);
}
