package com.bory.scm.supplier.change.service;

import java.util.List;
import java.util.Set;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.scm.supplier.change.domain.ScmSupplierChange;
import com.bory.scm.supplier.change.dto.ScmSupplierChangeDtos;
import com.bory.scm.supplier.change.vo.ScmSupplierChangeVOs;

public interface IScmSupplierChangeService
{
    IPage<ScmSupplierChangeVOs.ChangeVO> page(Page<ScmSupplierChange> page,
            ScmSupplierChangeDtos.ChangeQuery query);

    ScmSupplierChangeVOs.ChangeVO detail(Long changeId);

    List<ScmSupplierChangeVOs.ReviewVO> listReviews(Long changeId);

    ScmSupplierChangeVOs.ChangeVO create(ScmSupplierChangeDtos.ChangeSaveRequest request, Long operatorId);

    ScmSupplierChangeVOs.ChangeVO update(Long changeId, ScmSupplierChangeDtos.ChangeSaveRequest request,
            Long operatorId);

    ScmSupplierChangeVOs.ChangeVO submit(Long changeId, Long operatorId);

    ScmSupplierChangeVOs.ChangeVO cancel(Long changeId, ScmSupplierChangeDtos.ChangeActionRequest request,
            Long operatorId);

    ScmSupplierChangeVOs.ChangeVO review(Long changeId, ScmSupplierChangeDtos.ChangeReviewRequest request,
            Long reviewerId, Set<String> reviewerPermissions);

    ScmSupplierChangeVOs.ChangeVO apply(Long changeId, Long operatorId);
}
