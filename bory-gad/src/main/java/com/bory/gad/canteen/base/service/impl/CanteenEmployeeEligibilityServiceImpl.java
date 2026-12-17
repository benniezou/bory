package com.bory.gad.canteen.base.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.canteen.base.constants.CanteenBaseConstants;
import com.bory.gad.canteen.base.domain.Canteen;
import com.bory.gad.canteen.base.domain.CanteenEligibilityRule;
import com.bory.gad.canteen.base.domain.CanteenEmployeeEligibility;
import com.bory.gad.canteen.base.domain.CanteenMealPeriod;
import com.bory.gad.canteen.base.dto.CanteenActionRequest;
import com.bory.gad.canteen.base.dto.CanteenEmployeeEligibilityQuery;
import com.bory.gad.canteen.base.dto.CanteenEmployeeEligibilityUpsertRequest;
import com.bory.gad.canteen.base.dto.CanteenStatusRequest;
import com.bory.gad.canteen.base.mapper.CanteenEligibilityRuleMapper;
import com.bory.gad.canteen.base.mapper.CanteenEmployeeEligibilityMapper;
import com.bory.gad.canteen.base.mapper.CanteenMapper;
import com.bory.gad.canteen.base.mapper.CanteenMealPeriodMapper;
import com.bory.gad.canteen.base.service.ICanteenEmployeeEligibilityService;
import com.bory.gad.canteen.base.vo.CanteenEmployeeEligibilityVO;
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
 * 员工就餐资格记录编排：记录保留历史不覆盖（仅业务变更历史追加）；新建固定 PENDING，
 * 确认人不得为录入人；非手工来源须带来源业务标识；状态按矩阵流转（PENDING 不可直接置 ACTIVE）。
 */
@Service
public class CanteenEmployeeEligibilityServiceImpl implements ICanteenEmployeeEligibilityService {

    private static final String BIZ = CanteenBaseConstants.BIZ_EMPLOYEE_ELIGIBILITY;

    private final CanteenEmployeeEligibilityTxService txService;

    private final CanteenEmployeeEligibilityMapper eligibilityMapper;

    private final CanteenEligibilityRuleMapper ruleMapper;

    private final CanteenMapper canteenMapper;

    private final CanteenMealPeriodMapper mealPeriodMapper;

    private final IdempotencyGuard idempotencyGuard;

    private final CompanyScopeResolver companyScopeResolver;

    public CanteenEmployeeEligibilityServiceImpl(CanteenEmployeeEligibilityTxService txService,
                                                 CanteenEmployeeEligibilityMapper eligibilityMapper,
                                                 CanteenEligibilityRuleMapper ruleMapper,
                                                 CanteenMapper canteenMapper,
                                                 CanteenMealPeriodMapper mealPeriodMapper,
                                                 IdempotencyGuard idempotencyGuard,
                                                 CompanyScopeResolver companyScopeResolver) {
        this.txService = txService;
        this.eligibilityMapper = eligibilityMapper;
        this.ruleMapper = ruleMapper;
        this.canteenMapper = canteenMapper;
        this.mealPeriodMapper = mealPeriodMapper;
        this.idempotencyGuard = idempotencyGuard;
        this.companyScopeResolver = companyScopeResolver;
    }

