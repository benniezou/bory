package com.bory.gad.purchase.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.common.support.RequestFingerprint;
import com.bory.gad.purchase.constants.SupplyActions;
import com.bory.gad.purchase.domain.DirectPurchaseLimit;
import com.bory.gad.purchase.domain.PurchaseExecution;
import com.bory.gad.purchase.dto.DirectPurchaseLimitQuery;
import com.bory.gad.purchase.dto.DirectPurchaseLimitUpsertRequest;
import com.bory.gad.purchase.mapper.DirectPurchaseLimitMapper;
import com.bory.gad.purchase.mapper.PurchaseExecutionMapper;
import com.bory.gad.purchase.service.DirectPurchaseLimitService;
import com.bory.gad.purchase.vo.DirectPurchaseLimitVO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * 零星采购限额实现（GAD-02.1.5 §4）。
 *
 * <p>三重校验按「角色 → 分类 → 单笔金额」顺序拒绝，错误信息点名触发的规则；
 * 拆单三式：同任务同日（式一）、同供应商+分类 30 日（式二）、同经办人月度（式三）。
 */
@Service
public class DirectPurchaseLimitServiceImpl implements DirectPurchaseLimitService {

    static final String BIZ = "GAD_DIRECT_LIMIT";

    static final String ACTION_ENABLE = "ENABLE";

    static final String ACTION_DISABLE = "DISABLE";

    private final DirectPurchaseLimitMapper limitMapper;

    private final PurchaseExecutionMapper executionMapper;

    private final IdempotencyGuard idempotencyGuard;

    private final CompanyScopeResolver companyScopeResolver;

    private final AuditTrail auditTrail;

    public DirectPurchaseLimitServiceImpl(DirectPurchaseLimitMapper limitMapper,
                                          PurchaseExecutionMapper executionMapper,
                                          IdempotencyGuard idempotencyGuard,
                                          CompanyScopeResolver companyScopeResolver,
                                          AuditTrail auditTrail) {
        this.limitMapper = limitMapper;
        this.executionMapper = executionMapper;
        this.idempotencyGuard = idempotencyGuard;
        this.companyScopeResolver = companyScopeResolver;
        this.auditTrail = auditTrail;
    }

    // ------------------------------------------------------------ 查询

    @Override
    public IPage<DirectPurchaseLimitVO> page(DirectPurchaseLimitQuery query) {
        if (query.getCompanyId() == null) {
            throw new ServiceException("缺少公司ID");
        }
        long pageSize = query.getPageSize() <= 0L ? 10L : Math.min(query.getPageSize(), 200L);
        long pageNum = query.getPageNum() <= 0L ? 1L : query.getPageNum();
        LambdaQueryWrapper<DirectPurchaseLimit> wrapper = Wrappers.<DirectPurchaseLimit>lambdaQuery()
                .eq(DirectPurchaseLimit::getCompanyId, query.getCompanyId())
                .eq(StringUtils.hasText(query.getRoleKey()), DirectPurchaseLimit::getRoleKey,
                        trim(query.getRoleKey()))
                .eq(query.getCategoryId() != null, DirectPurchaseLimit::getCategoryId, query.getCategoryId())
                .eq(StringUtils.hasText(query.getStatus()), DirectPurchaseLimit::getStatus,
                        trim(query.getStatus()));
        String keyword = trim(query.getKeyword());
        if (StringUtils.hasText(keyword)) {
            wrapper.like(DirectPurchaseLimit::getLimitName, keyword);
        }
        wrapper.orderByDesc(DirectPurchaseLimit::getUpdatedAt).orderByDesc(DirectPurchaseLimit::getId);
        IPage<DirectPurchaseLimit> source = limitMapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return source.convert(this::toVO);
    }

    @Override
    public DirectPurchaseLimitVO detail(Long companyId, Long id) {
        return toVO(require(companyId, id));
    }

    // ------------------------------------------------------------ 写侧

