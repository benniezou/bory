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
import com.bory.gad.report.catalog.domain.ReportDataset;
import com.bory.gad.report.catalog.mapper.ReportDatasetMapper;
import com.bory.gad.report.governance.constants.ReportGovernanceConstants;
import com.bory.gad.report.governance.domain.ReportDataQualityCheck;
import com.bory.gad.report.governance.dto.ReportDataQualityCheckQuery;
import com.bory.gad.report.governance.dto.ReportDataQualityCheckRecordRequest;
import com.bory.gad.report.governance.mapper.ReportDataQualityCheckMapper;
import com.bory.gad.report.governance.service.IReportDataQualityCheckService;
import com.bory.gad.report.governance.vo.ReportDataQualityCheckVO;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 报表数据质量检查记录编排（gad_report_data_quality_check）：
 * check_no 系统发号（拒绝手工填写）；定位源业务域 source_domain 与异常类型 check_type，
 * datasetId 若填须存在且公司范围一致；只登记检查记录，不回写源业务数据；
 * 不提供修改/删除接口。
 */
@Service
public class ReportDataQualityCheckServiceImpl implements IReportDataQualityCheckService {

    private static final String BIZ = ReportGovernanceConstants.BIZ_DATA_QUALITY_CHECK;

    private final ReportDataQualityCheckTxService txService;

    private final ReportDataQualityCheckMapper checkMapper;

    private final ReportDatasetMapper datasetMapper;

    private final IdempotencyGuard idempotencyGuard;

    private final CompanyScopeResolver companyScopeResolver;

    public ReportDataQualityCheckServiceImpl(ReportDataQualityCheckTxService txService,
                                             ReportDataQualityCheckMapper checkMapper,
                                             ReportDatasetMapper datasetMapper,
                                             IdempotencyGuard idempotencyGuard,
                                             CompanyScopeResolver companyScopeResolver) {
        this.txService = txService;
        this.checkMapper = checkMapper;
        this.datasetMapper = datasetMapper;
        this.idempotencyGuard = idempotencyGuard;
        this.companyScopeResolver = companyScopeResolver;
    }

    // ------------------------------------------------------------ 查询

    @Override
    public IPage<ReportDataQualityCheckVO> page(ReportDataQualityCheckQuery query) {
        if (query == null) {
            throw new ServiceException("查询条件不能为空");
        }
        Long companyId = ReportGovernanceSupport.requireCompany(query.getCompanyId());
        String sourceDomain = ReportGovernanceSupport.trimToNull(query.getSourceDomain());
        if (sourceDomain != null && sourceDomain.length()
                > ReportGovernanceConstants.SOURCE_DOMAIN_MAX_LEN) {
            throw new ServiceException("来源业务域超长，最多 "
                    + ReportGovernanceConstants.SOURCE_DOMAIN_MAX_LEN + " 字符");
        }
        ReportGovernanceSupport.checkOptionalId(query.getDatasetId(), "数据集ID");
        String checkType = ReportGovernanceSupport.normalizeOptionalOrNull(query.getCheckType(),
                ReportGovernanceConstants.CHECK_TYPES, "检查类型");
        String checkResult = ReportGovernanceSupport.normalizeOptionalOrNull(
                query.getCheckResult(), ReportGovernanceConstants.CHECK_RESULTS, "检查结果");
        ReportGovernanceSupport.checkTimeRange(query.getCheckedFrom(), query.getCheckedTo(),
                "检查时间");
        long pageNum = ReportGovernanceSupport.pageNum(query.getPageNum());
        long pageSize = ReportGovernanceSupport.pageSize(query.getPageSize());
        var wrapper = Wrappers.<ReportDataQualityCheck>lambdaQuery()
                .and(w -> w.eq(ReportDataQualityCheck::getCompanyId, companyId)
                        .or().isNull(ReportDataQualityCheck::getCompanyId))
                .eq(sourceDomain != null, ReportDataQualityCheck::getSourceDomain, sourceDomain)
                .eq(query.getDatasetId() != null, ReportDataQualityCheck::getDatasetId,
                        query.getDatasetId())
                .eq(checkType != null, ReportDataQualityCheck::getCheckType, checkType)
                .eq(checkResult != null, ReportDataQualityCheck::getCheckResult, checkResult)
                .ge(query.getCheckedFrom() != null, ReportDataQualityCheck::getCheckedAt,
                        query.getCheckedFrom())
                .le(query.getCheckedTo() != null, ReportDataQualityCheck::getCheckedAt,
                        query.getCheckedTo())
                .orderByDesc(ReportDataQualityCheck::getCheckedAt)
                .orderByDesc(ReportDataQualityCheck::getId);
        if (StringUtils.hasText(query.getKeyword())) {
            String keyword = query.getKeyword().trim();
            wrapper.and(w -> w.like(ReportDataQualityCheck::getCheckNo, keyword)
                    .or().like(ReportDataQualityCheck::getCheckDescription, keyword));
        }
        Page<ReportDataQualityCheck> page = new Page<>(pageNum, pageSize);
        IPage<ReportDataQualityCheck> source = checkMapper.selectPage(page, wrapper);
        if (source == null) {
            return new Page<>(pageNum, pageSize, 0);
        }
        Page<ReportDataQualityCheckVO> result = new Page<>(source.getCurrent(), source.getSize(),
                source.getTotal());
        List<ReportDataQualityCheck> records = source.getRecords() == null ? List.of()
                : source.getRecords();
        result.setRecords(records.stream().map(ReportDataQualityCheckServiceImpl::toVO)
                .collect(Collectors.toList()));
        return result;
    }

