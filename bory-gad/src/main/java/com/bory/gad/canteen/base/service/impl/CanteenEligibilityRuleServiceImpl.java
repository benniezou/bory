package com.bory.gad.canteen.base.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.canteen.base.constants.CanteenBaseConstants;
import com.bory.gad.canteen.base.domain.Canteen;
import com.bory.gad.canteen.base.domain.CanteenEligibilityRule;
import com.bory.gad.canteen.base.domain.CanteenMealPeriod;
import com.bory.gad.canteen.base.dto.CanteenEligibilityRuleQuery;
import com.bory.gad.canteen.base.dto.CanteenEligibilityRuleUpsertRequest;
import com.bory.gad.canteen.base.dto.CanteenStatusRequest;
import com.bory.gad.canteen.base.mapper.CanteenEligibilityRuleMapper;
import com.bory.gad.canteen.base.mapper.CanteenMapper;
import com.bory.gad.canteen.base.mapper.CanteenMealPeriodMapper;
import com.bory.gad.canteen.base.service.ICanteenEligibilityRuleService;
import com.bory.gad.canteen.base.vo.CanteenEligibilityRuleVO;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.common.support.RequestFingerprint;
import com.bory.gad.common.support.ValueFormats;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 员工就餐资格规则编排：规则编码公司内唯一且不可修改；适用餐厅/餐次须归属本公司且相互匹配；
 * 启用中的规则禁止修改（须先停用）；状态 DRAFT/ACTIVE/INACTIVE 按矩阵流转。
 */
@Service
public class CanteenEligibilityRuleServiceImpl implements ICanteenEligibilityRuleService {

    private static final String BIZ = CanteenBaseConstants.BIZ_ELIGIBILITY_RULE;

    private final CanteenEligibilityRuleTxService txService;

    private final CanteenEligibilityRuleMapper ruleMapper;

    private final CanteenMapper canteenMapper;

    private final CanteenMealPeriodMapper mealPeriodMapper;

    private final IdempotencyGuard idempotencyGuard;

    private final CompanyScopeResolver companyScopeResolver;

    public CanteenEligibilityRuleServiceImpl(CanteenEligibilityRuleTxService txService,
                                             CanteenEligibilityRuleMapper ruleMapper,
                                             CanteenMapper canteenMapper,
                                             CanteenMealPeriodMapper mealPeriodMapper,
                                             IdempotencyGuard idempotencyGuard,
                                             CompanyScopeResolver companyScopeResolver) {
        this.txService = txService;
        this.ruleMapper = ruleMapper;
        this.canteenMapper = canteenMapper;
        this.mealPeriodMapper = mealPeriodMapper;
        this.idempotencyGuard = idempotencyGuard;
        this.companyScopeResolver = companyScopeResolver;
    }

    @Override
    public IPage<CanteenEligibilityRuleVO> page(CanteenEligibilityRuleQuery query) {
        if (query == null) {
            throw new ServiceException("查询条件不能为空");
        }
        Long companyId = CanteenSupport.requireCompany(query.getCompanyId());
        long pageNum = CanteenSupport.pageNum(query.getPageNum());
        long pageSize = CanteenSupport.pageSize(query.getPageSize());
        Page<CanteenEligibilityRule> page = new Page<>(pageNum, pageSize);
        var wrapper = Wrappers.<CanteenEligibilityRule>lambdaQuery()
                .eq(CanteenEligibilityRule::getCompanyId, companyId)
                .eq(query.getCanteenId() != null, CanteenEligibilityRule::getCanteenId,
                        query.getCanteenId())
                .eq(query.getMealPeriodId() != null, CanteenEligibilityRule::getMealPeriodId,
                        query.getMealPeriodId())
                .eq(StringUtils.hasText(query.getStatus()), CanteenEligibilityRule::getStatus,
                        CanteenSupport.normalizeOptionalOrNull(query.getStatus(),
                                CanteenBaseConstants.RULE_STATUSES, "资格规则状态"))
                .orderByDesc(CanteenEligibilityRule::getCreatedAt)
                .orderByDesc(CanteenEligibilityRule::getId);
        if (StringUtils.hasText(query.getKeyword())) {
            String keyword = query.getKeyword().trim();
            wrapper.and(w -> w.like(CanteenEligibilityRule::getRuleCode, keyword)
                    .or().like(CanteenEligibilityRule::getRuleName, keyword));
        }
        IPage<CanteenEligibilityRule> source = ruleMapper.selectPage(page, wrapper);
        if (source == null) {
            return new Page<>(pageNum, pageSize, 0);
        }
        Page<CanteenEligibilityRuleVO> result = new Page<>(source.getCurrent(), source.getSize(),
                source.getTotal());
        List<CanteenEligibilityRule> records = source.getRecords() == null ? List.of()
                : source.getRecords();
        result.setRecords(records.stream().map(this::toVO).collect(Collectors.toList()));
        return result;
    }

