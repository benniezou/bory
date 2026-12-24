package com.bory.scm.supplier.portal.service;

import java.time.LocalDateTime;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.scm.supplier.portal.domain.ScmSupplierPortalIdentity;
import com.bory.scm.supplier.portal.domain.ScmSupplierPortalRequestLog;
import com.bory.scm.supplier.portal.dto.ScmSupplierPortalDtos.IdentityBindRequest;
import com.bory.scm.supplier.portal.dto.ScmSupplierPortalDtos.IdentityQuery;
import com.bory.scm.supplier.portal.dto.ScmSupplierPortalDtos.PortalAccessRequest;
import com.bory.scm.supplier.portal.dto.ScmSupplierPortalDtos.PortalRequestBeginRequest;
import com.bory.scm.supplier.portal.dto.ScmSupplierPortalDtos.PortalRequestCompleteRequest;
import com.bory.scm.supplier.portal.dto.ScmSupplierPortalDtos.RequestLogQuery;
import com.bory.scm.supplier.portal.vo.ScmSupplierPortalVOs.IdentityVO;
import com.bory.scm.supplier.portal.vo.ScmSupplierPortalVOs.PortalAccessContextVO;
import com.bory.scm.supplier.portal.vo.ScmSupplierPortalVOs.PortalRequestContextVO;
import com.bory.scm.supplier.portal.vo.ScmSupplierPortalVOs.RequestLogVO;

public interface IScmSupplierPortalService
{
    IdentityVO bindIdentity(IdentityBindRequest request);

    IdentityVO changeIdentityStatus(Long identityId, String identityStatus, String reason,
            Long operatorId, LocalDateTime changedAt);

    PortalAccessContextVO authorizePortalAccess(PortalAccessRequest request);

    PortalRequestContextVO beginPortalRequest(PortalRequestBeginRequest request);

    PortalRequestContextVO completePortalRequest(PortalRequestCompleteRequest request);

    IPage<IdentityVO> pageIdentities(Page<ScmSupplierPortalIdentity> page, IdentityQuery query);

    IdentityVO identityDetail(Long identityId);

    IPage<RequestLogVO> pageRequestLogs(Page<ScmSupplierPortalRequestLog> page,
            RequestLogQuery query);

    RequestLogVO requestLogDetail(Long logId);
}