    @Override
    public ReportDataQualityCheckVO detail(Long companyId, Long id) {
        Long resolvedCompanyId = ReportGovernanceSupport.requireCompany(companyId);
        Long checkId = ValueFormats.requireId(id, "检查记录ID");
        ReportDataQualityCheck check = checkMapper.selectById(checkId);
        if (check == null || (check.getCompanyId() != null
                && !check.getCompanyId().equals(resolvedCompanyId))) {
            throw new ServiceException("数据质量检查记录不存在或无权访问");
        }
        return toVO(check);
    }

    // ------------------------------------------------------------ 登记

    @Override
    public String record(ReportDataQualityCheckRecordRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = ReportGovernanceSupport.requireOptionalCompanyValid(
                request.getCompanyId());
        if (companyId != null) {
            companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        }
        String sourceDomain = ValueFormats.requireText(request.getSourceDomain(), "来源业务域",
                ReportGovernanceConstants.SOURCE_DOMAIN_MAX_LEN);
        Long datasetId = request.getDatasetId();
        ReportGovernanceSupport.checkOptionalId(datasetId, "数据集ID");
        if (datasetId != null) {
            ReportDataset dataset = datasetMapper.selectById(datasetId);
            if (dataset == null) {
                throw new ServiceException("数据集不存在或无权访问");
            }
            if (companyId != null && dataset.getCompanyId() != null
                    && !companyId.equals(dataset.getCompanyId())) {
                throw new ServiceException("数据集不存在或无权访问");
            }
        }
        String checkType = ReportGovernanceSupport.normalizeRequired(request.getCheckType(),
                ReportGovernanceConstants.CHECK_TYPES, "检查类型");
        String checkDescription = ValueFormats.requireText(request.getCheckDescription(),
                "检查描述", ReportGovernanceConstants.CHECK_DESCRIPTION_MAX_LEN);
        String expectedValue = ValueFormats.trimToNull(request.getExpectedValue(),
                ReportGovernanceConstants.CHECK_VALUE_MAX_LEN, "预期值");
        String actualValue = ValueFormats.trimToNull(request.getActualValue(),
                ReportGovernanceConstants.CHECK_VALUE_MAX_LEN, "实际值");
        long affectedCount = ReportGovernanceSupport.nonNegativeLong(request.getAffectedCount(),
                0L, "影响数量");
        String checkResult = ReportGovernanceSupport.normalizeRequired(request.getCheckResult(),
                ReportGovernanceConstants.CHECK_RESULTS, "检查结果");
        String checkDetails = ReportGovernanceSupport.normalizeJsonOrNull(
                request.getCheckDetails(), ReportGovernanceConstants.JSON_MAX_LEN, "检查明细");
        LocalDateTime requestedCheckedAt = request.getCheckedAt();
        String reason = ReportGovernanceSupport.reasonOrDefault(request.getReason(),
                ReportGovernanceConstants.DEFAULT_QUALITY_CHECK_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ,
                ReportGovernanceConstants.ACTION_RECORD,
                ReportGovernanceSupport.str(companyId), sourceDomain,
                ReportGovernanceSupport.str(datasetId), checkType, checkDescription,
                ReportGovernanceSupport.str(expectedValue),
                ReportGovernanceSupport.str(actualValue), String.valueOf(affectedCount),
                checkResult, ReportGovernanceSupport.str(checkDetails),
                ReportGovernanceSupport.str(requestedCheckedAt), reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        ReportDataQualityCheck check = new ReportDataQualityCheck();
        check.setCompanyId(companyId);
        check.setSourceDomain(sourceDomain);
        check.setDatasetId(datasetId);
        check.setCheckType(checkType);
        check.setCheckDescription(checkDescription);
        check.setExpectedValue(expectedValue);
        check.setActualValue(actualValue);
        check.setAffectedCount(affectedCount);
        check.setCheckResult(checkResult);
        check.setCheckDetails(checkDetails);
        check.setCheckedAt(requestedCheckedAt == null ? LocalDateTime.now()
                : requestedCheckedAt);
        return String.valueOf(txService.record(check, reason, operator, key, fingerprint));
    }

    // ------------------------------------------------------------ 内部

    private static ReportDataQualityCheckVO toVO(ReportDataQualityCheck check) {
        ReportDataQualityCheckVO vo = new ReportDataQualityCheckVO();
        vo.setId(ValueFormats.id(check.getId()));
        vo.setCompanyId(ValueFormats.id(check.getCompanyId()));
        vo.setCheckNo(check.getCheckNo());
        vo.setSourceDomain(check.getSourceDomain());
        vo.setDatasetId(ValueFormats.id(check.getDatasetId()));
        vo.setCheckType(check.getCheckType());
        vo.setCheckDescription(check.getCheckDescription());
        vo.setExpectedValue(check.getExpectedValue());
        vo.setActualValue(check.getActualValue());
        vo.setAffectedCount(check.getAffectedCount());
        vo.setCheckResult(check.getCheckResult());
        vo.setCheckDetails(check.getCheckDetails());
        vo.setCheckedAt(ReportGovernanceSupport.dateTime(check.getCheckedAt()));
        vo.setCreatedAt(ReportGovernanceSupport.dateTime(check.getCreatedAt()));
        return vo;
    }
}
