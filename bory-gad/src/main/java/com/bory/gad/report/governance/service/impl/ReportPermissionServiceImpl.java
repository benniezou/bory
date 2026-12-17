package com.bory.gad.report.governance.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.common.support.RequestFingerprint;
import com.bory.gad.common.support.ValueFormats;
import com.bory.gad.report.catalog.domain.ReportDefinition;
import com.bory.gad.report.catalog.mapper.ReportDefinitionMapper;
import com.bory.gad.report.governance.constants.ReportGovernanceConstants;
import com.bory.gad.report.governance.domain.ReportPermission;
import com.bory.gad.report.governance.dto.ReportPermissionGrantRequest;
import com.bory.gad.report.governance.dto.ReportPermissionQuery;
import com.bory.gad.report.governance.dto.ReportPermissionRevokeRequest;
import com.bory.gad.report.governance.mapper.ReportPermissionMapper;
import com.bory.gad.report.governance.service.IReportPermissionService;
import com.bory.gad.report.governance.vo.ReportPermissionVO;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 报表访问授权编排（gad_report_permission）：
 * 报表访问权限（VIEW/EXPORT/CONFIGURE/SHARE）与数据范围（INHERIT/COMPANY/GROUP/DEPARTMENT/SELF）分离配置；
 * company_id 为 NULL 表示集团级授权，非空须可写；报表定义存在且同公司范围（集团公共定义允许公司级授权）；
 * 同一 (company_id, report_id, principal_type, principal_id, permission_type) 唯一：ACTIVE 重复授权拒绝，
 * 已 INACTIVE 同唯一键再次授予则原地重新启用并刷新数据范围/有效期；撤销后置 INACTIVE 不物理删除。
 */
@Service
public class ReportPermissionServiceImpl implements IReportPermissionService {

    private static final String BIZ = ReportGovernanceConstants.BIZ_PERMISSION;

    private final ReportPermissionTxService txService;

    private final ReportPermissionMapper permissionMapper;

    private final ReportDefinitionMapper definitionMapper;

    private final IdempotencyGuard idempotencyGuard;

    private final CompanyScopeResolver companyScopeResolver;

    public ReportPermissionServiceImpl(ReportPermissionTxService txService,
                                       ReportPermissionMapper permissionMapper,
                                       ReportDefinitionMapper definitionMapper,
                                       IdempotencyGuard idempotencyGuard,
                                       CompanyScopeResolver companyScopeResolver) {
        this.txService = txService;
        this.permissionMapper = permissionMapper;
        this.definitionMapper = definitionMapper;
        this.idempotencyGuard = idempotencyGuard;
        this.companyScopeResolver = companyScopeResolver;
    }

    // ------------------------------------------------------------ 查询

    @Override
    public IPage<ReportPermissionVO> page(ReportPermissionQuery query) {
        if (query == null) {
            throw new ServiceException("查询条件不能为空");
        }
        Long companyId = ReportGovernanceSupport.requireCompany(query.getCompanyId());
        ReportGovernanceSupport.checkOptionalId(query.getReportId(), "报表ID");
        ReportGovernanceSupport.checkOptionalId(query.getPrincipalId(), "授权对象ID");
        String principalType = ReportGovernanceSupport.normalizeOptionalOrNull(
                query.getPrincipalType(), ReportGovernanceConstants.PRINCIPAL_TYPES, "授权对象类型");
        String permissionType = ReportGovernanceSupport.normalizeOptionalOrNull(
                query.getPermissionType(), ReportGovernanceConstants.PERMISSION_TYPES, "权限类型");
        String permissionStatus = ReportGovernanceSupport.normalizeOptionalOrNull(
                query.getPermissionStatus(), ReportGovernanceConstants.PERMISSION_STATUSES,
                "授权状态");
        long pageNum = ReportGovernanceSupport.pageNum(query.getPageNum());
        long pageSize = ReportGovernanceSupport.pageSize(query.getPageSize());
        var wrapper = Wrappers.<ReportPermission>lambdaQuery()
                .and(w -> w.eq(ReportPermission::getCompanyId, companyId)
                        .or().isNull(ReportPermission::getCompanyId))
                .eq(query.getReportId() != null, ReportPermission::getReportId,
                        query.getReportId())
                .eq(query.getPrincipalId() != null, ReportPermission::getPrincipalId,
                        query.getPrincipalId())
                .eq(principalType != null, ReportPermission::getPrincipalType, principalType)
                .eq(permissionType != null, ReportPermission::getPermissionType, permissionType)
                .eq(permissionStatus != null, ReportPermission::getPermissionStatus,
                        permissionStatus)
                .orderByDesc(ReportPermission::getCreatedAt)
                .orderByDesc(ReportPermission::getId);
        Page<ReportPermission> page = new Page<>(pageNum, pageSize);
        IPage<ReportPermission> source = permissionMapper.selectPage(page, wrapper);
        if (source == null) {
            return new Page<>(pageNum, pageSize, 0);
        }
        Page<ReportPermissionVO> result = new Page<>(source.getCurrent(), source.getSize(),
                source.getTotal());
        List<ReportPermission> records = source.getRecords() == null ? List.of()
                : source.getRecords();
        result.setRecords(records.stream().map(ReportPermissionServiceImpl::toVO)
                .collect(Collectors.toList()));
        return result;
    }

