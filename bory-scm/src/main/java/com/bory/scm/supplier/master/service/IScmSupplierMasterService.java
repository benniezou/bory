package com.bory.scm.supplier.master.service;

import java.util.List;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.scm.supplier.master.domain.ScmSupplier;
import com.bory.scm.supplier.master.dto.ScmSupplierMasterDtos;
import com.bory.scm.supplier.master.vo.ScmSupplierVOs;

public interface IScmSupplierMasterService
{
    IPage<ScmSupplierVOs.SupplierVO> page(Page<ScmSupplier> page, ScmSupplierMasterDtos.Query query);

    ScmSupplierVOs.DetailVO detail(Long id);

    ScmSupplierVOs.SupplierVO create(ScmSupplierMasterDtos.SaveRequest request, Long operatorId);

    ScmSupplierVOs.SupplierVO createApproved(ScmSupplierMasterDtos.SaveRequest request, Long operatorId);

    ScmSupplierVOs.SupplierVO update(Long id, ScmSupplierMasterDtos.SaveRequest request, Long operatorId);

    ScmSupplierVOs.SupplierVO applyChange(Long id, ScmSupplierMasterDtos.SaveRequest request, Long changeId,
            Long operatorId);

    List<ScmSupplierVOs.CategoryVO> listCategories(String dimension, String status);
}
