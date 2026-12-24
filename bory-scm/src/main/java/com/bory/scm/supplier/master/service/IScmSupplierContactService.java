package com.bory.scm.supplier.master.service;

import java.util.List;

import com.bory.scm.supplier.master.dto.ScmSupplierContactDtos;
import com.bory.scm.supplier.master.vo.ScmSupplierVOs;

public interface IScmSupplierContactService
{
    List<ScmSupplierVOs.ContactVO> listBySupplier(Long supplierId, boolean unmask);

    ScmSupplierVOs.ContactVO detail(Long contactId, boolean unmask);

    ScmSupplierVOs.ContactVO create(ScmSupplierContactDtos.SaveRequest request, Long operatorId);

    ScmSupplierVOs.ContactVO update(Long contactId, ScmSupplierContactDtos.SaveRequest request, Long operatorId);

    List<ScmSupplierVOs.ContactTypeVO> listContactTypes(String status);
}