    @Override
    public String create(DirectPurchaseLimitUpsertRequest request, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        companyScopeResolver.assertWritable(operator.getOperatorId(), request.getCompanyId());
        String key = idempotencyGuard.requireKey(rawKey);
        validate(request);
        String fingerprint = RequestFingerprint.of(java.util.Arrays.asList(BIZ, "CREATE",
                str(request.getCompanyId()), trim(request.getLimitName()), trim(request.getRoleKey()),
                str(request.getCategoryId()), dec(request.getMaxSingleAmount()),
                dec(request.getMaxMonthlyAmount()), dec(request.getMaxSupplierDailyAmount()),
                request.getEffectiveFrom(), request.getEffectiveTo()));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        if (limitMapper.countSameConfig(request.getCompanyId(), trim(request.getRoleKey()),
                request.getCategoryId(), null) > 0) {
            throw new ServiceException("该角色" + (request.getCategoryId() == null ? "（全部分类）" : "与该分类")
                    + "已存在限额配置，请直接调整原配置");
        }
        DirectPurchaseLimit limit = new DirectPurchaseLimit();
        limit.setCompanyId(request.getCompanyId());
        applyEditable(limit, request);
        limit.setStatus(DirectPurchaseLimit.STATUS_ACTIVE);
        try {
            return String.valueOf(insertTx(limit, operator, key, fingerprint));
        } catch (org.springframework.dao.DuplicateKeyException ex) {
            throw new ServiceException("并发创建冲突：同角色+分类的限额已存在，请刷新后重试");
        }
    }

    @Override
    public void update(DirectPurchaseLimitUpsertRequest request, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        companyScopeResolver.assertWritable(operator.getOperatorId(), request.getCompanyId());
        String key = idempotencyGuard.requireKey(rawKey);
        DirectPurchaseLimit current = require(request.getCompanyId(), request.getId());
        OptimisticLockUtils.requireVersion(request.getVersion(), "零星采购限额");
        validate(request);
        String fingerprint = RequestFingerprint.of(java.util.Arrays.asList(BIZ, "UPDATE",
                str(current.getId()), str(request.getVersion()), trim(request.getLimitName()),
                trim(request.getRoleKey()), str(request.getCategoryId()),
                dec(request.getMaxSingleAmount()), dec(request.getMaxMonthlyAmount()),
                dec(request.getMaxSupplierDailyAmount()), request.getEffectiveFrom(),
                request.getEffectiveTo(), trim(request.getReason())));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        if (limitMapper.countSameConfig(current.getCompanyId(), trim(request.getRoleKey()),
                request.getCategoryId(), current.getId()) > 0) {
            throw new ServiceException("调整后的角色+分类与既有限额重复，请合并配置");
        }
        DirectPurchaseLimit patch = new DirectPurchaseLimit();
        patch.setId(current.getId());
        patch.setCompanyId(current.getCompanyId());
        patch.setVersionNo(request.getVersion());
        applyEditable(patch, request);
        patch.setUpdatedBy(operator.getOperatorId());
        patch.setUpdatedAt(LocalDateTime.now());
        updateTx(patch, current, operator, key, fingerprint);
    }

    @Override
    public void enable(Long companyId, Long id, Integer version, String rawKey) {
        transition(companyId, id, version, rawKey, DirectPurchaseLimit.STATUS_DISABLED,
                DirectPurchaseLimit.STATUS_ACTIVE, ACTION_ENABLE, null);
    }

    @Override
    public void disable(Long companyId, Long id, Integer version, String reason, String rawKey) {
        String text = requireText(reason, "停用原因", 500);
        transition(companyId, id, version, rawKey, DirectPurchaseLimit.STATUS_ACTIVE,
                DirectPurchaseLimit.STATUS_DISABLED, ACTION_DISABLE, text);
    }

