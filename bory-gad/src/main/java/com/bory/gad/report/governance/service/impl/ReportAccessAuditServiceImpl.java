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
import com.bory.gad.report.governance.domain.ReportAccessAudit;
import com.bory.gad.report.governance.dto.ReportAccessAuditQuery;
import com.bory.gad.report.governance.dto.ReportAccessAuditRecordRequest;
import com.bory.gad.report.governance.mapper.ReportAccessAuditMapper;
import com.bory.gad.report.governance.service.IReportAccessAuditService;
import com.bory.gad.report.governance.vo.ReportAccessAuditVO;
import com.bory.gad.report.run.domain.ReportRun;
import com.bory.gad.report.run.mapper.ReportRunMapper;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 报表访问审计编排（gad_report_access_audit）：
 * 只追加不修改/删除；userId 缺省当前操作人；companyId 可选（非空须可写）；
 * reportId/reportRunId 若填写须存在且公司范围一致（运行记录与报表定义须一致）；
 * 访问类型 VIEW/QUERY/EXPORT/SHARE/DOWNLOAD、结果 SUCCESS/DENIED/FAILED，非 SUCCESS 必填失败原因；
 * 记录数据范围快照与参数摘要（JSON 校验），accessed_at 缺省服务端时间。
 */
@Service
public class ReportAccessAuditServiceImpl implements IReportAccessAuditService {

    private static final String BIZ = ReportGovernanceConstants.BIZ_ACCESS_AUDIT;

    private final ReportAccessAuditTxService txService;

    private final ReportAccessAuditMapper auditMapper;

    private final ReportDefinitionMapper definitionMapper;

    private final ReportRunMapper runMapper;

    private final IdempotencyGuard idempotencyGuard;

    private final CompanyScopeResolver companyScopeResolver;

    public ReportAccessAuditServiceImpl(ReportAccessAuditTxService txService,
                                        ReportAccessAuditMapper auditMapper,
                                        ReportDefinitionMapper definitionMapper,
                                        ReportRunMapper runMapper,
                                        IdempotencyGuard idempotencyGuard,
                                        CompanyScopeResolver companyScopeResolver) {
        this.txService = txService;
        this.auditMapper = auditMapper;
        this.definitionMapper = definitionMapper;
        this.runMapper = runMapper;
        this.idempotencyGuard = idempotencyGuard;
        this.companyScopeResolver = companyScopeResolver;
    }

    // ------------------------------------------------------------ 查询

