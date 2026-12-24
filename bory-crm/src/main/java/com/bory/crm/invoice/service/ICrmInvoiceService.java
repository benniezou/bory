package com.bory.crm.invoice.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.crm.invoice.domain.CrmInvoiceApplication;
import com.bory.crm.invoice.domain.CrmInvoiceRelationSync;
import com.bory.crm.invoice.domain.CrmInvoiceSync;
import com.bory.crm.invoice.dto.CrmInvoiceDtos;
import com.bory.crm.invoice.vo.CrmInvoiceApplicationVO;
import com.bory.crm.invoice.vo.CrmInvoiceRelationSyncVO;
import com.bory.crm.invoice.vo.CrmInvoiceSyncVO;

/**
 * CRM-06 发票管理服务（开票申请/审批/ERP 发票与业务关联只读查询）。
 */
public interface ICrmInvoiceService
{
    IPage<CrmInvoiceApplicationVO> pageApplications(Page<CrmInvoiceApplication> page, CrmInvoiceDtos.Query query);

    CrmInvoiceApplicationVO getApplication(Long id);

    CrmInvoiceApplicationVO createApplication(CrmInvoiceDtos.SaveRequest request, Long operatorId);

    CrmInvoiceApplicationVO updateApplication(Long id, CrmInvoiceDtos.SaveRequest request, Long operatorId);

    CrmInvoiceApplicationVO submitApplication(Long id, CrmInvoiceDtos.SubmitRequest request, Long operatorId);

    CrmInvoiceApplicationVO approveApplication(Long id, CrmInvoiceDtos.ApproveRequest request, Long operatorId);

    CrmInvoiceApplicationVO rejectApplication(Long id, CrmInvoiceDtos.RejectRequest request, Long operatorId);

    IPage<CrmInvoiceSyncVO> pageSync(Page<CrmInvoiceSync> page, CrmInvoiceDtos.SyncQuery query);

    IPage<CrmInvoiceRelationSyncVO> pageRelations(Page<CrmInvoiceRelationSync> page,
            CrmInvoiceDtos.RelationQuery query);
}
