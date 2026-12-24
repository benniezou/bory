package com.bory.scm.supplier.qualification.service;

import java.util.List;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.scm.supplier.qualification.domain.ScmSupplierQualification;
import com.bory.scm.supplier.qualification.dto.ScmSupplierQualificationDtos;
import com.bory.scm.supplier.qualification.vo.ScmSupplierQualificationVOs;

public interface IScmSupplierQualificationService
{
    IPage<ScmSupplierQualificationVOs.QualificationVO> page(Page<ScmSupplierQualification> page,
            ScmSupplierQualificationDtos.QualificationQuery query);

    ScmSupplierQualificationVOs.QualificationDetailVO detail(Long qualificationId);

    List<ScmSupplierQualificationVOs.VersionVO> listVersions(Long qualificationId);

    ScmSupplierQualificationVOs.VersionVO versionDetail(Long versionId);

    List<ScmSupplierQualificationVOs.ReviewVO> listReviews(Long versionId);

    ScmSupplierQualificationVOs.QualificationDetailVO create(
            ScmSupplierQualificationDtos.QualificationCreateRequest request, Long operatorId);

    ScmSupplierQualificationVOs.VersionVO createVersion(Long qualificationId,
            ScmSupplierQualificationDtos.VersionSaveRequest request, Long operatorId);

    ScmSupplierQualificationVOs.VersionVO updateVersion(Long versionId,
            ScmSupplierQualificationDtos.VersionSaveRequest request, Long operatorId);

    ScmSupplierQualificationVOs.VersionVO submitVersion(Long versionId, Long operatorId);

    ScmSupplierQualificationVOs.VersionVO reviewVersion(Long versionId,
            ScmSupplierQualificationDtos.ReviewRequest request, Long reviewerId);

    ScmSupplierQualificationVOs.VersionVO activateVersion(Long versionId, Long operatorId);
}
