package com.bory.gad.canteen.meal.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.canteen.base.domain.CanteenMealPeriod;
import com.bory.gad.canteen.base.dto.CanteenStatusRequest;
import com.bory.gad.canteen.base.mapper.CanteenMealPeriodMapper;
import com.bory.gad.canteen.meal.constants.CanteenMealConstants;
import com.bory.gad.canteen.meal.domain.CanteenSubsidyRule;
import com.bory.gad.canteen.meal.dto.CanteenSubsidyRuleQuery;
import com.bory.gad.canteen.meal.dto.CanteenSubsidyRuleUpsertRequest;
import com.bory.gad.canteen.meal.mapper.CanteenSubsidyRuleMapper;
import com.bory.gad.canteen.meal.service.ICanteenSubsidyRuleService;
import com.bory.gad.canteen.meal.vo.CanteenSubsidyRuleVO;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.common.support.RequestFingerprint;
import com.bory.gad.common.support.ValueFormats;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 餐饮补贴标准编排：编码同公司唯一，仅 DRAFT 可编辑且编码不可变；
 * 状态按 DRAFT→ACTIVE/INACTIVE、ACTIVE↔INACTIVE 矩阵流转。
 */
@Service
public class CanteenSubsidyRuleServiceImpl implements ICanteenSubsidyRuleService {

    private static final String BIZ = CanteenMealConstants.BIZ_SUBSIDY_RULE;

    private final CanteenSubsidyRuleTxService txService;

    private final CanteenSubsidyRuleMapper ruleMapper;

    private final CanteenMealPeriodMapper mealPeriodMapper;

    private final IdempotencyGuard idempotencyGuard;

    private final CompanyScopeResolver companyScopeResolver;

    public CanteenSubsidyRuleServiceImpl(CanteenSubsidyRuleTxService txService,
                                         CanteenSubsidyRuleMapper ruleMapper,
                                         CanteenMealPeriodMapper mealPeriodMapper,
                                         IdempotencyGuard idempotencyGuard,
                                         CompanyScopeResolver companyScopeResolver) {
        this.txService = txService;
        this.ruleMapper = ruleMapper;
        this.mealPeriodMapper = mealPeriodMapper;
        this.idempotencyGuard = idempotencyGuard;
        this.companyScopeResolver = companyScopeResolver;
    }

    @Override
    public IPage<CanteenSubsidyRuleVO> page(CanteenSubsidyRuleQuery query) {
        if (query == null) {
            throw new ServiceException("查询条件不能为空");
        }
        Long companyId = CanteenMealSupport.requireCompany(query.getCompanyId());
        long pageNum = CanteenMealSupport.pageNum(query.getPageNum());
        long pageSize = CanteenMealSupport.pageSize(query.getPageSize());
        String employeeType = CanteenMealSupport.upperOrNull(query.getEmployeeType());
        String subsidyMethod = CanteenMealSupport.normalizeOptionalOrNull(query.getSubsidyMethod(),
                CanteenMealConstants.SUBSIDY_METHODS, "补贴方式");
        String status = CanteenMealSupport.normalizeOptionalOrNull(query.getStatus(),
                CanteenMealConstants.RULE_STATUSES, "补贴标准状态");
        var wrapper = Wrappers.<CanteenSubsidyRule>lambdaQuery()
                .eq(CanteenSubsidyRule::getCompanyId, companyId)
                .eq(employeeType != null, CanteenSubsidyRule::getEmployeeType, employeeType)
                .eq(query.getDepartmentId() != null, CanteenSubsidyRule::getDepartmentId,
                        query.getDepartmentId())
                .eq(query.getMealPeriodId() != null, CanteenSubsidyRule::getMealPeriodId,
                        query.getMealPeriodId())
                .eq(subsidyMethod != null, CanteenSubsidyRule::getSubsidyMethod, subsidyMethod)
                .eq(status != null, CanteenSubsidyRule::getStatus, status)
                .orderByDesc(CanteenSubsidyRule::getCreatedAt)
                .orderByDesc(CanteenSubsidyRule::getId);
        if (StringUtils.hasText(query.getKeyword())) {
            String keyword = query.getKeyword().trim();
            wrapper.and(w -> w.like(CanteenSubsidyRule::getSubsidyCode, keyword)
                    .or().like(CanteenSubsidyRule::getSubsidyName, keyword));
        }
        IPage<CanteenSubsidyRule> source = ruleMapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        if (source == null) {
            return new Page<>(pageNum, pageSize, 0);
        }
        Page<CanteenSubsidyRuleVO> result = new Page<>(source.getCurrent(), source.getSize(),
                source.getTotal());
        List<CanteenSubsidyRule> records = source.getRecords() == null ? List.of()
                : source.getRecords();
        result.setRecords(records.stream().map(this::toVO).collect(Collectors.toList()));
        return result;
    }

