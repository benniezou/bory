package com.bory.gad.canteen.meal.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.exception.ServiceException;
import com.bory.gad.canteen.base.domain.CanteenEmployeeEligibility;
import com.bory.gad.canteen.base.mapper.CanteenEmployeeEligibilityMapper;
import com.bory.gad.canteen.meal.constants.CanteenMealConstants;
import com.bory.gad.canteen.meal.domain.CanteenEmployeeSubsidy;
import com.bory.gad.canteen.meal.domain.CanteenSubsidyRule;
import com.bory.gad.canteen.meal.mapper.CanteenEmployeeSubsidyMapper;
import com.bory.gad.canteen.meal.mapper.CanteenSubsidyRuleMapper;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 员工就餐补贴计算器。
 *
 * <p>计算口径：
 * <ul>
 *   <li>非 EMPLOYEE 或未指定员工：不参与补贴，补贴金额 0；</li>
 *   <li>EMPLOYEE 员工：先校验 7A 员工就餐资格（存在资格记录则必须有覆盖日期/餐厅/餐次的有效 ACTIVE 记录，
 *       否则拒绝；完全未配置资格记录时允许记账但补贴为 0）；</li>
 *   <li>取覆盖就餐日期的 ACTIVE 员工补贴资格及其 ACTIVE 且在有效期/餐次/部门范围内（部门为空表示不限）的补贴标准；</li>
 *   <li>FIXED_AMOUNT 取固定金额；RATE = 原始金额 × 补贴比例（四舍五入 2 位）；FULL_SUBSIDY = 原始金额；
 *       再按 max_subsidy_amount 封顶且不超过原始金额；</li>
 *   <li>按优先级（生效日期倒序、ID 倒序）命中第一条可用资格，返回快照供业务历史持久化（规则或资格后续变更不影响历史）。</li>
 * </ul>
 */
@Component
public class CanteenMealSubsidyCalculator {

    private static final BigDecimal ZERO_2 = BigDecimal.ZERO.setScale(CanteenMealConstants.AMOUNT_SCALE,
            RoundingMode.HALF_UP);

    private final CanteenEmployeeEligibilityMapper eligibilityMapper;

    private final CanteenEmployeeSubsidyMapper employeeSubsidyMapper;

    private final CanteenSubsidyRuleMapper subsidyRuleMapper;

    public CanteenMealSubsidyCalculator(CanteenEmployeeEligibilityMapper eligibilityMapper,
                                        CanteenEmployeeSubsidyMapper employeeSubsidyMapper,
                                        CanteenSubsidyRuleMapper subsidyRuleMapper) {
        this.eligibilityMapper = eligibilityMapper;
        this.employeeSubsidyMapper = employeeSubsidyMapper;
        this.subsidyRuleMapper = subsidyRuleMapper;
    }