    @Override
    public IPage<ReportAccessAuditVO> page(ReportAccessAuditQuery query) {
        if (query == null) {
            throw new ServiceException("查询条件不能为空");
        }
        Long companyId = ReportGovernanceSupport.requireCompany(query.getCompanyId());
        ReportGovernanceSupport.checkOptionalId(query.getUserId(), "用户ID");
        ReportGovernanceSupport.checkOptionalId(query.getReportId(), "报表ID");
        ReportGovernanceSupport.checkOptionalId(query.getReportRunId(), "报表运行ID");
        String accessType = ReportGovernanceSupport.normalizeOptionalOrNull(
                query.getAccessType(), ReportGovernanceConstants.ACCESS_TYPES, "访问类型");
        String accessResult = ReportGovernanceSupport.normalizeOptionalOrNull(
                query.getAccessResult(), ReportGovernanceConstants.ACCESS_RESULTS, "访问结果");
        ReportGovernanceSupport.checkTimeRange(query.getAccessedFrom(), query.getAccessedTo(),
                "访问时间");
        long pageNum = ReportGovernanceSupport.pageNum(query.getPageNum());
        long pageSize = ReportGovernanceSupport.pageSize(query.getPageSize());
        var wrapper = Wrappers.<ReportAccessAudit>lambdaQuery()
                .and(w -> w.eq(ReportAccessAudit::getCompanyId, companyId)
                        .or().isNull(ReportAccessAudit::getCompanyId))
                .eq(query.getUserId() != null, ReportAccessAudit::getUserId, query.getUserId())
                .eq(query.getReportId() != null, ReportAccessAudit::getReportId,
                        query.getReportId())
                .eq(query.getReportRunId() != null, ReportAccessAudit::getReportRunId,
                        query.getReportRunId())
                .eq(accessType != null, ReportAccessAudit::getAccessType, accessType)
                .eq(accessResult != null, ReportAccessAudit::getAccessResult, accessResult)
                .ge(query.getAccessedFrom() != null, ReportAccessAudit::getAccessedAt,
                        query.getAccessedFrom())
                .le(query.getAccessedTo() != null, ReportAccessAudit::getAccessedAt,
                        query.getAccessedTo())
                .orderByDesc(ReportAccessAudit::getAccessedAt)
                .orderByDesc(ReportAccessAudit::getId);
        if (StringUtils.hasText(query.getKeyword())) {
            String keyword = query.getKeyword().trim();
            wrapper.and(w -> w.like(ReportAccessAudit::getClientIp, keyword)
                    .or().like(ReportAccessAudit::getUserAgent, keyword));
        }
        Page<ReportAccessAudit> page = new Page<>(pageNum, pageSize);
        IPage<ReportAccessAudit> source = auditMapper.selectPage(page, wrapper);
        if (source == null) {
            return new Page<>(pageNum, pageSize, 0);
        }
        Page<ReportAccessAuditVO> result = new Page<>(source.getCurrent(), source.getSize(),
                source.getTotal());
        List<ReportAccessAudit> records = source.getRecords() == null ? List.of()
                : source.getRecords();
        result.setRecords(records.stream().map(ReportAccessAuditServiceImpl::toVO)
                .collect(Collectors.toList()));
        return result;
    }

    @Override
    public ReportAccessAuditVO detail(Long companyId, Long id) {
        Long resolvedCompanyId = ReportGovernanceSupport.requireCompany(companyId);
        Long auditId = ValueFormats.requireId(id, "访问审计ID");
        ReportAccessAudit audit = auditMapper.selectById(auditId);
        if (audit == null || (audit.getCompanyId() != null
                && !audit.getCompanyId().equals(resolvedCompanyId))) {
            throw new ServiceException("访问审计记录不存在或无权访问");
        }
        return toVO(audit);
    }

    // ------------------------------------------------------------ 登记