    @Override
    public CanteenEligibilityRuleVO detail(Long companyId, Long id) {
        Long resolvedCompanyId = CanteenSupport.requireCompany(companyId);
        Long ruleId = ValueFormats.requireId(id, "资格规则ID");
        return toVO(requireAccessible(resolvedCompanyId, ruleId));
    }

    @Override
    public String create(CanteenEligibilityRuleUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = CanteenSupport.requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        Fields fields = normalizeFields(request);
        if (fields.ruleCode == null) {
            throw new ServiceException("资格规则编码不能为空");
        }
        String initialStatus = fields.status == null
                ? CanteenBaseConstants.RULE_STATUS_ACTIVE : fields.status;
        if (!CanteenBaseConstants.RULE_STATUS_DRAFT.equals(initialStatus)
                && !CanteenBaseConstants.RULE_STATUS_ACTIVE.equals(initialStatus)) {
            throw new ServiceException("新建资格规则状态仅支持 DRAFT 或 ACTIVE");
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
        requireUniqueCode(companyId, fields.ruleCode);
        validateScope(companyId, fields.canteenId, fields.mealPeriodId);
        CanteenEligibilityRule rule = new CanteenEligibilityRule();
        rule.setCompanyId(companyId);
        rule.setRuleCode(fields.ruleCode);
        applyFields(rule, fields);
        rule.setStatus(initialStatus);
        rule.setCreatedBy(operator.getOperatorId());
        String afterJson = CanteenSupport.eligibilityRuleSnapshot(rule);
        return String.valueOf(txService.create(rule, afterJson, reason, operator, key, fingerprint));
    }

    @Override
    public void update(CanteenEligibilityRuleUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = CanteenSupport.requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        Long ruleId = ValueFormats.requireId(request.getId(), "资格规则ID");
        Fields fields = normalizeFields(request);
        String reason = CanteenSupport.reasonOrDefault(request.getChangeReason(),
                CanteenBaseConstants.DEFAULT_UPDATE_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = fingerprint(CanteenBaseConstants.ACTION_UPDATE, companyId, ruleId, fields,
                reason);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        CanteenEligibilityRule current = requireAccessible(companyId, ruleId);
        if (!CanteenBaseConstants.RULE_STATUS_DRAFT.equals(current.getStatus())
                && !CanteenBaseConstants.RULE_STATUS_INACTIVE.equals(current.getStatus())) {
            throw new ServiceException("启用中的资格规则不允许修改，请先停用");
        }
        if (fields.ruleCode != null && !fields.ruleCode.equals(current.getRuleCode())) {
            throw new ServiceException("资格规则编码不允许修改");
        }
        if (fields.status != null && !fields.status.equals(current.getStatus())) {
            throw new ServiceException("资格规则状态请通过状态变更接口维护");
        }
        validateScope(companyId, fields.canteenId, fields.mealPeriodId);
        String beforeJson = CanteenSupport.eligibilityRuleSnapshot(current);
        CanteenEligibilityRule after = CanteenSupport.copyEligibilityRule(current);
        applyFields(after, fields);
        String afterJson = CanteenSupport.eligibilityRuleSnapshot(after);
        txService.update(current, after, beforeJson, afterJson, reason, operator, key, fingerprint);
    }

    @Override
    public void changeStatus(Long companyId, Long id, CanteenStatusRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = CanteenSupport.requireCompany(companyId);
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long ruleId = ValueFormats.requireId(id, "资格规则ID");
        String targetStatus = CanteenSupport.normalizeRequired(
                CanteenSupport.firstNonBlank(request.getTargetStatus(), request.getStatus()),
                CanteenBaseConstants.RULE_STATUSES, "目标状态");
        String reason = CanteenSupport.reasonOrDefault(
                CanteenSupport.firstNonBlank(request.getChangeReason(), request.getReason()),
                CanteenBaseConstants.DEFAULT_STATUS_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, CanteenBaseConstants.ACTION_STATUS,
                CanteenSupport.str(resolvedCompanyId), CanteenSupport.str(ruleId), targetStatus, reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        CanteenEligibilityRule current = requireAccessible(resolvedCompanyId, ruleId);
        if (targetStatus.equals(current.getStatus())) {
            throw new ServiceException("资格规则状态不能从 " + current.getStatus()
                    + " 变更为 " + targetStatus);
        }
        if (!CanteenBaseConstants.canTransitRuleStatus(current.getStatus(), targetStatus)) {
            throw new ServiceException("资格规则状态不允许从 " + current.getStatus()
                    + " 变更为 " + targetStatus);
        }
        String beforeJson = CanteenSupport.eligibilityRuleSnapshot(current);
        CanteenEligibilityRule after = CanteenSupport.copyEligibilityRule(current);
        after.setStatus(targetStatus);
        String afterJson = CanteenSupport.eligibilityRuleSnapshot(after);
        txService.transition(current, targetStatus, beforeJson, afterJson, reason, operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 内部

    private CanteenEligibilityRule requireAccessible(Long companyId, Long ruleId) {
        CanteenEligibilityRule rule = ruleMapper.selectById(ruleId);
        if (rule == null || !companyId.equals(rule.getCompanyId())) {
            throw new ServiceException("资格规则不存在或无权访问");
        }
        return rule;
    }

    private void requireUniqueCode(Long companyId, String ruleCode) {
        Long count = ruleMapper.selectCount(Wrappers.<CanteenEligibilityRule>lambdaQuery()
                .eq(CanteenEligibilityRule::getCompanyId, companyId)
                .eq(CanteenEligibilityRule::getRuleCode, ruleCode));
        if (count != null && count > 0L) {
            throw new ServiceException("资格规则编码已存在");
        }
    }

    private void validateScope(Long companyId, Long canteenId, Long mealPeriodId) {
        if (canteenId != null) {
            Canteen canteen = canteenMapper.selectById(canteenId);
            if (canteen == null || !companyId.equals(canteen.getCompanyId())) {
                throw new ServiceException("餐厅不存在或无权访问");
            }
        }
        if (mealPeriodId != null) {
            CanteenMealPeriod period = mealPeriodMapper.selectById(mealPeriodId);
            if (period == null || !companyId.equals(period.getCompanyId())) {
                throw new ServiceException("餐次不存在或无权访问");
            }
            if (canteenId != null && !period.getCanteenId().equals(canteenId)) {
                throw new ServiceException("餐次不属于所选餐厅");
            }
        }
    }

    private static Fields normalizeFields(CanteenEligibilityRuleUpsertRequest request) {
        Fields fields = new Fields();
        fields.ruleCode = ValueFormats.trimToNull(request.getRuleCode(),
                CanteenBaseConstants.CODE_MAX_LEN, "资格规则编码");
        fields.ruleName = ValueFormats.requireText(request.getRuleName(), "资格规则名称",
                CanteenBaseConstants.NAME_MAX_LEN);
        fields.employeeType = ValueFormats.trimToNull(request.getEmployeeType(),
                CanteenBaseConstants.EMPLOYEE_TYPE_MAX_LEN, "适用员工类型");
        CanteenSupport.checkOptionalId(request.getDepartmentId(), "适用部门ID");
        fields.departmentId = request.getDepartmentId();
        CanteenSupport.checkOptionalId(request.getMealPeriodId(), "适用餐次ID");
        fields.mealPeriodId = request.getMealPeriodId();
        CanteenSupport.checkOptionalId(request.getCanteenId(), "适用餐厅ID");
        fields.canteenId = request.getCanteenId();
        fields.dailyLimit = CanteenSupport.optionalIntegerNotNegative(request.getDailyLimit(),
                "每日就餐次数上限");
        if (request.getEffectiveFrom() == null) {
            throw new ServiceException("生效日期不能为空");
        }
        fields.effectiveFrom = request.getEffectiveFrom();
        fields.effectiveTo = request.getEffectiveTo();
        if (fields.effectiveTo != null && fields.effectiveTo.isBefore(fields.effectiveFrom)) {
            throw new ServiceException("失效日期不能早于生效日期");
        }
        fields.status = CanteenSupport.normalizeOptionalOrNull(request.getStatus(),
                CanteenBaseConstants.RULE_STATUSES, "资格规则状态");
        fields.remark = ValueFormats.trimToNull(request.getRemark(),
                CanteenBaseConstants.REMARK_LONG_MAX_LEN, "备注");
        return fields;
    }

    private static void applyFields(CanteenEligibilityRule rule, Fields fields) {
        rule.setRuleName(fields.ruleName);
        rule.setEmployeeType(fields.employeeType);
        rule.setDepartmentId(fields.departmentId);
        rule.setMealPeriodId(fields.mealPeriodId);
        rule.setCanteenId(fields.canteenId);
        rule.setDailyLimit(fields.dailyLimit);
        rule.setEffectiveFrom(fields.effectiveFrom);
        rule.setEffectiveTo(fields.effectiveTo);
        rule.setRemark(fields.remark);
    }

    private static String fingerprint(String action, Long companyId, Long ruleId, Fields fields,
                                      String reason) {
        return RequestFingerprint.of(Arrays.asList(BIZ, action, CanteenSupport.str(companyId),
                CanteenSupport.str(ruleId), fields.ruleCode, fields.ruleName, fields.employeeType,
                CanteenSupport.str(fields.departmentId), CanteenSupport.str(fields.mealPeriodId),
                CanteenSupport.str(fields.canteenId), CanteenSupport.str(fields.dailyLimit),
                CanteenSupport.date(fields.effectiveFrom), CanteenSupport.date(fields.effectiveTo),
                fields.status, fields.remark, reason));
    }

    private CanteenEligibilityRuleVO toVO(CanteenEligibilityRule rule) {
        CanteenEligibilityRuleVO vo = new CanteenEligibilityRuleVO();
        vo.setId(ValueFormats.id(rule.getId()));
        vo.setCompanyId(ValueFormats.id(rule.getCompanyId()));
        vo.setRuleCode(rule.getRuleCode());
        vo.setRuleName(rule.getRuleName());
        vo.setEmployeeType(rule.getEmployeeType());
        vo.setDepartmentId(ValueFormats.id(rule.getDepartmentId()));
        vo.setMealPeriodId(ValueFormats.id(rule.getMealPeriodId()));
        vo.setCanteenId(ValueFormats.id(rule.getCanteenId()));
        vo.setDailyLimit(rule.getDailyLimit());
        vo.setEffectiveFrom(CanteenSupport.date(rule.getEffectiveFrom()));
        vo.setEffectiveTo(CanteenSupport.date(rule.getEffectiveTo()));
        vo.setStatus(rule.getStatus());
        vo.setRemark(rule.getRemark());
        vo.setCreatedAt(ValueFormats.dateTime(rule.getCreatedAt()));
        vo.setUpdatedAt(ValueFormats.dateTime(rule.getUpdatedAt()));
        return vo;
    }

    private static final class Fields {
        private String ruleCode;
        private String ruleName;
        private String employeeType;
        private Long departmentId;
        private Long mealPeriodId;
        private Long canteenId;
        private Integer dailyLimit;
        private LocalDate effectiveFrom;
        private LocalDate effectiveTo;
        private String status;
        private String remark;
    }
}