    public Result calculate(Long companyId, Long canteenId, Long mealPeriodId, Long employeeId,
                            Long departmentId, String dinerType, LocalDate mealDate,
                            BigDecimal grossAmount) {
        BigDecimal gross = grossAmount == null ? ZERO_2
                : grossAmount.setScale(CanteenMealConstants.AMOUNT_SCALE, RoundingMode.HALF_UP);
        Result result = new Result();
        result.setGrossAmount(gross);
        result.setSubsidyAmount(ZERO_2);
        if (!CanteenMealConstants.DINER_EMPLOYEE.equals(dinerType) || employeeId == null) {
            result.setEligibilityStatus(CanteenMealConstants.ELIGIBILITY_REQUIRED);
            result.setQualificationStatus(CanteenMealConstants.QUALIFICATION_NONE);
            result.setApplied(false);
            return result;
        }
        Long activeEligibilityCount = eligibilityMapper.selectCount(
                Wrappers.<CanteenEmployeeEligibility>lambdaQuery()
                        .eq(CanteenEmployeeEligibility::getCompanyId, companyId)
                        .eq(CanteenEmployeeEligibility::getEmployeeId, employeeId)
                        .eq(CanteenEmployeeEligibility::getEligibilityStatus,
                                CanteenMealConstants.EMP_SUBSIDY_ACTIVE)
                        .le(CanteenEmployeeEligibility::getValidFrom, mealDate)
                        .and(w -> w.isNull(CanteenEmployeeEligibility::getValidTo)
                                .or().ge(CanteenEmployeeEligibility::getValidTo, mealDate))
                        .and(w -> w.isNull(CanteenEmployeeEligibility::getCanteenId)
                                .or().eq(CanteenEmployeeEligibility::getCanteenId, canteenId))
                        .and(w -> w.isNull(CanteenEmployeeEligibility::getMealPeriodId)
                                .or().eq(CanteenEmployeeEligibility::getMealPeriodId, mealPeriodId)));
        if (activeEligibilityCount == null || activeEligibilityCount <= 0) {
            Long totalEligibilityCount = eligibilityMapper.selectCount(
                    Wrappers.<CanteenEmployeeEligibility>lambdaQuery()
                            .eq(CanteenEmployeeEligibility::getCompanyId, companyId)
                            .eq(CanteenEmployeeEligibility::getEmployeeId, employeeId));
            if (totalEligibilityCount != null && totalEligibilityCount > 0) {
                throw new ServiceException("员工就餐资格无效或已失效，无法记录员工就餐");
            }
            result.setEligibilityStatus(CanteenMealConstants.ELIGIBILITY_NOT_CONFIGURED);
            result.setQualificationStatus(CanteenMealConstants.QUALIFICATION_NONE);
            result.setApplied(false);
            return result;
        }
        result.setEligibilityStatus(CanteenMealConstants.ELIGIBILITY_ACTIVE);
        List<CanteenEmployeeSubsidy> qualifications = employeeSubsidyMapper.selectList(
                Wrappers.<CanteenEmployeeSubsidy>lambdaQuery()
                        .eq(CanteenEmployeeSubsidy::getCompanyId, companyId)
                        .eq(CanteenEmployeeSubsidy::getEmployeeId, employeeId)
                        .eq(CanteenEmployeeSubsidy::getSubsidyStatus,
                                CanteenMealConstants.EMP_SUBSIDY_ACTIVE)
                        .le(CanteenEmployeeSubsidy::getValidFrom, mealDate)
                        .and(w -> w.isNull(CanteenEmployeeSubsidy::getValidTo)
                                .or().ge(CanteenEmployeeSubsidy::getValidTo, mealDate))
                        .orderByDesc(CanteenEmployeeSubsidy::getValidFrom)
                        .orderByDesc(CanteenEmployeeSubsidy::getId));
        if (qualifications == null || qualifications.isEmpty()) {
            result.setQualificationStatus(CanteenMealConstants.QUALIFICATION_NONE);
            return result;
        }
        for (CanteenEmployeeSubsidy qualification : qualifications) {
            CanteenSubsidyRule rule = subsidyRuleMapper.selectById(qualification.getSubsidyRuleId());
            if (!ruleMatches(rule, companyId, mealPeriodId, departmentId, mealDate)) {
                continue;
            }
            BigDecimal subsidy = compute(rule, gross);
            if (subsidy == null) {
                continue;
            }
            result.setSubsidyAmount(subsidy);
            result.setApplied(true);
            result.setQualificationStatus(CanteenMealConstants.QUALIFICATION_ACTIVE);
            result.setEmployeeSubsidyId(qualification.getId());
            result.setRuleId(rule.getId());
            result.setRuleCode(rule.getSubsidyCode());
            result.setRuleName(rule.getSubsidyName());
            result.setSubsidyMethod(rule.getSubsidyMethod());
            result.setRuleSubsidyAmount(rule.getSubsidyAmount());
            result.setRuleSubsidyRate(rule.getSubsidyRate());
            result.setMaxSubsidyAmount(rule.getMaxSubsidyAmount());
            return result;
        }
        result.setQualificationStatus(CanteenMealConstants.QUALIFICATION_RULE_UNAVAILABLE);
        return result;
    }

    private static boolean ruleMatches(CanteenSubsidyRule rule, Long companyId, Long mealPeriodId,
                                       Long departmentId, LocalDate mealDate) {
        if (rule == null || !companyId.equals(rule.getCompanyId())) {
            return false;
        }
        if (!CanteenMealConstants.RULE_STATUS_ACTIVE.equals(rule.getStatus())) {
            return false;
        }
        if (rule.getEffectiveFrom() == null || rule.getEffectiveFrom().isAfter(mealDate)) {
            return false;
        }
        if (rule.getEffectiveTo() != null && rule.getEffectiveTo().isBefore(mealDate)) {
            return false;
        }
        if (rule.getMealPeriodId() != null && !rule.getMealPeriodId().equals(mealPeriodId)) {
            return false;
        }
        return rule.getDepartmentId() == null || rule.getDepartmentId().equals(departmentId);
    }

    private static BigDecimal compute(CanteenSubsidyRule rule, BigDecimal gross) {
        BigDecimal subsidy;
        String method = rule.getSubsidyMethod();
        if (CanteenMealConstants.METHOD_FIXED_AMOUNT.equals(method)) {
            if (rule.getSubsidyAmount() == null) {
                return null;
            }
            subsidy = rule.getSubsidyAmount();
        } else if (CanteenMealConstants.METHOD_RATE.equals(method)) {
            if (rule.getSubsidyRate() == null) {
                return null;
            }
            subsidy = gross.multiply(rule.getSubsidyRate());
        } else if (CanteenMealConstants.METHOD_FULL_SUBSIDY.equals(method)) {
            subsidy = gross;
        } else {
            return null;
        }
        subsidy = subsidy.setScale(CanteenMealConstants.AMOUNT_SCALE, RoundingMode.HALF_UP);
        if (subsidy.compareTo(BigDecimal.ZERO) < 0) {
            subsidy = ZERO_2;
        }
        if (rule.getMaxSubsidyAmount() != null
                && subsidy.compareTo(rule.getMaxSubsidyAmount()) > 0) {
            subsidy = rule.getMaxSubsidyAmount().setScale(CanteenMealConstants.AMOUNT_SCALE,
                    RoundingMode.HALF_UP);
        }
        if (subsidy.compareTo(gross) > 0) {
            subsidy = gross;
        }
        return subsidy;
    }