    @Override
    public String record(ReportAccessAuditRecordRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = ReportGovernanceSupport.requireOptionalCompanyValid(
                request.getCompanyId());
        if (companyId != null) {
            companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        }
        Long userId = request.getUserId() == null ? operator.getOperatorId()
                : request.getUserId();
        if (userId == null || userId <= 0L) {
            throw new ServiceException("用户ID格式不正确");
        }
        Long reportId = request.getReportId();
        Long reportRunId = request.getReportRunId();
        ReportGovernanceSupport.checkOptionalId(reportId, "报表ID");
        ReportGovernanceSupport.checkOptionalId(reportRunId, "报表运行ID");
        if (reportId != null) {
            ReportDefinition definition = definitionMapper.selectById(reportId);
            if (definition == null) {
                throw new ServiceException("报表定义不存在或无权访问");
            }
            if (companyId != null && definition.getCompanyId() != null
                    && !companyId.equals(definition.getCompanyId())) {
                throw new ServiceException("报表定义不存在或无权访问");
            }
        }
        if (reportRunId != null) {
            ReportRun run = runMapper.selectById(reportRunId);
            if (run == null) {
                throw new ServiceException("报表运行记录不存在或无权访问");
            }
            if (companyId != null && run.getCompanyId() != null
                    && !companyId.equals(run.getCompanyId())) {
                throw new ServiceException("报表运行记录不存在或无权访问");
            }
            if (run.getReportId() != null && reportId != null
                    && !run.getReportId().equals(reportId)) {
                throw new ServiceException("报表运行与报表定义不一致");
            }
        }
        String accessType = ReportGovernanceSupport.normalizeRequired(request.getAccessType(),
                ReportGovernanceConstants.ACCESS_TYPES, "访问类型");
        String accessResult = ReportGovernanceSupport.normalizeRequired(
                request.getAccessResult(), ReportGovernanceConstants.ACCESS_RESULTS, "访问结果");
        String failureReason = ValueFormats.trimToNull(request.getFailureReason(),
                ReportGovernanceConstants.FAILURE_REASON_MAX_LEN, "失败原因");
        if (!ReportGovernanceConstants.ACCESS_RESULT_SUCCESS.equals(accessResult)
                && failureReason == null) {
            throw new ServiceException("非成功访问结果必须填写失败原因");
        }
        String dataScopeSnapshot = ReportGovernanceSupport.normalizeJsonOrNull(
                request.getDataScopeSnapshot(), ReportGovernanceConstants.JSON_MAX_LEN,
                "数据权限范围快照");
        String parameterSummary = ReportGovernanceSupport.normalizeJsonOrNull(
                request.getParameterSummary(), ReportGovernanceConstants.JSON_MAX_LEN,
                "参数摘要");
        String clientIp = ValueFormats.trimToNull(request.getClientIp(),
                ReportGovernanceConstants.CLIENT_IP_MAX_LEN, "客户端IP");
        String userAgent = ValueFormats.trimToNull(request.getUserAgent(),
                ReportGovernanceConstants.USER_AGENT_MAX_LEN, "客户端标识");
        LocalDateTime requestedAccessedAt = request.getAccessedAt();
        String reason = ReportGovernanceSupport.reasonOrDefault(request.getReason(),
                ReportGovernanceConstants.DEFAULT_ACCESS_AUDIT_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ,
                ReportGovernanceConstants.ACTION_RECORD,
                ReportGovernanceSupport.str(companyId),
                ReportGovernanceSupport.str(userId), ReportGovernanceSupport.str(reportId),
                ReportGovernanceSupport.str(reportRunId), accessType, accessResult,
                ReportGovernanceSupport.str(dataScopeSnapshot),
                ReportGovernanceSupport.str(parameterSummary),
                ReportGovernanceSupport.str(clientIp), ReportGovernanceSupport.str(userAgent),
                ReportGovernanceSupport.str(failureReason),
                ReportGovernanceSupport.str(requestedAccessedAt), reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        ReportAccessAudit audit = new ReportAccessAudit();
        audit.setCompanyId(companyId);
        audit.setUserId(userId);
        audit.setReportId(reportId);
        audit.setReportRunId(reportRunId);
        audit.setAccessType(accessType);
        audit.setAccessResult(accessResult);
        audit.setDataScopeSnapshot(dataScopeSnapshot);
        audit.setParameterSummary(parameterSummary);
        audit.setClientIp(clientIp);
        audit.setUserAgent(userAgent);
        audit.setFailureReason(failureReason);
        audit.setAccessedAt(requestedAccessedAt == null ? LocalDateTime.now()
                : requestedAccessedAt);
        return String.valueOf(txService.record(audit, operator, key, fingerprint));
    }

    // ------------------------------------------------------------ 内部

    private static ReportAccessAuditVO toVO(ReportAccessAudit audit) {
        ReportAccessAuditVO vo = new ReportAccessAuditVO();
        vo.setId(ValueFormats.id(audit.getId()));
        vo.setCompanyId(ValueFormats.id(audit.getCompanyId()));
        vo.setUserId(ValueFormats.id(audit.getUserId()));
        vo.setReportId(ValueFormats.id(audit.getReportId()));
        vo.setReportRunId(ValueFormats.id(audit.getReportRunId()));
        vo.setAccessType(audit.getAccessType());
        vo.setAccessResult(audit.getAccessResult());
        vo.setDataScopeSnapshot(audit.getDataScopeSnapshot());
        vo.setParameterSummary(audit.getParameterSummary());
        vo.setClientIp(audit.getClientIp());
        vo.setUserAgent(audit.getUserAgent());
        vo.setFailureReason(audit.getFailureReason());
        vo.setAccessedAt(ReportGovernanceSupport.dateTime(audit.getAccessedAt()));
        return vo;
    }
}
