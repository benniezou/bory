package com.bory.scm.supplier.qualification.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.scm.supplier.qualification.domain.ScmSupplierQualificationType;
import com.bory.scm.supplier.qualification.dto.ScmSupplierQualificationDtos;
import com.bory.scm.supplier.qualification.vo.ScmSupplierQualificationVOs;

public interface IScmSupplierQualificationTypeService
{
    IPage<ScmSupplierQualificationVOs.TypeVO> page(Page<ScmSupplierQualificationType> page,
            ScmSupplierQualificationDtos.TypeQuery query);

    ScmSupplierQualificationVOs.TypeVO detail(Long typeId);

    ScmSupplierQualificationVOs.TypeVO create(ScmSupplierQualificationDtos.TypeSaveRequest request);

    ScmSupplierQualificationVOs.TypeVO update(Long typeId, ScmSupplierQualificationDtos.TypeSaveRequest request);

    ScmSupplierQualificationVOs.TypeVO enable(Long typeId);

    ScmSupplierQualificationVOs.TypeVO disable(Long typeId);
}