    @Override
    public IPage<CanteenEmployeeEligibilityVO> page(CanteenEmployeeEligibilityQuery query) {
        if (query == null) {
            throw new ServiceException("查询条件不能为空");
        }
        Long companyId = CanteenSupport.requireCompany(query.getCompanyId());
        long pageNum = CanteenSupport.pageNum(query.getPageNum());
        long pageSize = CanteenSupport.pageSize(query.getPageSize());
        Page<CanteenEmployeeEligibility> page = new Page<>(pageNum, pageSize);
        var wrapper = Wrappers.<CanteenEmployeeEligibility>lambdaQuery()
                .eq(CanteenEmployeeEligibility::getCompanyId, companyId)
                .eq(query.getEmployeeId() != null, CanteenEmployeeEligibility::getEmployeeId,
                        query.getEmployeeId())
                .eq(query.getCanteenId() != null, CanteenEmployeeEligibility::getCanteenId,
                        query.getCanteenId())
                .eq(query.getMealPeriodId() != null, CanteenEmployeeEligibility::getMealPeriodId,
                        query.getMealPeriodId())
                .eq(StringUtils.hasText(query.getEligibilityStatus()),
                        CanteenEmployeeEligibility::getEligibilityStatus,
                        CanteenSupport.normalizeOptionalOrNull(query.getEligibilityStatus(),
                                CanteenBaseConstants.ELIGIBILITY_STATUSES, "就餐资格状态"))
                .eq(StringUtils.hasText(query.getSourceType()),
                        CanteenEmployeeEligibility::getSourceType,
                        CanteenSupport.normalizeOptionalOrNull(query.getSourceType(),
                                CanteenBaseConstants.SOURCE_TYPES, "来源类型"))
                .orderByDesc(CanteenEmployeeEligibility::getCreatedAt)
                .orderByDesc(CanteenEmployeeEligibility::getId);
        if (StringUtils.hasText(query.getKeyword())) {
            String keyword = query.getKeyword().trim();
            wrapper.and(w -> w.like(CanteenEmployeeEligibility::getEmployeeName, keyword)
                    .or().like(CanteenEmployeeEligibility::getSourceReference, keyword));
        }
        IPage<CanteenEmployeeEligibility> source = eligibilityMapper.selectPage(page, wrapper);
        if (source == null) {
            return new Page<>(pageNum, pageSize, 0);
        }
        Page<CanteenEmployeeEligibilityVO> result = new Page<>(source.getCurrent(), source.getSize(),
                source.getTotal());
        List<CanteenEmployeeEligibility> records = source.getRecords() == null ? List.of()
                : source.getRecords();
        result.setRecords(records.stream().map(this::toVO).collect(Collectors.toList()));
        return result;
    }

    @Override
    public CanteenEmployeeEligibilityVO detail(Long companyId, Long id) {
        Long resolvedCompanyId = CanteenSupport.requireCompany(companyId);
        Long eligibilityId = ValueFormats.requireId(id, "就餐资格ID");
        return toVO(requireAccessible(resolvedCompanyId, eligibilityId));
    }