    @Override
    public ReportPermissionVO detail(Long companyId, Long id) {
        Long resolvedCompanyId = ReportGovernanceSupport.requireCompany(companyId);
        Long permissionId = ValueFormats.requireId(id, "报表授权ID");
        ReportPermission permission = permissionMapper.selectById(permissionId);
        if (permission == null || (permission.getCompanyId() != null
                && !permission.getCompanyId().equals(resolvedCompanyId))) {
            throw new ServiceException("报表授权配置不存在或无权访问");
        }
        return toVO(permission);
    }

    // ------------------------------------------------------------ 授予

    @Override
    public String grant(ReportPermissionGrantRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = ReportGovernanceSupport.requireOptionalCompanyValid(
                request.getCompanyId());
        if (companyId != null) {
            companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        }
        Long reportId = ValueFormats.requireId(request.getReportId(), "报表ID");
        ReportDefinition definition = definitionMapper.selectById(reportId);
        if (definition == null) {
            throw new ServiceException("报表定义不存在或无权访问");
        }
        if (definition.getCompanyId() != null
                && !definition.getCompanyId().equals(companyId)) {
            throw new ServiceException("报表定义不存在或无权访问");
        }
        String principalType = ReportGovernanceSupport.normalizeRequired(
                request.getPrincipalType(), ReportGovernanceConstants.PRINCIPAL_TYPES,
                "授权对象类型");
        Long principalId = ValueFormats.requireId(request.getPrincipalId(), "授权对象ID");
        String permissionType = ReportGovernanceSupport.normalizeRequired(
                request.getPermissionType(), ReportGovernanceConstants.PERMISSION_TYPES,
                "权限类型");
        String dataScopeType = ReportGovernanceSupport.normalizeOptionalOrNull(
                request.getDataScopeType(), ReportGovernanceConstants.DATA_SCOPE_TYPES,
                "数据范围类型");
        if (dataScopeType == null) {
            dataScopeType = ReportGovernanceConstants.DATA_SCOPE_INHERIT;
        }
        LocalDateTime effectiveFrom = request.getEffectiveFrom();
        LocalDateTime effectiveTo = request.getEffectiveTo();
        if (effectiveFrom != null && effectiveTo != null
                && !effectiveTo.isAfter(effectiveFrom)) {
            throw new ServiceException("失效时间必须晚于生效时间");
        }
        String reason = ReportGovernanceSupport.reasonOrDefault(request.getReason(),
                ReportGovernanceConstants.DEFAULT_PERMISSION_GRANT_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ,
                ReportGovernanceConstants.ACTION_GRANT,
                ReportGovernanceSupport.str(companyId),
                ReportGovernanceSupport.str(reportId), principalType,
                ReportGovernanceSupport.str(principalId), permissionType, dataScopeType,
                ReportGovernanceSupport.str(effectiveFrom),
                ReportGovernanceSupport.str(effectiveTo), reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        var existingQuery = Wrappers.<ReportPermission>lambdaQuery()
                .eq(ReportPermission::getReportId, reportId)
                .eq(ReportPermission::getPrincipalType, principalType)
                .eq(ReportPermission::getPrincipalId, principalId)
                .eq(ReportPermission::getPermissionType, permissionType);
        if (companyId == null) {
            existingQuery.isNull(ReportPermission::getCompanyId);
        } else {
            existingQuery.eq(ReportPermission::getCompanyId, companyId);
        }
        ReportPermission existing = permissionMapper.selectOne(existingQuery);
        if (existing != null) {
            if (ReportGovernanceConstants.PERMISSION_STATUS_ACTIVE.equals(
                    existing.getPermissionStatus())) {
                throw new ServiceException("该报表授权已存在，请勿重复授权");
            }
            if (!ReportGovernanceConstants.PERMISSION_STATUS_INACTIVE.equals(
                    existing.getPermissionStatus())) {
                throw new ServiceException("报表授权当前状态异常");
            }
            ReportPermission patch = new ReportPermission();
            patch.setDataScopeType(dataScopeType);
            patch.setEffectiveFrom(effectiveFrom);
            patch.setEffectiveTo(effectiveTo);
            return String.valueOf(txService.reactivate(existing, patch, reason, operator, key,
                    fingerprint));
        }
        ReportPermission permission = new ReportPermission();
        permission.setCompanyId(companyId);
        permission.setReportId(reportId);
        permission.setPrincipalType(principalType);
        permission.setPrincipalId(principalId);
        permission.setPermissionType(permissionType);
        permission.setDataScopeType(dataScopeType);
        permission.setEffectiveFrom(effectiveFrom);
        permission.setEffectiveTo(effectiveTo);
        return String.valueOf(txService.grant(permission, reason, operator, key, fingerprint));
    }

    // ------------------------------------------------------------ 撤销

    @Override
    public void revoke(Long id, ReportPermissionRevokeRequest request, String rawKey) {
        ReportPermissionRevokeRequest req = request == null
                ? new ReportPermissionRevokeRequest() : request;
        OperatorContext operator = OperatorContext.current();
        Long permissionId = ValueFormats.requireId(id, "报表授权ID");
        Long resolvedCompanyId = ReportGovernanceSupport.requireOptionalCompanyValid(
                req.getCompanyId());
        String reason = ReportGovernanceSupport.reasonOrDefault(req.getReason(),
                ReportGovernanceConstants.DEFAULT_PERMISSION_REVOKE_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ,
                ReportGovernanceConstants.ACTION_REVOKE,
                ReportGovernanceSupport.str(permissionId),
                ReportGovernanceSupport.str(resolvedCompanyId), reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        ReportPermission current = permissionMapper.selectById(permissionId);
        if (current == null) {
            throw new ServiceException("报表授权配置不存在或无权访问");
        }
        if (current.getCompanyId() != null) {
            if (resolvedCompanyId == null
                    || !resolvedCompanyId.equals(current.getCompanyId())) {
                throw new ServiceException("报表授权配置不存在或无权访问");
            }
            companyScopeResolver.assertWritable(operator.getOperatorId(),
                    current.getCompanyId());
        }
        if (ReportGovernanceConstants.PERMISSION_STATUS_INACTIVE.equals(
                current.getPermissionStatus())) {
            throw new ServiceException("报表授权当前已停用，无需重复撤销");
        }
        if (!ReportGovernanceConstants.PERMISSION_STATUS_ACTIVE.equals(
                current.getPermissionStatus())) {
            throw new ServiceException("报表授权当前状态异常");
        }
        txService.revoke(current, reason, operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 内部

    private static ReportPermissionVO toVO(ReportPermission permission) {
        ReportPermissionVO vo = new ReportPermissionVO();
        vo.setId(ValueFormats.id(permission.getId()));
        vo.setCompanyId(ValueFormats.id(permission.getCompanyId()));
        vo.setReportId(ValueFormats.id(permission.getReportId()));
        vo.setPrincipalType(permission.getPrincipalType());
        vo.setPrincipalId(ValueFormats.id(permission.getPrincipalId()));
        vo.setPermissionType(permission.getPermissionType());
        vo.setDataScopeType(permission.getDataScopeType());
        vo.setPermissionStatus(permission.getPermissionStatus());
        vo.setEffectiveFrom(ReportGovernanceSupport.dateTime(permission.getEffectiveFrom()));
        vo.setEffectiveTo(ReportGovernanceSupport.dateTime(permission.getEffectiveTo()));
        vo.setGrantedBy(ValueFormats.id(permission.getGrantedBy()));
        vo.setCreatedAt(ReportGovernanceSupport.dateTime(permission.getCreatedAt()));
        return vo;
    }
}