    /** 补贴计算结果（含命中规则与资格信息，用于落业务历史快照）。 */
    public static class Result {

        private BigDecimal grossAmount;
        private BigDecimal subsidyAmount;
        private boolean applied;
        private String eligibilityStatus;
        private String qualificationStatus;
        private Long employeeSubsidyId;
        private Long ruleId;
        private String ruleCode;
        private String ruleName;
        private String subsidyMethod;
        private BigDecimal ruleSubsidyAmount;
        private BigDecimal ruleSubsidyRate;
        private BigDecimal maxSubsidyAmount;

        public Map<String, Object> toSnapshot() {
            Map<String, Object> snapshot = new LinkedHashMap<>();
            snapshot.put("applied", applied);
            snapshot.put("grossAmount", CanteenMealSupport.decimal(grossAmount));
            snapshot.put("subsidyAmount", CanteenMealSupport.decimal(subsidyAmount));
            snapshot.put("eligibilityStatus", eligibilityStatus);
            snapshot.put("qualificationStatus", qualificationStatus);
            snapshot.put("employeeSubsidyId", employeeSubsidyId);
            snapshot.put("ruleId", ruleId);
            snapshot.put("ruleCode", ruleCode);
            snapshot.put("ruleName", ruleName);
            snapshot.put("subsidyMethod", subsidyMethod);
            snapshot.put("ruleSubsidyAmount", CanteenMealSupport.decimal(ruleSubsidyAmount));
            snapshot.put("ruleSubsidyRate", CanteenMealSupport.decimal(ruleSubsidyRate));
            snapshot.put("maxSubsidyAmount", CanteenMealSupport.decimal(maxSubsidyAmount));
            snapshot.put("calculatedAt", CanteenMealSupport.dateTime(LocalDateTime.now()));
            return snapshot;
        }

        public BigDecimal getGrossAmount() { return grossAmount; }
        public void setGrossAmount(BigDecimal grossAmount) { this.grossAmount = grossAmount; }
        public BigDecimal getSubsidyAmount() { return subsidyAmount; }
        public void setSubsidyAmount(BigDecimal subsidyAmount) { this.subsidyAmount = subsidyAmount; }
        public boolean isApplied() { return applied; }
        public void setApplied(boolean applied) { this.applied = applied; }
        public String getEligibilityStatus() { return eligibilityStatus; }
        public void setEligibilityStatus(String eligibilityStatus) { this.eligibilityStatus = eligibilityStatus; }
        public String getQualificationStatus() { return qualificationStatus; }
        public void setQualificationStatus(String qualificationStatus) { this.qualificationStatus = qualificationStatus; }
        public Long getEmployeeSubsidyId() { return employeeSubsidyId; }
        public void setEmployeeSubsidyId(Long employeeSubsidyId) { this.employeeSubsidyId = employeeSubsidyId; }
        public Long getRuleId() { return ruleId; }
        public void setRuleId(Long ruleId) { this.ruleId = ruleId; }
        public String getRuleCode() { return ruleCode; }
        public void setRuleCode(String ruleCode) { this.ruleCode = ruleCode; }
        public String getRuleName() { return ruleName; }
        public void setRuleName(String ruleName) { this.ruleName = ruleName; }
        public String getSubsidyMethod() { return subsidyMethod; }
        public void setSubsidyMethod(String subsidyMethod) { this.subsidyMethod = subsidyMethod; }
        public BigDecimal getRuleSubsidyAmount() { return ruleSubsidyAmount; }
        public void setRuleSubsidyAmount(BigDecimal ruleSubsidyAmount) { this.ruleSubsidyAmount = ruleSubsidyAmount; }
        public BigDecimal getRuleSubsidyRate() { return ruleSubsidyRate; }
        public void setRuleSubsidyRate(BigDecimal ruleSubsidyRate) { this.ruleSubsidyRate = ruleSubsidyRate; }
        public BigDecimal getMaxSubsidyAmount() { return maxSubsidyAmount; }
        public void setMaxSubsidyAmount(BigDecimal maxSubsidyAmount) { this.maxSubsidyAmount = maxSubsidyAmount; }
    }
}
