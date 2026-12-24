package com.bory.crm.invoice.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import org.apache.ibatis.annotations.Param;
import com.bory.crm.invoice.domain.CrmInvoiceApplication;
import com.bory.crm.invoice.dto.CrmInvoiceDtos;
import com.bory.crm.invoice.support.CrmInvoiceAccessScope;
import com.bory.crm.invoice.support.CrmInvoiceContractRef;
import com.bory.crm.invoice.support.CrmInvoiceCustomerRef;

public interface CrmInvoiceApplicationMapper extends BaseMapper<CrmInvoiceApplication>
{
    IPage<CrmInvoiceApplication> selectApplicationPage(IPage<CrmInvoiceApplication> page,
            @Param("q") CrmInvoiceDtos.Query query, @Param("companyId") Long companyId);

    /**
     * 提交/审批/驳回时锁定申请行，防止并发状态流转。
     */
    CrmInvoiceApplication selectForUpdate(@Param("id") Long id, @Param("companyId") Long companyId);

    /**
     * 查询申请单条数据范围归属（合同负责人/部门优先，客户兜底）。
     */
    CrmInvoiceAccessScope selectAccessScope(@Param("id") Long id, @Param("companyId") Long companyId);

    /**
     * 跨模块只读客户校验/快照引用。
     */
    CrmInvoiceCustomerRef selectCustomerRef(@Param("customerId") Long customerId,
            @Param("companyId") Long companyId);

    /**
     * 跨模块只读合同校验/归属引用。
     */
    CrmInvoiceContractRef selectContractRef(@Param("contractId") Long contractId,
            @Param("companyId") Long companyId);
}
