package com.bory.crm.contract.service;

import java.util.List;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.crm.contract.domain.CrmContract;
import com.bory.crm.contract.dto.CrmContractDtos;
import com.bory.crm.contract.vo.CrmContractChangeVO;
import com.bory.crm.contract.vo.CrmContractDetailVO;
import com.bory.crm.contract.vo.CrmContractLineOptionVO;
import com.bory.crm.contract.vo.CrmContractQuoteVersionVO;
import com.bory.crm.contract.vo.CrmContractVO;

/**
 * CRM-04 销售合同服务。
 */
public interface ICrmContractService
{
    IPage<CrmContractVO> page(Page<CrmContract> page, CrmContractDtos.Query query);

    CrmContractDetailVO get(Long id);

    List<CrmContractLineOptionVO> lineOptions(Long customerId, Long materialId);

    CrmContractDetailVO create(CrmContractDtos.CreateRequest request, Long operatorId);

    CrmContractDetailVO createFromQuoteVersion(CrmContractDtos.FromQuoteVersionRequest request, Long operatorId);

    CrmContractDetailVO update(Long id, CrmContractDtos.UpdateRequest request, Long operatorId);

    CrmContractDetailVO submit(Long id, CrmContractDtos.SubmitRequest request, Long operatorId);

    CrmContractDetailVO approve(Long id, CrmContractDtos.ApproveRequest request, Long operatorId);

    CrmContractDetailVO reject(Long id, CrmContractDtos.RejectRequest request, Long operatorId);

    CrmContractDetailVO activate(Long id, CrmContractDtos.ActivateRequest request, Long operatorId);

    CrmContractChangeVO createChange(Long id, CrmContractDtos.ChangeCreateRequest request, Long operatorId);

    CrmContractChangeVO submitChange(Long changeId, CrmContractDtos.SubmitRequest request, Long operatorId);

    CrmContractChangeVO approveChange(Long changeId, CrmContractDtos.ApproveRequest request, Long operatorId);

    CrmContractChangeVO rejectChange(Long changeId, CrmContractDtos.RejectRequest request, Long operatorId);

    CrmContractChangeVO applyChange(Long changeId, CrmContractDtos.ChangeApplyRequest request, Long operatorId);

    List<CrmContractChangeVO> listChanges(Long contractId);

    CrmContractQuoteVersionVO getQuoteVersionAvailability(Long quoteVersionId);
}
