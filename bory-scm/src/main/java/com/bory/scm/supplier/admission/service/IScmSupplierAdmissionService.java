package com.bory.scm.supplier.admission.service;

import java.util.List;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.scm.supplier.admission.domain.ScmSupplierAdmission;
import com.bory.scm.supplier.admission.dto.ScmSupplierAdmissionDtos;
import com.bory.scm.supplier.admission.vo.ScmSupplierAdmissionVOs;

public interface IScmSupplierAdmissionService
{
    IPage<ScmSupplierAdmissionVOs.AdmissionVO> page(Page<ScmSupplierAdmission> page,
            ScmSupplierAdmissionDtos.AdmissionQuery query);

    ScmSupplierAdmissionVOs.AdmissionVO detail(Long admissionId);

    List<ScmSupplierAdmissionVOs.ReviewVO> listReviews(Long admissionId);

    ScmSupplierAdmissionVOs.AdmissionVO createInternal(ScmSupplierAdmissionDtos.AdmissionSaveRequest request,
            Long operatorId);

    ScmSupplierAdmissionVOs.AdmissionVO createPortal(ScmSupplierAdmissionDtos.AdmissionSaveRequest request,
            String externalApplicantId, Long authenticatedSupplierId);

    ScmSupplierAdmissionVOs.AdmissionVO update(Long admissionId,
            ScmSupplierAdmissionDtos.AdmissionSaveRequest request, Long operatorId);

    ScmSupplierAdmissionVOs.AdmissionVO submit(Long admissionId, Long operatorId);

    ScmSupplierAdmissionVOs.AdmissionVO withdraw(Long admissionId,
            ScmSupplierAdmissionDtos.AdmissionActionRequest request, Long operatorId);

    ScmSupplierAdmissionVOs.AdmissionVO cancel(Long admissionId,
            ScmSupplierAdmissionDtos.AdmissionActionRequest request, Long operatorId);

    ScmSupplierAdmissionVOs.AdmissionVO review(Long admissionId, ScmSupplierAdmissionDtos.ReviewRequest request,
            Long reviewerId, java.util.Set<String> reviewerPermissions);
}