    @Override
    public CanteenSubsidyRuleVO detail(Long companyId, Long id) {
        Long resolvedCompanyId = CanteenMealSupport.requireCompany(companyId);
        Long ruleId = ValueFormats.requireId(id, "补贴标准ID");
        return toVO(requireAccessible(resolvedCompanyId, ruleId));
    }

    @Override
    public String create(CanteenSubsidyRuleUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = CanteenMealSupport.requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        Fields fields = normalizeFields(request);
        if (fields.status != null
                && !CanteenMealConstants.RULE_STATUS_DRAFT.equals(fields.status)) {
            throw new ServiceException("新建补贴标准状态仅支持 DRAFT");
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
        long duplicates = ruleMapper.selectCount(Wrappers.<CanteenSubsidyRule>lambdaQuery()
                .eq(CanteenSubsidyRule::getCompanyId, companyId)
                .eq(CanteenSubsidyRule::getSubsidyCode, fields.subsidyCode));
        if (duplicates > 0) {
            throw new ServiceException("补贴标准编码已存在");
        }
        CanteenSubsidyRule rule = new CanteenSubsidyRule();
        rule.setCompanyId(companyId);
        rule.setSubsidyCode(fields.subsidyCode);
        applyFields(rule, fields);
        rule.setStatus(CanteenMealConstants.RULE_STATUS_DRAFT);
        rule.setCreatedBy(operator.getOperatorId());
        return String.valueOf(txService.create(rule, reason, operator, key, fingerprint));
    }

    @Override
    public void update(CanteenSubsidyRuleUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = CanteenMealSupport.requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        Long ruleId = ValueFormats.requireId(request.getId(), "补贴标准ID");
        Fields fields = normalizeFields(request);
        String reason = CanteenMealSupport.reasonOrDefault(request.getChangeReason(),
                CanteenMealConstants.DEFAULT_UPDATE_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = fingerprint(CanteenMealConstants.ACTION_UPDATE, companyId, ruleId, fields,
                reason);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        CanteenSubsidyRule current = requireAccessible(companyId, ruleId);
        if (!CanteenMealConstants.RULE_STATUS_DRAFT.equals(current.getStatus())) {
            throw new ServiceException("仅草稿状态的补贴标准允许修改");
        }
        if (!fields.subsidyCode.equals(current.getSubsidyCode())) {
            throw new ServiceException("补贴标准编码不允许修改");
        }
        if (fields.status != null && !fields.status.equals(current.getStatus())) {
            throw new ServiceException("补贴标准状态请通过状态变更接口维护");
        }
        validateReferences(companyId, fields);
        CanteenSubsidyRule after = CanteenMealSupport.copySubsidyRule(current);
        applyFields(after, fields);
        txService.update(current, after, reason, operator, key, fingerprint);
    }

    @Override
    public void changeStatus(Long companyId, Long id, CanteenStatusRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = CanteenMealSupport.requireCompany(companyId);
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long ruleId = ValueFormats.requireId(id, "补贴标准ID");
        String targetStatus = CanteenMealSupport.normalizeRequired(
                CanteenMealSupport.firstNonBlank(request.getTargetStatus(), request.getStatus()),
                CanteenMealConstants.RULE_STATUSES, "目标状态");
        String reason = CanteenMealSupport.reasonOrDefault(
                CanteenMealSupport.firstNonBlank(request.getChangeReason(), request.getReason()),
                CanteenMealConstants.DEFAULT_STATUS_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, CanteenMealConstants.ACTION_STATUS,
                CanteenMealSupport.str(resolvedCompanyId), CanteenMealSupport.str(ruleId), targetStatus,
                reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        CanteenSubsidyRule current = requireAccessible(resolvedCompanyId, ruleId);
        if (targetStatus.equals(current.getStatus())) {
            throw new ServiceException("补贴标准状态不能从 " + current.getStatus()
                    + " 变更为 " + targetStatus);
        }
        if (!CanteenMealConstants.canTransitSubsidyRuleStatus(current.getStatus(), targetStatus)) {
            throw new ServiceException("补贴标准状态不允许从 " + current.getStatus()
                    + " 变更为 " + targetStatus);
        }
        txService.transition(current, targetStatus, reason, operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 内部

    private CanteenSubsidyRule requireAccessible(Long companyId, Long ruleId) {
        CanteenSubsidyRule rule = ruleMapper.selectById(ruleId);
        if (rule == null || !companyId.equals(rule.getCompanyId())) {
            throw new ServiceException("补贴标准不存在或无权访问");
        }
        return rule;
    }

    private void validateReferences(Long companyId, Fields fields) {
        if (fields.mealPeriodId != null) {
            CanteenMealPeriod period = mealPeriodMapper.selectById(fields.mealPeriodId);
            if (period == null || !companyId.equals(period.getCompanyId())) {
                throw new ServiceException("餐次不存在或无权访问");
            }
        }
    }

    private static Fields normalizeFields(CanteenSubsidyRuleUpsertRequest request) {
        Fields fields = new Fields();
        fields.subsidyCode = ValueFormats.requireText(request.getSubsidyCode(), "补贴标准编码",
                CanteenMealConstants.CODE_MAX_LEN);
        fields.subsidyName = ValueFormats.requireText(request.getSubsidyName(), "补贴标准名称",
                CanteenMealConstants.NAME_MAX_LEN);
        String employeeType = ValueFormats.trimToNull(request.getEmployeeType(),
                CanteenMealConstants.EMPLOYEE_TYPE_MAX_LEN, "员工类型");
        fields.employeeType = employeeType == null ? null : employeeType.toUpperCase();
        CanteenMealSupport.checkOptionalId(request.getDepartmentId(), "部门ID");
        fields.departmentId = request.getDepartmentId();
        CanteenMealSupport.checkOptionalId(request.getMealPeriodId(), "餐次ID");
        fields.mealPeriodId = request.getMealPeriodId();
        fields.subsidyMethod = CanteenMealSupport.normalizeRequired(request.getSubsidyMethod(),
                CanteenMealConstants.SUBSIDY_METHODS, "补贴方式");
        if (CanteenMealConstants.METHOD_FIXED_AMOUNT.equals(fields.subsidyMethod)) {
            if (request.getSubsidyAmount() == null) {
                throw new ServiceException("固定金额补贴必须填写补贴金额");
            }
            fields.subsidyAmount = CanteenMealSupport.normalizeAmount(request.getSubsidyAmount(),
                    "补贴金额");
            if (request.getSubsidyRate() != null) {
                throw new ServiceException("固定金额补贴不允许填写补贴比例");
            }
            fields.subsidyRate = null;
        } else if (CanteenMealConstants.METHOD_RATE.equals(fields.subsidyMethod)) {
            if (request.getSubsidyRate() == null) {
                throw new ServiceException("比例补贴必须填写补贴比例");
            }
            if (request.getSubsidyRate().compareTo(BigDecimal.ZERO) <= 0
                    || request.getSubsidyRate().compareTo(BigDecimal.ONE) > 0) {
                throw new ServiceException("补贴比例必须大于 0 且不超过 1");
            }
            fields.subsidyRate = request.getSubsidyRate();
            if (request.getSubsidyAmount() != null) {
                throw new ServiceException("比例补贴不允许填写补贴金额");
            }
            fields.subsidyAmount = null;
        } else {
            if (request.getSubsidyAmount() != null || request.getSubsidyRate() != null) {
                throw new ServiceException("全额补贴不允许填写补贴金额或补贴比例");
            }
            fields.subsidyAmount = null;
            fields.subsidyRate = null;
        }
        fields.maxSubsidyAmount = CanteenMealSupport.optionalAmount(request.getMaxSubsidyAmount(),
                "封顶金额");
        fields.currencyCode = CanteenMealSupport.requireCurrency(request.getCurrencyCode());
        if (request.getEffectiveFrom() == null) {
            throw new ServiceException("生效日期不能为空");
        }
        fields.effectiveFrom = request.getEffectiveFrom();
        fields.effectiveTo = request.getEffectiveTo();
        if (fields.effectiveTo != null && fields.effectiveTo.isBefore(fields.effectiveFrom)) {
            throw new ServiceException("失效日期不能早于生效日期");
        }
        fields.status = CanteenMealSupport.normalizeOptionalOrNull(request.getStatus(),
                CanteenMealConstants.RULE_STATUSES, "补贴标准状态");
        return fields;
    }

    private static void applyFields(CanteenSubsidyRule rule, Fields fields) {
        rule.setSubsidyName(fields.subsidyName);
        rule.setEmployeeType(fields.employeeType);
        rule.setDepartmentId(fields.departmentId);
        rule.setMealPeriodId(fields.mealPeriodId);
        rule.setSubsidyMethod(fields.subsidyMethod);
        rule.setSubsidyAmount(fields.subsidyAmount);
        rule.setSubsidyRate(fields.subsidyRate);
        rule.setMaxSubsidyAmount(fields.maxSubsidyAmount);
        rule.setCurrencyCode(fields.currencyCode);
        rule.setEffectiveFrom(fields.effectiveFrom);
        rule.setEffectiveTo(fields.effectiveTo);
    }

    private static String fingerprint(String action, Long companyId, Long ruleId, Fields fields,
                                      String reason) {
        return RequestFingerprint.of(Arrays.asList(BIZ, action, CanteenMealSupport.str(companyId),
                CanteenMealSupport.str(ruleId), fields.subsidyCode, fields.subsidyName,
                fields.employeeType, CanteenMealSupport.str(fields.departmentId),
                CanteenMealSupport.str(fields.mealPeriodId), fields.subsidyMethod,
                CanteenMealSupport.str(fields.subsidyAmount), CanteenMealSupport.str(fields.subsidyRate),
                CanteenMealSupport.str(fields.maxSubsidyAmount), fields.currencyCode,
                CanteenMealSupport.date(fields.effectiveFrom),
                CanteenMealSupport.date(fields.effectiveTo), fields.status, reason));
    }

    private CanteenSubsidyRuleVO toVO(CanteenSubsidyRule rule) {
        CanteenSubsidyRuleVO vo = new CanteenSubsidyRuleVO();
        vo.setId(ValueFormats.id(rule.getId()));
        vo.setCompanyId(ValueFormats.id(rule.getCompanyId()));
        vo.setSubsidyCode(rule.getSubsidyCode());
        vo.setSubsidyName(rule.getSubsidyName());
        vo.setEmployeeType(rule.getEmployeeType());
        vo.setDepartmentId(ValueFormats.id(rule.getDepartmentId()));
        vo.setMealPeriodId(ValueFormats.id(rule.getMealPeriodId()));
        vo.setSubsidyMethod(rule.getSubsidyMethod());
        vo.setSubsidyAmount(ValueFormats.decimal(rule.getSubsidyAmount()));
        vo.setSubsidyRate(ValueFormats.decimal(rule.getSubsidyRate()));
        vo.setMaxSubsidyAmount(ValueFormats.decimal(rule.getMaxSubsidyAmount()));
        vo.setCurrencyCode(rule.getCurrencyCode());
        vo.setEffectiveFrom(CanteenMealSupport.date(rule.getEffectiveFrom()));
        vo.setEffectiveTo(CanteenMealSupport.date(rule.getEffectiveTo()));
        vo.setStatus(rule.getStatus());
        vo.setCreatedBy(ValueFormats.id(rule.getCreatedBy()));
        vo.setCreatedAt(ValueFormats.dateTime(rule.getCreatedAt()));
        vo.setUpdatedAt(ValueFormats.dateTime(rule.getUpdatedAt()));
        return vo;
    }

    private static final class Fields {
        private String subsidyCode;
        private String subsidyName;
        private String employeeType;
        private Long departmentId;
        private Long mealPeriodId;
        private String subsidyMethod;
        private BigDecimal subsidyAmount;
        private BigDecimal subsidyRate;
        private BigDecimal maxSubsidyAmount;
        private String currencyCode;
        private LocalDate effectiveFrom;
        private LocalDate effectiveTo;
        private String status;
    }
}
