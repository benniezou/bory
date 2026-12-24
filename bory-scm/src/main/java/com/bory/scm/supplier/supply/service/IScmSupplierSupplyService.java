package com.bory.scm.supplier.supply.service;

import java.util.List;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.scm.supplier.supply.domain.ScmSupplierSupplyQualification;
import com.bory.scm.supplier.supply.domain.ScmSupplierSupplyQualificationApply;
import com.bory.scm.supplier.supply.dto.ScmSupplierSupplyDtos.ApplyQuery;
import com.bory.scm.supplier.supply.dto.ScmSupplierSupplyDtos.ApplySaveRequest;
import com.bory.scm.supplier.supply.dto.ScmSupplierSupplyDtos.QualificationQuery;
import com.bory.scm.supplier.supply.dto.ScmSupplierSupplyDtos.ReviewRequest;
import com.bory.scm.supplier.supply.vo.ScmSupplierSupplyVOs.ApplyDetailVO;
import com.bory.scm.supplier.supply.vo.ScmSupplierSupplyVOs.ApplyVO;
import com.bory.scm.supplier.supply.vo.ScmSupplierSupplyVOs.QualificationDetailVO;
import com.bory.scm.supplier.supply.vo.ScmSupplierSupplyVOs.QualificationVO;
import com.bory.scm.supplier.supply.vo.ScmSupplierSupplyVOs.ReviewVO;
import com.bory.scm.supplier.supply.vo.ScmSupplierSupplyVOs.VersionVO;

public interface IScmSupplierSupplyService
{
    IPage<QualificationVO> pageQualifications(Page<ScmSupplierSupplyQualification> page,
            QualificationQuery query);

    QualificationDetailVO qualificationDetail(Long qualificationId);

    List<VersionVO> listVersions(Long qualificationId);

    VersionVO versionDetail(Long versionId);

    List<ReviewVO> listVersionReviews(Long versionId);

    IPage<ApplyVO> pageApplies(Page<ScmSupplierSupplyQualificationApply> page, ApplyQuery query);

    ApplyDetailVO applyDetail(Long applyId);

    List<ReviewVO> listApplyReviews(Long applyId);

    ApplyDetailVO createApply(ApplySaveRequest request, Long operatorId);

    ApplyDetailVO updateApply(Long applyId, ApplySaveRequest request, Long operatorId);

    ApplyDetailVO submitApply(Long applyId, Long operatorId);

    ApplyDetailVO reviewApply(Long applyId, ReviewRequest request, Long reviewerId);

    QualificationDetailVO activateApply(Long applyId, Long operatorId);

    ApplyDetailVO cancelApply(Long applyId, Long operatorId);
}