    @Override
    public String create(CanteenEmployeeEligibilityUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = CanteenSupport.requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        Fields fields = normalizeFields(request);
        if (fields.eligibilityStatus != null
                && !CanteenBaseConstants.ELIGIBILITY_STATUS_PENDING.equals(fields.eligibilityStatus)) {
            throw new ServiceException("新建就餐资格仅支持 PENDING");
        }
        String reason = CanteenSupport.reasonOrDefault(request.getChangeReason(),
                CanteenBaseConstants.DEFAULT_CREATE_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = fingerprint(CanteenBaseConstants.ACTION_CREATE, companyId, null, fields,
                reason);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        validateReferences(companyId, fields);
        CanteenEmployeeEligibility eligibility = new CanteenEmployeeEligibility();
        eligibility.setCompanyId(companyId);
        applyFields(eligibility, fields);
        eligibility.setEligibilityStatus(CanteenBaseConstants.ELIGIBILITY_STATUS_PENDING);
        eligibility.setCreatedBy(operator.getOperatorId());
        String afterJson = CanteenSupport.employeeEligibilitySnapshot(eligibility);
        return String.valueOf(txService.create(eligibility, afterJson, reason, operator, key,
                fingerprint));
    }

    @Override
    public void update(CanteenEmployeeEligibilityUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = CanteenSupport.requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        Long eligibilityId = ValueFormats.requireId(request.getId(), "就餐资格ID");
        Fields fields = normalizeFields(request);
        String reason = CanteenSupport.reasonOrDefault(request.getChangeReason(),
                CanteenBaseConstants.DEFAULT_UPDATE_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = fingerprint(CanteenBaseConstants.ACTION_UPDATE, companyId, eligibilityId,
                fields, reason);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        CanteenEmployeeEligibility current = requireAccessible(companyId, eligibilityId);
        if (!CanteenBaseConstants.ELIGIBILITY_STATUS_PENDING.equals(current.getEligibilityStatus())) {
            throw new ServiceException("仅待确认资格记录可修改");
        }
        if (fields.eligibilityStatus != null
                && !fields.eligibilityStatus.equals(current.getEligibilityStatus())) {
            throw new ServiceException("就餐资格状态请通过确认或状态变更接口维护");
        }
        validateReferences(companyId, fields);
        String beforeJson = CanteenSupport.employeeEligibilitySnapshot(current);
        CanteenEmployeeEligibility after = CanteenSupport.copyEmployeeEligibility(current);
        applyFields(after, fields);
        String afterJson = CanteenSupport.employeeEligibilitySnapshot(after);
        txService.update(current, after, beforeJson, afterJson, reason, operator, key, fingerprint);
    }

    @Override
    public void confirm(Long companyId, Long id, CanteenActionRequest request, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = CanteenSupport.requireCompany(companyId);
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long eligibilityId = ValueFormats.requireId(id, "就餐资格ID");
        String rawReason = request == null ? null
                : CanteenSupport.firstNonBlank(request.getReason(), request.getChangeReason());
        String reason = CanteenSupport.reasonOrDefault(rawReason,
                CanteenBaseConstants.DEFAULT_ELIGIBILITY_CONFIRM_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, CanteenBaseConstants.ACTION_CONFIRM,
                CanteenSupport.str(resolvedCompanyId), CanteenSupport.str(eligibilityId), reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        CanteenEmployeeEligibility current = requireAccessible(resolvedCompanyId, eligibilityId);
        if (!CanteenBaseConstants.ELIGIBILITY_STATUS_PENDING.equals(current.getEligibilityStatus())) {
            throw new ServiceException("仅待确认资格记录可确认");
        }
        if (operator.getOperatorId() != null
                && operator.getOperatorId().equals(current.getCreatedBy())) {
            throw new ServiceException("确认人不得为录入人");
        }
        String beforeJson = CanteenSupport.employeeEligibilitySnapshot(current);
        CanteenEmployeeEligibility after = CanteenSupport.copyEmployeeEligibility(current);
        after.setEligibilityStatus(CanteenBaseConstants.ELIGIBILITY_STATUS_ACTIVE);
        after.setConfirmedBy(operator.getOperatorId());
        after.setConfirmedAt(LocalDateTime.now());
        String afterJson = CanteenSupport.employeeEligibilitySnapshot(after);
        txService.confirm(current, beforeJson, afterJson, reason, operator, key, fingerprint);
    }

    @Override
    public void changeStatus(Long companyId, Long id, CanteenStatusRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = CanteenSupport.requireCompany(companyId);
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long eligibilityId = ValueFormats.requireId(id, "就餐资格ID");
        String targetStatus = CanteenSupport.normalizeRequired(
                CanteenSupport.firstNonBlank(request.getTargetStatus(), request.getStatus()),
                CanteenBaseConstants.ELIGIBILITY_STATUSES, "目标状态");
        String reason = CanteenSupport.reasonOrDefault(
                CanteenSupport.firstNonBlank(request.getChangeReason(), request.getReason()),
                CanteenBaseConstants.DEFAULT_STATUS_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, CanteenBaseConstants.ACTION_STATUS,
                CanteenSupport.str(resolvedCompanyId), CanteenSupport.str(eligibilityId), targetStatus,
                reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        CanteenEmployeeEligibility current = requireAccessible(resolvedCompanyId, eligibilityId);
        if (CanteenBaseConstants.ELIGIBILITY_STATUS_PENDING.equals(current.getEligibilityStatus())
                && CanteenBaseConstants.ELIGIBILITY_STATUS_ACTIVE.equals(targetStatus)) {
            throw new ServiceException("待确认资格请通过确认接口处理");
        }
        if (targetStatus.equals(current.getEligibilityStatus())) {
            throw new ServiceException("就餐资格状态不能从 " + current.getEligibilityStatus()
                    + " 变更为 " + targetStatus);
        }
        if (!CanteenBaseConstants.canTransitEligibilityStatus(current.getEligibilityStatus(),
                targetStatus)) {
            throw new ServiceException("就餐资格状态不允许从 " + current.getEligibilityStatus()
                    + " 变更为 " + targetStatus);
        }
        String beforeJson = CanteenSupport.employeeEligibilitySnapshot(current);
        CanteenEmployeeEligibility after = CanteenSupport.copyEmployeeEligibility(current);
        after.setEligibilityStatus(targetStatus);
        String afterJson = CanteenSupport.employeeEligibilitySnapshot(after);
        txService.transition(current, targetStatus, beforeJson, afterJson, reason, operator, key,
                fingerprint);
    }

    // ------------------------------------------------------------ 内部

    private CanteenEmployeeEligibility requireAccessible(Long companyId, Long eligibilityId) {
        CanteenEmployeeEligibility eligibility = eligibilityMapper.selectById(eligibilityId);
        if (eligibility == null || !companyId.equals(eligibility.getCompanyId())) {
            throw new ServiceException("就餐资格不存在或无权访问");
        }
        return eligibility;
    }

    private void validateReferences(Long companyId, Fields fields) {
        if (fields.eligibilityRuleId != null) {
            CanteenEligibilityRule rule = ruleMapper.selectById(fields.eligibilityRuleId);
            if (rule == null || !companyId.equals(rule.getCompanyId())) {
                throw new ServiceException("资格规则不存在或无权访问");
            }
        }
        if (fields.canteenId != null) {
            Canteen canteen = canteenMapper.selectById(fields.canteenId);
            if (canteen == null || !companyId.equals(canteen.getCompanyId())) {
                throw new ServiceException("餐厅不存在或无权访问");
            }
        }
        if (fields.mealPeriodId != null) {
            CanteenMealPeriod period = mealPeriodMapper.selectById(fields.mealPeriodId);
            if (period == null || !companyId.equals(period.getCompanyId())) {
                throw new ServiceException("餐次不存在或无权访问");
            }
            if (fields.canteenId != null && !period.getCanteenId().equals(fields.canteenId)) {
                throw new ServiceException("餐次不属于所选餐厅");
            }
        }
    }

    private static Fields normalizeFields(CanteenEmployeeEligibilityUpsertRequest request) {
        Fields fields = new Fields();
        fields.employeeId = ValueFormats.requireId(request.getEmployeeId(), "员工ID");
        fields.employeeName = ValueFormats.requireText(request.getEmployeeName(), "员工姓名",
                CanteenBaseConstants.EMPLOYEE_NAME_MAX_LEN);
        CanteenSupport.checkOptionalId(request.getDepartmentId(), "部门ID");
        fields.departmentId = request.getDepartmentId();
        fields.departmentName = ValueFormats.trimToNull(request.getDepartmentName(),
                CanteenBaseConstants.DEPARTMENT_NAME_MAX_LEN, "部门名称");
        CanteenSupport.checkOptionalId(request.getEligibilityRuleId(), "资格规则ID");
        fields.eligibilityRuleId = request.getEligibilityRuleId();
        CanteenSupport.checkOptionalId(request.getCanteenId(), "餐厅ID");
        fields.canteenId = request.getCanteenId();
        CanteenSupport.checkOptionalId(request.getMealPeriodId(), "餐次ID");
        fields.mealPeriodId = request.getMealPeriodId();
        if (request.getValidFrom() == null) {
            throw new ServiceException("资格开始日期不能为空");
        }
        fields.validFrom = request.getValidFrom();
        fields.validTo = request.getValidTo();
        if (fields.validTo != null && fields.validTo.isBefore(fields.validFrom)) {
            throw new ServiceException("资格结束日期不能早于开始日期");
        }
        fields.eligibilityStatus = CanteenSupport.normalizeOptionalOrNull(
                request.getEligibilityStatus(), CanteenBaseConstants.ELIGIBILITY_STATUSES,
                "就餐资格状态");
        String sourceType = CanteenSupport.trimToNull(request.getSourceType());
        fields.sourceType = sourceType == null ? CanteenBaseConstants.SOURCE_MANUAL
                : CanteenSupport.normalizeRequired(sourceType, CanteenBaseConstants.SOURCE_TYPES,
                "来源类型");
        fields.sourceReference = ValueFormats.trimToNull(request.getSourceReference(),
                CanteenBaseConstants.SOURCE_REFERENCE_MAX_LEN, "来源业务标识");
        if (!CanteenBaseConstants.SOURCE_MANUAL.equals(fields.sourceType)
                && fields.sourceReference == null) {
            throw new ServiceException("非手工来源必须填写来源业务标识");
        }
        return fields;
    }

    private static void applyFields(CanteenEmployeeEligibility eligibility, Fields fields) {
        eligibility.setEmployeeId(fields.employeeId);
        eligibility.setEmployeeName(fields.employeeName);
        eligibility.setDepartmentId(fields.departmentId);
        eligibility.setDepartmentName(fields.departmentName);
        eligibility.setEligibilityRuleId(fields.eligibilityRuleId);
        eligibility.setCanteenId(fields.canteenId);
        eligibility.setMealPeriodId(fields.mealPeriodId);
        eligibility.setValidFrom(fields.validFrom);
        eligibility.setValidTo(fields.validTo);
        eligibility.setSourceType(fields.sourceType);
        eligibility.setSourceReference(fields.sourceReference);
    }

    private static String fingerprint(String action, Long companyId, Long eligibilityId, Fields fields,
                                      String reason) {
        return RequestFingerprint.of(Arrays.asList(BIZ, action, CanteenSupport.str(companyId),
                CanteenSupport.str(eligibilityId), CanteenSupport.str(fields.employeeId),
                fields.employeeName, CanteenSupport.str(fields.departmentId), fields.departmentName,
                CanteenSupport.str(fields.eligibilityRuleId), CanteenSupport.str(fields.canteenId),
                CanteenSupport.str(fields.mealPeriodId), CanteenSupport.date(fields.validFrom),
                CanteenSupport.date(fields.validTo), fields.eligibilityStatus, fields.sourceType,
                fields.sourceReference, reason));
    }

    private CanteenEmployeeEligibilityVO toVO(CanteenEmployeeEligibility eligibility) {
        CanteenEmployeeEligibilityVO vo = new CanteenEmployeeEligibilityVO();
        vo.setId(ValueFormats.id(eligibility.getId()));
        vo.setCompanyId(ValueFormats.id(eligibility.getCompanyId()));
        vo.setEmployeeId(ValueFormats.id(eligibility.getEmployeeId()));
        vo.setEmployeeName(eligibility.getEmployeeName());
        vo.setDepartmentId(ValueFormats.id(eligibility.getDepartmentId()));
        vo.setDepartmentName(eligibility.getDepartmentName());
        vo.setEligibilityRuleId(ValueFormats.id(eligibility.getEligibilityRuleId()));
        vo.setCanteenId(ValueFormats.id(eligibility.getCanteenId()));
        vo.setMealPeriodId(ValueFormats.id(eligibility.getMealPeriodId()));
        vo.setValidFrom(CanteenSupport.date(eligibility.getValidFrom()));
        vo.setValidTo(CanteenSupport.date(eligibility.getValidTo()));
        vo.setEligibilityStatus(eligibility.getEligibilityStatus());
        vo.setSourceType(eligibility.getSourceType());
        vo.setSourceReference(eligibility.getSourceReference());
        vo.setConfirmedBy(ValueFormats.id(eligibility.getConfirmedBy()));
        vo.setConfirmedAt(ValueFormats.dateTime(eligibility.getConfirmedAt()));
        vo.setCreatedBy(ValueFormats.id(eligibility.getCreatedBy()));
        vo.setCreatedAt(ValueFormats.dateTime(eligibility.getCreatedAt()));
        vo.setUpdatedAt(ValueFormats.dateTime(eligibility.getUpdatedAt()));
        return vo;
    }

    private static final class Fields {
        private Long employeeId;
        private String employeeName;
        private Long departmentId;
        private String departmentName;
        private Long eligibilityRuleId;
        private Long canteenId;
        private Long mealPeriodId;
        private LocalDate validFrom;
        private LocalDate validTo;
        private String eligibilityStatus;
        private String sourceType;
        private String sourceReference;
    }
}
