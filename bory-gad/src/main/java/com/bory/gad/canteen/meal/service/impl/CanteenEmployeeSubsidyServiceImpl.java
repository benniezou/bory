package com.bory.gad.canteen.meal.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.canteen.base.dto.CanteenActionRequest;
import com.bory.gad.canteen.base.dto.CanteenStatusRequest;
import com.bory.gad.canteen.meal.constants.CanteenMealConstants;
import com.bory.gad.canteen.meal.domain.CanteenEmployeeSubsidy;
import com.bory.gad.canteen.meal.domain.CanteenSubsidyRule;
import com.bory.gad.canteen.meal.dto.CanteenEmployeeSubsidyQuery;
import com.bory.gad.canteen.meal.dto.CanteenEmployeeSubsidyUpsertRequest;
import com.bory.gad.canteen.meal.mapper.CanteenEmployeeSubsidyMapper;
import com.bory.gad.canteen.meal.mapper.CanteenSubsidyRuleMapper;
import com.bory.gad.canteen.meal.service.ICanteenEmployeeSubsidyService;
import com.bory.gad.canteen.meal.vo.CanteenEmployeeSubsidyVO;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.common.support.RequestFingerprint;
import com.bory.gad.common.support.ValueFormats;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 员工餐饮补贴资格编排：新建固定 ACTIVE，补贴标准须同公司存在；
 * 非手工来源必须带确认人留痕；ACTIVE↔SUSPENDED，ACTIVE/SUSPENDED→EXPIRED/REVOKED，终态不可变。
 */
@Service
public class CanteenEmployeeSubsidyServiceImpl implements ICanteenEmployeeSubsidyService {

    private static final String BIZ = CanteenMealConstants.BIZ_EMPLOYEE_SUBSIDY;

    private final CanteenEmployeeSubsidyTxService txService;

    private final CanteenEmployeeSubsidyMapper employeeSubsidyMapper;

    private final CanteenSubsidyRuleMapper subsidyRuleMapper;

    private final IdempotencyGuard idempotencyGuard;

    private final CompanyScopeResolver companyScopeResolver;

    public CanteenEmployeeSubsidyServiceImpl(CanteenEmployeeSubsidyTxService txService,
                                             CanteenEmployeeSubsidyMapper employeeSubsidyMapper,
                                             CanteenSubsidyRuleMapper subsidyRuleMapper,
                                             IdempotencyGuard idempotencyGuard,
                                             CompanyScopeResolver companyScopeResolver) {
        this.txService = txService;
        this.employeeSubsidyMapper = employeeSubsidyMapper;
        this.subsidyRuleMapper = subsidyRuleMapper;
        this.idempotencyGuard = idempotencyGuard;
        this.companyScopeResolver = companyScopeResolver;
    }

    @Override
    public IPage<CanteenEmployeeSubsidyVO> page(CanteenEmployeeSubsidyQuery query) {
        if (query == null) {
            throw new ServiceException("查询条件不能为空");
        }
        Long companyId = CanteenMealSupport.requireCompany(query.getCompanyId());
        long pageNum = CanteenMealSupport.pageNum(query.getPageNum());
        long pageSize = CanteenMealSupport.pageSize(query.getPageSize());
        String subsidyStatus = CanteenMealSupport.normalizeOptionalOrNull(query.getSubsidyStatus(),
                CanteenMealConstants.EMP_SUBSIDY_STATUSES, "员工补贴资格状态");
        String sourceType = CanteenMealSupport.normalizeOptionalOrNull(query.getSourceType(),
                CanteenMealConstants.SOURCE_TYPES, "来源类型");
        var wrapper = Wrappers.<CanteenEmployeeSubsidy>lambdaQuery()
                .eq(CanteenEmployeeSubsidy::getCompanyId, companyId)
                .eq(query.getEmployeeId() != null, CanteenEmployeeSubsidy::getEmployeeId,
                        query.getEmployeeId())
                .eq(query.getSubsidyRuleId() != null, CanteenEmployeeSubsidy::getSubsidyRuleId,
                        query.getSubsidyRuleId())
                .eq(subsidyStatus != null, CanteenEmployeeSubsidy::getSubsidyStatus, subsidyStatus)
                .eq(sourceType != null, CanteenEmployeeSubsidy::getSourceType, sourceType)
                .orderByDesc(CanteenEmployeeSubsidy::getCreatedAt)
                .orderByDesc(CanteenEmployeeSubsidy::getId);
        if (StringUtils.hasText(query.getKeyword())) {
            String keyword = query.getKeyword().trim();
            wrapper.like(CanteenEmployeeSubsidy::getEmployeeName, keyword);
        }
        IPage<CanteenEmployeeSubsidy> source = employeeSubsidyMapper.selectPage(
                new Page<>(pageNum, pageSize), wrapper);
        if (source == null) {
            return new Page<>(pageNum, pageSize, 0);
        }
        Page<CanteenEmployeeSubsidyVO> result = new Page<>(source.getCurrent(), source.getSize(),
                source.getTotal());
        List<CanteenEmployeeSubsidy> records = source.getRecords() == null ? List.of()
                : source.getRecords();
        result.setRecords(records.stream().map(this::toVO).collect(Collectors.toList()));
        return result;
    }

