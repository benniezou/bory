package com.bory.crm.invoice.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Param;
import com.bory.crm.invoice.domain.CrmInvoiceApplicationItem;

public interface CrmInvoiceApplicationItemMapper extends BaseMapper<CrmInvoiceApplicationItem>
{
    /**
     * 明细唯一键 (application_id, line_no) 不含 del_flag，草稿重算前物理清理旧明细避免唯一键冲突。
     */
    int deleteByApplication(@Param("applicationId") Long applicationId, @Param("companyId") Long companyId);
}