    @Override
    public void remove(Long companyId, Long id, Integer version, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        DirectPurchaseLimit current = require(companyId, id);
        OptimisticLockUtils.requireVersion(version, "零星采购限额");
        if (!current.getVersionNo().equals(version)) {
            throw new ServiceException("限额已被他人修改（当前版本 " + current.getVersionNo() + "），请刷新后重试");
        }
        if (DirectPurchaseLimit.STATUS_ACTIVE.equals(current.getStatus())) {
            throw new ServiceException("启用中的限额不能直接删除，请先停用");
        }
        String fingerprint = RequestFingerprint.of(java.util.Arrays.asList(BIZ, "REMOVE", str(companyId),
                str(id), str(version)));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        removeTx(current, operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 执行时校验

    /** 命中的限额 + 授权依据（三重校验：角色 → 分类 → 金额）。 */
    private static final class LimitMatch {
        DirectPurchaseLimit limit;
        String basis;
    }

    /** 任一环节不满足即抛「点名规则」异常；命中返回最宽限额（max_single_amount 最大）。 */
    private LimitMatch matchLimit(Long companyId, Long executorUserId, Long categoryId,
                                  LocalDate purchaseDate, boolean assertAmount, BigDecimal amount) {
        List<String> roles = limitMapper.selectUserRoleKeys(executorUserId);
        if (roles.isEmpty()) {
            throw new ServiceException("【角色规则】经办人没有有效的系统角色，不允许零星采购");
        }
        List<DirectPurchaseLimit> limits = limitMapper.selectEffective(companyId, purchaseDate);
        if (limits.isEmpty()) {
            throw new ServiceException("【限额规则】当前没有生效的零星采购限额配置，不允许直接采购");
        }
        Set<String> roleSet = new HashSet<>(roles);
        DirectPurchaseLimit best = null;
        boolean anyRole = false;
        for (DirectPurchaseLimit limit : limits) {
            if (!roleSet.contains(limit.getRoleKey())) {
                continue;
            }
            anyRole = true;
            if (limit.getCategoryId() != null && !limit.getCategoryId().equals(categoryId)) {
                continue;
            }
            // 取最宽限额（单笔上限最大）作为授权依据
            if (best == null || limit.getMaxSingleAmount().compareTo(best.getMaxSingleAmount()) > 0) {
                best = limit;
            }
        }
        if (!anyRole) {
            throw new ServiceException("【角色规则】经办人角色不在任何零星采购限额的授权角色内：" + roles);
        }
        if (best == null) {
            throw new ServiceException("【分类规则】该物品分类不在经办人角色可用的限额分类范围内");
        }
        if (assertAmount && amount != null && amount.compareTo(best.getMaxSingleAmount()) > 0) {
            throw new ServiceException("【金额规则】单笔金额 " + amount.toPlainString() + " 超过限额 "
                    + best.getLimitName() + " 的单笔上限 " + best.getMaxSingleAmount().toPlainString());
        }
        LimitMatch match = new LimitMatch();
        match.limit = best;
        match.basis = best.getCategoryId() == null
                ? PurchaseExecution.AUTH_ROLE_LIMIT : PurchaseExecution.AUTH_CATEGORY_LIMIT;
        return match;
    }

    @Override
    public String assertDirectPurchaseAllowed(Long companyId, Long executorUserId, Long categoryId,
                                              LocalDate purchaseDate, BigDecimal singleAmount) {
        LimitMatch match = matchLimit(companyId, executorUserId, categoryId,
                purchaseDate == null ? LocalDate.now() : purchaseDate, true, singleAmount);
        if (match.basis == null || match.basis.isEmpty()) {
            match.basis = PurchaseExecution.AUTH_AMOUNT_LIMIT;
        }
        return match.basis;
    }

    @Override
    public String assertNoSplitAvoidance(Long companyId, Long taskId, Long supplierId, Long categoryId,
                                         LocalDate purchaseDate, Long executorUserId,
                                         BigDecimal singleAmount, Long excludeExecutionId) {
        LocalDate date = purchaseDate == null ? LocalDate.now() : purchaseDate;
        LimitMatch match = matchLimit(companyId, executorUserId, categoryId, date, false, singleAmount);
        DirectPurchaseLimit limit = match.limit;
        BigDecimal amount = singleAmount == null ? BigDecimal.ZERO : singleAmount;
        // 式一：同任务同日直采（金额侧），已有同日直采且合并后超单笔上限 → 拆单嫌疑
        long sameDayCount = executionMapper.countDirectSameTaskSameDay(companyId, taskId, date, excludeExecutionId);
        if (sameDayCount > 0) {
            BigDecimal sameDaySum = executionMapper.sumDirectSameTaskSameDay(companyId, taskId, date,
                    excludeExecutionId);
            BigDecimal merged = nvl(sameDaySum).add(amount);
            if (merged.compareTo(limit.getMaxSingleAmount()) > 0) {
                throw new ServiceException("【拆单规避-式一】同一任务同日直采 " + sameDayCount + " 笔累计 "
                        + merged.toPlainString() + "，合并后超过单笔上限 "
                        + limit.getMaxSingleAmount().toPlainString() + "，疑似拆单，请走采购订单");
            }
        }
        // 式二：同供应商+分类近 30 日累计
        if (limit.getMaxSupplierDailyAmount() != null) {
            BigDecimal rolling30 = nvl(executionMapper.sumDirectSupplierCategory30d(companyId, supplierId,
                    categoryId, excludeExecutionId)).add(amount);
            if (rolling30.compareTo(limit.getMaxSupplierDailyAmount()) > 0) {
                throw new ServiceException("【拆单规避-式二】同供应商+分类近 30 日直采累计 "
                        + rolling30.toPlainString() + " 将超过上限 "
                        + limit.getMaxSupplierDailyAmount().toPlainString());
            }
        }
        // 式三：同经办人自然月累计
        if (limit.getMaxMonthlyAmount() != null) {
            LocalDate monthStart = date.withDayOfMonth(1);
            LocalDate monthEnd = monthStart.withDayOfMonth(monthStart.lengthOfMonth());
            BigDecimal monthly = nvl(executionMapper.sumDirectMonthlyByExecutor(companyId, executorUserId,
                    monthStart, monthEnd, excludeExecutionId)).add(amount);
            if (monthly.compareTo(limit.getMaxMonthlyAmount()) > 0) {
                throw new ServiceException("【拆单规避-式三】经办人 " + monthStart.getMonthValue()
                        + " 月直采累计 " + monthly.toPlainString() + " 将超过月度上限 "
                        + limit.getMaxMonthlyAmount().toPlainString());
            }
        }
        return "限额[" + limit.getLimitName() + "]三重校验通过；同日同任务直采 " + sameDayCount
                + " 笔未触发改量上限，30 日/月度累计未超限";
    }

    // ------------------------------------------------------------ 事务段

    @Transactional(rollbackFor = Exception.class)
    Long insertTx(DirectPurchaseLimit limit, OperatorContext operator, String key, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        limit.setVersionNo(0);
        limit.setDelFlag("0");
        limit.setCreatedBy(operator.getOperatorId());
        limit.setCreatedAt(now);
        limit.setUpdatedBy(operator.getOperatorId());
        limit.setUpdatedAt(now);
        limitMapper.insert(limit);
        auditTrail.logStatus(limit.getCompanyId(), BIZ, limit.getId(), StatusLog.DIM_BUSINESS,
                null, limit.getStatus(), "CREATE", operator, null);
        idempotencyGuard.record(BIZ, key, fingerprint, limit.getId(),
                limit.getCompanyId(), operator.getOperatorId());
        return limit.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    void updateTx(DirectPurchaseLimit patch, DirectPurchaseLimit current, OperatorContext operator,
                  String key, String fingerprint) {
        int rows = limitMapper.updateById(patch);
        OptimisticLockUtils.checkUpdated(rows, "零星采购限额");
        idempotencyGuard.record(BIZ, key, fingerprint, patch.getId(),
                patch.getCompanyId(), operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    void transitionTx(DirectPurchaseLimit current, String toStatus, String reason,
                      OperatorContext operator, String key, String fingerprint) {
        DirectPurchaseLimit patch = new DirectPurchaseLimit();
        patch.setId(current.getId());
        patch.setCompanyId(current.getCompanyId());
        patch.setVersionNo(current.getVersionNo());
        patch.setStatus(toStatus);
        if (reason != null) {
            patch.setReason(reason);
        }
        patch.setUpdatedBy(operator.getOperatorId());
        patch.setUpdatedAt(LocalDateTime.now());
        int rows = limitMapper.updateById(patch);
        OptimisticLockUtils.checkUpdated(rows, "零星采购限额");
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getStatus(), toStatus,
                DirectPurchaseLimit.STATUS_ACTIVE.equals(toStatus) ? ACTION_ENABLE : ACTION_DISABLE,
                operator, reason);
        idempotencyGuard.record(BIZ, key, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    void removeTx(DirectPurchaseLimit current, OperatorContext operator, String key, String fingerprint) {
        int rows = limitMapper.deleteById(current.getId());
        OptimisticLockUtils.checkUpdated(rows, "零星采购限额");
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getStatus(), "DELETED", SupplyActions.REMOVE, operator, null);
        idempotencyGuard.record(BIZ, key, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    private void transition(Long companyId, Long id, Integer version, String rawKey,
                            String expectFrom, String toStatus, String action, String reason) {
        OperatorContext operator = OperatorContext.current();
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        DirectPurchaseLimit current = require(companyId, id);
        OptimisticLockUtils.requireVersion(version, "零星采购限额");
        if (!current.getVersionNo().equals(version)) {
            throw new ServiceException("限额已被他人修改（当前版本 " + current.getVersionNo() + "），请刷新后重试");
        }
        if (!expectFrom.equals(current.getStatus())) {
            throw new ServiceException("当前状态 " + current.getStatus() + " 不支持「" + action + "」操作");
        }
        if (DirectPurchaseLimit.STATUS_ACTIVE.equals(toStatus)
                && limitMapper.countSameConfig(companyId, current.getRoleKey(), current.getCategoryId(), id) > 0) {
            throw new ServiceException("启用失败：同角色+分类已存在其他生效限额");
        }
        String fingerprint = RequestFingerprint.of(java.util.Arrays.asList(BIZ, action, str(companyId),
                str(id), str(version), reason == null ? "" : reason));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        transitionTx(current, toStatus, reason, operator, key, fingerprint);
    }

    // ------------------------------------------------------------ helpers

    private void validate(DirectPurchaseLimitUpsertRequest request) {
        requireText(request.getLimitName(), "限额名称", 200);
        requireText(request.getRoleKey(), "授权角色标识", 64);
        if (request.getMaxSingleAmount() == null
                || request.getMaxSingleAmount().compareTo(BigDecimal.ZERO) <= 0) {
            throw new ServiceException("单笔直接采购上限必须大于 0");
        }
        requireNotNegative(request.getMaxMonthlyAmount(), "月度累计上限");
        requireNotNegative(request.getMaxSupplierDailyAmount(), "供应商+分类累计上限");
        if (request.getMaxMonthlyAmount() != null
                && request.getMaxMonthlyAmount().compareTo(request.getMaxSingleAmount()) < 0) {
            throw new ServiceException("月度累计上限不得低于单笔上限");
        }
        String currency = trimToNull(request.getCurrencyCode());
        if (currency != null && currency.length() != 3) {
            throw new ServiceException("币种需为 3 位 ISO 代码");
        }
        parseDate(request.getEffectiveFrom(), "生效日", true);
        LocalDate to = parseDate(request.getEffectiveTo(), "失效日", false);
        if (to != null && to.isBefore(parseDate(request.getEffectiveFrom(), "生效日", false))) {
            throw new ServiceException("失效日不能早于生效日");
        }
    }

    private void applyEditable(DirectPurchaseLimit limit, DirectPurchaseLimitUpsertRequest request) {
        limit.setLimitName(request.getLimitName().trim());
        limit.setRoleKey(request.getRoleKey().trim());
        limit.setCategoryId(request.getCategoryId());
        limit.setMaxSingleAmount(request.getMaxSingleAmount());
        limit.setMaxMonthlyAmount(request.getMaxMonthlyAmount());
        limit.setMaxSupplierDailyAmount(request.getMaxSupplierDailyAmount());
        String currency = trimToNull(request.getCurrencyCode());
        limit.setCurrencyCode(currency == null ? "CNY" : currency);
        limit.setEffectiveFrom(parseDate(request.getEffectiveFrom(), "生效日", true));
        limit.setEffectiveTo(parseDate(request.getEffectiveTo(), "失效日", false));
        limit.setReason(trimToNull(request.getReason()));
    }

    private DirectPurchaseLimitVO toVO(DirectPurchaseLimit limit) {
        DirectPurchaseLimitVO vo = new DirectPurchaseLimitVO();
        vo.setId(str(limit.getId()));
        vo.setCompanyId(str(limit.getCompanyId()));
        vo.setLimitName(limit.getLimitName());
        vo.setRoleKey(limit.getRoleKey());
        if (limit.getCategoryId() != null) {
            vo.setCategoryId(str(limit.getCategoryId()));
            vo.setCategoryName(limitMapper.selectCategoryName(limit.getCompanyId(), limit.getCategoryId()));
        }
        vo.setMaxSingleAmount(dec(limit.getMaxSingleAmount()));
        vo.setMaxMonthlyAmount(dec(limit.getMaxMonthlyAmount()));
        vo.setMaxSupplierDailyAmount(dec(limit.getMaxSupplierDailyAmount()));
        vo.setCurrencyCode(limit.getCurrencyCode());
        vo.setEffectiveFrom(limit.getEffectiveFrom() == null ? null : limit.getEffectiveFrom().toString());
        vo.setEffectiveTo(limit.getEffectiveTo() == null ? null : limit.getEffectiveTo().toString());
        vo.setStatus(limit.getStatus());
        vo.setReason(limit.getReason());
        vo.setVersion(limit.getVersionNo());
        vo.setCreatedBy(str(limit.getCreatedBy()));
        vo.setCreatedAt(limit.getCreatedAt() == null ? null : limit.getCreatedAt().toString());
        vo.setUpdatedBy(str(limit.getUpdatedBy()));
        vo.setUpdatedAt(limit.getUpdatedAt() == null ? null : limit.getUpdatedAt().toString());
        return vo;
    }

    private DirectPurchaseLimit require(Long companyId, Long id) {
        if (companyId == null || id == null) {
            throw new ServiceException("缺少公司ID或限额ID");
        }
        DirectPurchaseLimit current = limitMapper.selectOne(Wrappers.<DirectPurchaseLimit>lambdaQuery()
                .eq(DirectPurchaseLimit::getId, id)
                .eq(DirectPurchaseLimit::getCompanyId, companyId)
                .last("LIMIT 1"));
        if (current == null) {
            throw new ServiceException("零星采购限额不存在或无权访问");
        }
        return current;
    }

    private static LocalDate parseDate(String value, String label, boolean required) {
        if (!StringUtils.hasText(value)) {
            if (required) {
                throw new ServiceException(label + "不能为空");
            }
            return null;
        }
        try {
            return LocalDate.parse(value.trim());
        } catch (DateTimeParseException ex) {
            throw new ServiceException(label + "格式需为 yyyy-MM-dd");
        }
    }

    private static BigDecimal nvl(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }

    private static String str(Long value) {
        return value == null ? "" : String.valueOf(value);
    }

    private static String str(Integer value) {
        return value == null ? "" : String.valueOf(value);
    }

    private static String dec(BigDecimal value) {
        return value == null ? null : value.toPlainString();
    }

    private static String trim(String value) {
        return value == null ? "" : value.trim();
    }

    private static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private static String requireText(String value, String label, int maxLength) {
        String text = trimToNull(value);
        if (text == null) {
            throw new ServiceException(label + "不能为空");
        }
        if (text.length() > maxLength) {
            throw new ServiceException(label + "超长，最多 " + maxLength + " 字符");
        }
        return text;
    }

    private static void requireNotNegative(BigDecimal value, String label) {
        if (value != null && value.compareTo(BigDecimal.ZERO) < 0) {
            throw new ServiceException(label + "不能为负数");
        }
    }
}