    @Override
    public CanteenEmployeeSubsidyVO detail(Long companyId, Long id) {
        Long resolvedCompanyId = CanteenMealSupport.requireCompany(companyId);
        Long subsidyId = ValueFormats.requireId(id, "员工补贴资格ID");
        return toVO(requireAccessible(resolvedCompanyId, subsidyId));
    }

    @Override
    public String create(CanteenEmployeeSubsidyUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = CanteenMealSupport.requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        Fields fields = normalizeFields(request);
        if (fields.subsidyStatus != null
                && !CanteenMealConstants.EMP_SUBSIDY_ACTIVE.equals(fields.subsidyStatus)) {
            throw new ServiceException("新建员工补贴资格状态仅支持 ACTIVE");
        }
        String reason = CanteenMealSupport.reasonOrDefault(request.getChangeReason(),
                CanteenMealConstants.DEFAULT_CREATE_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = fingerprint(CanteenMealConstants.ACTION_CREATE, companyId, null, fields,
                reason);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        validateReferences(companyId, fields);
        CanteenEmployeeSubsidy subsidy = new CanteenEmployeeSubsidy();
        subsidy.setCompanyId(companyId);
        applyFields(subsidy, fields);
        subsidy.setSubsidyStatus(CanteenMealConstants.EMP_SUBSIDY_ACTIVE);
        subsidy.setConfirmedBy(fields.confirmedBy);
        subsidy.setConfirmedAt(fields.confirmedBy == null ? null : LocalDateTime.now());
        return String.valueOf(txService.create(subsidy, reason, operator, key, fingerprint));
    }

    @Override
    public void update(CanteenEmployeeSubsidyUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = CanteenMealSupport.requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        Long subsidyId = ValueFormats.requireId(request.getId(), "员工补贴资格ID");
        Fields fields = normalizeFields(request);
        String reason = CanteenMealSupport.reasonOrDefault(request.getChangeReason(),
                CanteenMealConstants.DEFAULT_UPDATE_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = fingerprint(CanteenMealConstants.ACTION_UPDATE, companyId, subsidyId,
                fields, reason);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        CanteenEmployeeSubsidy current = requireAccessible(companyId, subsidyId);
        if (!CanteenMealConstants.EMP_SUBSIDY_ACTIVE.equals(current.getSubsidyStatus())
                && !CanteenMealConstants.EMP_SUBSIDY_SUSPENDED.equals(current.getSubsidyStatus())) {
            throw new ServiceException("已失效或作废的员工补贴资格不允许修改");
        }
        if (fields.subsidyStatus != null
                && !fields.subsidyStatus.equals(current.getSubsidyStatus())) {
            throw new ServiceException("员工补贴资格状态请通过确认或状态变更接口维护");
        }
        if (!fields.sourceType.equals(current.getSourceType())) {
            throw new ServiceException("来源类型不允许修改");
        }
        if (fields.confirmedBy != null) {
            throw new ServiceException("确认留痕请通过确认接口维护");
        }
        validateReferences(companyId, fields);
        CanteenEmployeeSubsidy after = CanteenMealSupport.copyEmployeeSubsidy(current);
        applyFields(after, fields);
        txService.update(current, after, reason, operator, key, fingerprint);
    }

    @Override
    public void confirm(Long companyId, Long id, CanteenActionRequest request, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = CanteenMealSupport.requireCompany(companyId);
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long subsidyId = ValueFormats.requireId(id, "员工补贴资格ID");
        String rawReason = request == null ? null
                : CanteenMealSupport.firstNonBlank(request.getReason(), request.getChangeReason());
        String reason = CanteenMealSupport.reasonOrDefault(rawReason,
                CanteenMealConstants.DEFAULT_CONFIRM_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, CanteenMealConstants.ACTION_CONFIRM,
                CanteenMealSupport.str(resolvedCompanyId), CanteenMealSupport.str(subsidyId), reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        CanteenEmployeeSubsidy current = requireAccessible(resolvedCompanyId, subsidyId);
        if (CanteenMealConstants.EMP_SUBSIDY_EXPIRED.equals(current.getSubsidyStatus())
                || CanteenMealConstants.EMP_SUBSIDY_REVOKED.equals(current.getSubsidyStatus())) {
            throw new ServiceException("已失效或作废的员工补贴资格不允许确认");
        }
        if (current.getConfirmedBy() != null || current.getConfirmedAt() != null) {
            throw new ServiceException("员工补贴资格已确认");
        }
        txService.confirm(current, reason, operator, key, fingerprint);
    }

    @Override
    public void changeStatus(Long companyId, Long id, CanteenStatusRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = CanteenMealSupport.requireCompany(companyId);
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long subsidyId = ValueFormats.requireId(id, "员工补贴资格ID");
        String targetStatus = CanteenMealSupport.normalizeRequired(
                CanteenMealSupport.firstNonBlank(request.getTargetStatus(), request.getStatus()),
                CanteenMealConstants.EMP_SUBSIDY_STATUSES, "目标状态");
        String reason = CanteenMealSupport.reasonOrDefault(
                CanteenMealSupport.firstNonBlank(request.getChangeReason(), request.getReason()),
                CanteenMealConstants.DEFAULT_STATUS_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, CanteenMealConstants.ACTION_STATUS,
                CanteenMealSupport.str(resolvedCompanyId), CanteenMealSupport.str(subsidyId),
                targetStatus, reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        CanteenEmployeeSubsidy current = requireAccessible(resolvedCompanyId, subsidyId);
        if (targetStatus.equals(current.getSubsidyStatus())) {
            throw new ServiceException("员工补贴资格状态不能从 " + current.getSubsidyStatus()
                    + " 变更为 " + targetStatus);
        }
        if (!CanteenMealConstants.canTransitEmpSubsidyStatus(current.getSubsidyStatus(),
                targetStatus)) {
            throw new ServiceException("员工补贴资格状态不允许从 " + current.getSubsidyStatus()
                    + " 变更为 " + targetStatus);
        }
        txService.transition(current, targetStatus, reason, operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 内部

    private CanteenEmployeeSubsidy requireAccessible(Long companyId, Long subsidyId) {
        CanteenEmployeeSubsidy subsidy = employeeSubsidyMapper.selectById(subsidyId);
        if (subsidy == null || !companyId.equals(subsidy.getCompanyId())) {
            throw new ServiceException("员工补贴资格不存在或无权访问");
        }
        return subsidy;
    }

    private void validateReferences(Long companyId, Fields fields) {
        CanteenSubsidyRule rule = subsidyRuleMapper.selectById(fields.subsidyRuleId);
        if (rule == null || !companyId.equals(rule.getCompanyId())) {
            throw new ServiceException("补贴标准不存在或无权访问");
        }
    }

    private static Fields normalizeFields(CanteenEmployeeSubsidyUpsertRequest request) {
        Fields fields = new Fields();
        fields.employeeId = ValueFormats.requireId(request.getEmployeeId(), "员工ID");
        fields.employeeName = ValueFormats.requireText(request.getEmployeeName(), "员工姓名",
                CanteenMealConstants.EMPLOYEE_NAME_MAX_LEN);
        fields.subsidyRuleId = ValueFormats.requireId(request.getSubsidyRuleId(), "补贴标准ID");
        if (request.getValidFrom() == null) {
            throw new ServiceException("资格开始日期不能为空");
        }
        fields.validFrom = request.getValidFrom();
        fields.validTo = request.getValidTo();
        if (fields.validTo != null && fields.validTo.isBefore(fields.validFrom)) {
            throw new ServiceException("资格结束日期不能早于开始日期");
        }
        fields.subsidyStatus = CanteenMealSupport.normalizeOptionalOrNull(request.getSubsidyStatus(),
                CanteenMealConstants.EMP_SUBSIDY_STATUSES, "员工补贴资格状态");
        String sourceType = CanteenMealSupport.trimToNull(request.getSourceType());
        fields.sourceType = sourceType == null ? CanteenMealConstants.SOURCE_MANUAL
                : CanteenMealSupport.normalizeRequired(sourceType, CanteenMealConstants.SOURCE_TYPES,
                "来源类型");
        CanteenMealSupport.checkOptionalId(request.getConfirmedBy(), "确认人ID");
        fields.confirmedBy = request.getConfirmedBy();
        if (!CanteenMealConstants.SOURCE_MANUAL.equals(fields.sourceType)
                && fields.confirmedBy == null) {
            throw new ServiceException("非手工来源必须填写确认人留痕");
        }
        return fields;
    }

    private static void applyFields(CanteenEmployeeSubsidy subsidy, Fields fields) {
        subsidy.setEmployeeId(fields.employeeId);
        subsidy.setEmployeeName(fields.employeeName);
        subsidy.setSubsidyRuleId(fields.subsidyRuleId);
        subsidy.setValidFrom(fields.validFrom);
        subsidy.setValidTo(fields.validTo);
        subsidy.setSourceType(fields.sourceType);
    }

    private static String fingerprint(String action, Long companyId, Long subsidyId, Fields fields,
                                      String reason) {
        return RequestFingerprint.of(Arrays.asList(BIZ, action, CanteenMealSupport.str(companyId),
                CanteenMealSupport.str(subsidyId), CanteenMealSupport.str(fields.employeeId),
                fields.employeeName, CanteenMealSupport.str(fields.subsidyRuleId),
                CanteenMealSupport.date(fields.validFrom), CanteenMealSupport.date(fields.validTo),
                fields.subsidyStatus, fields.sourceType, CanteenMealSupport.str(fields.confirmedBy),
                reason));
    }

    private CanteenEmployeeSubsidyVO toVO(CanteenEmployeeSubsidy subsidy) {
        CanteenEmployeeSubsidyVO vo = new CanteenEmployeeSubsidyVO();
        vo.setId(ValueFormats.id(subsidy.getId()));
        vo.setCompanyId(ValueFormats.id(subsidy.getCompanyId()));
        vo.setEmployeeId(ValueFormats.id(subsidy.getEmployeeId()));
        vo.setEmployeeName(subsidy.getEmployeeName());
        vo.setSubsidyRuleId(ValueFormats.id(subsidy.getSubsidyRuleId()));
        vo.setValidFrom(CanteenMealSupport.date(subsidy.getValidFrom()));
        vo.setValidTo(CanteenMealSupport.date(subsidy.getValidTo()));
        vo.setSubsidyStatus(subsidy.getSubsidyStatus());
        vo.setSourceType(subsidy.getSourceType());
        vo.setConfirmedBy(ValueFormats.id(subsidy.getConfirmedBy()));
        vo.setConfirmedAt(ValueFormats.dateTime(subsidy.getConfirmedAt()));
        vo.setCreatedAt(ValueFormats.dateTime(subsidy.getCreatedAt()));
        vo.setUpdatedAt(ValueFormats.dateTime(subsidy.getUpdatedAt()));
        return vo;
    }

    private static final class Fields {
        private Long employeeId;
        private String employeeName;
        private Long subsidyRuleId;
        private LocalDate validFrom;
        private LocalDate validTo;
        private String subsidyStatus;
        private String sourceType;
        private Long confirmedBy;
    }
}
