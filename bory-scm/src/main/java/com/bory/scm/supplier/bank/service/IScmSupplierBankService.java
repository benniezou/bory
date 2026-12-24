package com.bory.scm.supplier.bank.service;

import java.util.List;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.scm.supplier.bank.domain.ScmSupplierBankAccount;
import com.bory.scm.supplier.bank.domain.ScmSupplierBankChange;
import com.bory.scm.supplier.bank.dto.ScmSupplierBankDtos;
import com.bory.scm.supplier.bank.vo.ScmSupplierBankVOs;

public interface IScmSupplierBankService
{
    IPage<ScmSupplierBankVOs.AccountVO> pageAccounts(Page<ScmSupplierBankAccount> page,
            ScmSupplierBankDtos.AccountQuery query);

    ScmSupplierBankVOs.AccountVO accountDetail(Long accountId);

    List<ScmSupplierBankVOs.AccountVersionVO> listVersions(Long accountId);

    IPage<ScmSupplierBankVOs.ChangeVO> pageChanges(Page<ScmSupplierBankChange> page,
            ScmSupplierBankDtos.ChangeQuery query);

    ScmSupplierBankVOs.ChangeVO changeDetail(Long changeId);

    List<ScmSupplierBankVOs.ReviewVO> listReviews(Long changeId);

    ScmSupplierBankVOs.ChangeVO createChange(ScmSupplierBankDtos.ChangeSaveRequest request, Long operatorId);

    ScmSupplierBankVOs.ChangeVO updateChange(Long changeId, ScmSupplierBankDtos.ChangeSaveRequest request,
            Long operatorId);

    ScmSupplierBankVOs.ChangeVO submitChange(Long changeId, Long operatorId);

    ScmSupplierBankVOs.ChangeVO cancelChange(Long changeId, ScmSupplierBankDtos.ChangeActionRequest request,
            Long operatorId);

    ScmSupplierBankVOs.ChangeVO reviewChange(Long changeId, ScmSupplierBankDtos.ChangeReviewRequest request,
            Long reviewerId);

    ScmSupplierBankVOs.ChangeVO applyChange(Long changeId, Long operatorId);
}
