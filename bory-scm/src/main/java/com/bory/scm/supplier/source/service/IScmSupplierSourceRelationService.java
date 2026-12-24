package com.bory.scm.supplier.source.service;

import java.util.List;

import com.bory.scm.supplier.source.dto.ScmSupplierSourceDtos;
import com.bory.scm.supplier.source.vo.ScmSupplierSourceVOs;

public interface IScmSupplierSourceRelationService
{
    List<ScmSupplierSourceVOs.RelationVO> list(ScmSupplierSourceDtos.RelationQuery query);

    ScmSupplierSourceVOs.RelationVO detail(Long relId);

    ScmSupplierSourceVOs.RelationVO create(ScmSupplierSourceDtos.RelationSaveRequest request, Long operatorId);

    ScmSupplierSourceVOs.RelationVO update(Long relId, ScmSupplierSourceDtos.RelationSaveRequest request,
            Long operatorId);

    List<ScmSupplierSourceVOs.RelationVO> listHistory(Long relId);
}
