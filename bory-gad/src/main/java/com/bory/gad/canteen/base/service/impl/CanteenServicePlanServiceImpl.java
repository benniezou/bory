package com.bory.gad.canteen.base.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.canteen.base.constants.CanteenBaseConstants;
import com.bory.gad.canteen.base.domain.Canteen;
import com.bory.gad.canteen.base.domain.CanteenMealPeriod;
import com.bory.gad.canteen.base.domain.CanteenMenu;
import com.bory.gad.canteen.base.domain.CanteenServicePlan;
import com.bory.gad.canteen.base.dto.CanteenActionRequest;
import com.bory.gad.canteen.base.dto.CanteenServicePlanQuery;
import com.bory.gad.canteen.base.dto.CanteenServicePlanUpsertRequest;
import com.bory.gad.canteen.base.mapper.CanteenMapper;
import com.bory.gad.canteen.base.mapper.CanteenMealPeriodMapper;
import com.bory.gad.canteen.base.mapper.CanteenMenuMapper;
import com.bory.gad.canteen.base.mapper.CanteenServicePlanMapper;
import com.bory.gad.canteen.base.service.ICanteenServicePlanService;
import com.bory.gad.canteen.base.vo.CanteenServicePlanVO;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.common.support.RequestFingerprint;
import com.bory.gad.common.support.ValueFormats;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 员工餐厅供餐计划编排：计划编号由编号规则引擎生成；新建固定 PLANNED，仅待供餐计划可修改；
 * 状态 PLANNED→READY→SERVING→COMPLETED，任意非终态可 CANCELLED（需原因）；实际份数不得超过计划份数。
 */
@Service
public class CanteenServicePlanServiceImpl implements ICanteenServicePlanService {

    private static final String BIZ = CanteenBaseConstants.BIZ_SERVICE_PLAN;

    private final CanteenServicePlanTxService txService;

    private final CanteenServicePlanMapper planMapper;

    private final CanteenMapper canteenMapper;

    private final CanteenMealPeriodMapper mealPeriodMapper;

    private final CanteenMenuMapper menuMapper;

    private final IdempotencyGuard idempotencyGuard;

    private final CompanyScopeResolver companyScopeResolver;

    public CanteenServicePlanServiceImpl(CanteenServicePlanTxService txService,
                                         CanteenServicePlanMapper planMapper,
                                         CanteenMapper canteenMapper,
                                         CanteenMealPeriodMapper mealPeriodMapper,
                                         CanteenMenuMapper menuMapper,
                                         IdempotencyGuard idempotencyGuard,
                                         CompanyScopeResolver companyScopeResolver) {
        this.txService = txService;
        this.planMapper = planMapper;
        this.canteenMapper = canteenMapper;
        this.mealPeriodMapper = mealPeriodMapper;
        this.menuMapper = menuMapper;
        this.idempotencyGuard = idempotencyGuard;
        this.companyScopeResolver = companyScopeResolver;
    }

    @Override
    public IPage<CanteenServicePlanVO> page(CanteenServicePlanQuery query) {
        if (query == null) {
            throw new ServiceException("查询条件不能为空");
        }
        Long companyId = CanteenSupport.requireCompany(query.getCompanyId());
        long pageNum = CanteenSupport.pageNum(query.getPageNum());
        long pageSize = CanteenSupport.pageSize(query.getPageSize());
        Page<CanteenServicePlan> page = new Page<>(pageNum, pageSize);
        var wrapper = Wrappers.<CanteenServicePlan>lambdaQuery()
                .eq(CanteenServicePlan::getCompanyId, companyId)
                .eq(query.getCanteenId() != null, CanteenServicePlan::getCanteenId, query.getCanteenId())
                .eq(query.getMealPeriodId() != null, CanteenServicePlan::getMealPeriodId,
                        query.getMealPeriodId())
                .eq(StringUtils.hasText(query.getServiceStatus()), CanteenServicePlan::getServiceStatus,
                        CanteenSupport.normalizeOptionalOrNull(query.getServiceStatus(),
                                CanteenBaseConstants.PLAN_STATUSES, "供餐计划状态"))
                .ge(query.getServiceDateFrom() != null, CanteenServicePlan::getServiceDate,
                        query.getServiceDateFrom())
                .le(query.getServiceDateTo() != null, CanteenServicePlan::getServiceDate,
                        query.getServiceDateTo())
                .orderByDesc(CanteenServicePlan::getServiceDate)
                .orderByDesc(CanteenServicePlan::getId);
        if (StringUtils.hasText(query.getKeyword())) {
            String keyword = query.getKeyword().trim();
            wrapper.and(w -> w.like(CanteenServicePlan::getPlanNo, keyword)
                    .or().like(CanteenServicePlan::getPlanName, keyword));
        }
        IPage<CanteenServicePlan> source = planMapper.selectPage(page, wrapper);
        if (source == null) {
            return new Page<>(pageNum, pageSize, 0);
        }
        Page<CanteenServicePlanVO> result = new Page<>(source.getCurrent(), source.getSize(),
                source.getTotal());
        List<CanteenServicePlan> records = source.getRecords() == null ? List.of() : source.getRecords();
        result.setRecords(records.stream().map(this::toVO).collect(Collectors.toList()));
        return result;
    }

    @Override
    public CanteenServicePlanVO detail(Long companyId, Long id) {
        Long resolvedCompanyId = CanteenSupport.requireCompany(companyId);
        Long planId = ValueFormats.requireId(id, "供餐计划ID");
        return toVO(requireAccessible(resolvedCompanyId, planId));
    }

    @Override
    public String create(CanteenServicePlanUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = CanteenSupport.requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        Long canteenId = ValueFormats.requireId(request.getCanteenId(), "餐厅ID");
        Fields fields = normalizeFields(request);
        if (fields.serviceStatus != null
                && !CanteenBaseConstants.PLAN_STATUS_PLANNED.equals(fields.serviceStatus)) {
            throw new ServiceException("新建供餐计划状态仅支持 PLANNED");
        }
        if (fields.actualPortions != null && fields.actualPortions.compareTo(BigDecimal.ZERO) != 0) {
            throw new ServiceException("新建供餐计划实际供餐份数必须为 0");
        }
        checkActualPortions(fields.actualPortions, fields.plannedPortions);
        String reason = CanteenSupport.reasonOrDefault(request.getChangeReason(),
                CanteenBaseConstants.DEFAULT_CREATE_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = fingerprint(CanteenBaseConstants.ACTION_CREATE, companyId, null, canteenId,
                fields, reason);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        Canteen canteen = requireCanteen(companyId, canteenId);
        if (!CanteenBaseConstants.CANTEEN_STATUS_ACTIVE.equals(canteen.getStatus())) {
            throw new ServiceException("仅启用状态餐厅可创建供餐计划");
        }
        requireMealPeriod(companyId, fields.mealPeriodId, canteenId);
        validateMenu(companyId, fields.menuId, canteenId, true);
        requireUniquePeriod(canteenId, fields.serviceDate, fields.mealPeriodId, null);
        CanteenServicePlan plan = new CanteenServicePlan();
        plan.setCompanyId(companyId);
        plan.setCanteenId(canteenId);
        plan.setPlanName(fields.planName);
        plan.setServiceDate(fields.serviceDate);
        plan.setMealPeriodId(fields.mealPeriodId);
        plan.setMenuId(fields.menuId);
        plan.setExpectedPeople(fields.expectedPeople);
        plan.setPlannedPortions(fields.plannedPortions);
        plan.setActualPortions(BigDecimal.ZERO);
        plan.setServiceStatus(CanteenBaseConstants.PLAN_STATUS_PLANNED);
        plan.setRemark(fields.remark);
        plan.setCreatedBy(operator.getOperatorId());
        return String.valueOf(txService.create(plan, reason, operator, key, fingerprint));
    }

    @Override
    public void update(CanteenServicePlanUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = CanteenSupport.requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        Long planId = ValueFormats.requireId(request.getId(), "供餐计划ID");
        Fields fields = normalizeFields(request);
        if (fields.actualPortions != null && fields.actualPortions.compareTo(BigDecimal.ZERO) != 0) {
            throw new ServiceException("实际供餐份数请通过完成供餐接口维护");
        }
        checkActualPortions(fields.actualPortions, fields.plannedPortions);
        String reason = CanteenSupport.reasonOrDefault(request.getChangeReason(),
                CanteenBaseConstants.DEFAULT_UPDATE_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        CanteenServicePlan current = requireAccessible(companyId, planId);
        Long canteenId = current.getCanteenId();
        String fingerprint = fingerprint(CanteenBaseConstants.ACTION_UPDATE, companyId, planId, canteenId,
                fields, reason);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        if (!CanteenBaseConstants.PLAN_STATUS_PLANNED.equals(current.getServiceStatus())) {
            throw new ServiceException("仅待供餐计划允许修改");
        }
        if (request.getCanteenId() != null && !request.getCanteenId().equals(canteenId)) {
            throw new ServiceException("供餐计划所属餐厅不允许修改");
        }
        if (fields.serviceStatus != null && !fields.serviceStatus.equals(current.getServiceStatus())) {
            throw new ServiceException("供餐计划状态请通过状态变更接口维护");
        }
        requireCanteen(companyId, canteenId);
        requireMealPeriod(companyId, fields.mealPeriodId, canteenId);
        validateMenu(companyId, fields.menuId, canteenId, true);
        requireUniquePeriod(canteenId, fields.serviceDate, fields.mealPeriodId, planId);
        String beforeJson = CanteenSupport.servicePlanSnapshot(current);
        CanteenServicePlan after = CanteenSupport.copyServicePlan(current);
        after.setPlanName(fields.planName);
        after.setServiceDate(fields.serviceDate);
        after.setMealPeriodId(fields.mealPeriodId);
        after.setMenuId(fields.menuId);
        after.setExpectedPeople(fields.expectedPeople);
        after.setPlannedPortions(fields.plannedPortions);
        after.setRemark(fields.remark);
        String afterJson = CanteenSupport.servicePlanSnapshot(after);
        txService.update(current, after, beforeJson, afterJson, reason, operator, key, fingerprint);
    }

    @Override
    public void ready(Long companyId, Long id, CanteenActionRequest request, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = CanteenSupport.requireCompany(companyId);
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long planId = ValueFormats.requireId(id, "供餐计划ID");
        String rawReason = request == null ? null
                : CanteenSupport.firstNonBlank(request.getReason(), request.getChangeReason());
        String reason = CanteenSupport.reasonOrDefault(rawReason,
                CanteenBaseConstants.DEFAULT_PLAN_READY_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, CanteenBaseConstants.ACTION_READY,
                CanteenSupport.str(resolvedCompanyId), CanteenSupport.str(planId), reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        CanteenServicePlan current = requireAccessible(resolvedCompanyId, planId);
        checkTransition(current.getServiceStatus(), CanteenBaseConstants.PLAN_STATUS_READY);
        String beforeJson = CanteenSupport.servicePlanSnapshot(current);
        CanteenServicePlan after = CanteenSupport.copyServicePlan(current);
        after.setServiceStatus(CanteenBaseConstants.PLAN_STATUS_READY);
        after.setConfirmedBy(operator.getOperatorId());
        after.setConfirmedAt(LocalDateTime.now());
        String afterJson = CanteenSupport.servicePlanSnapshot(after);
        txService.transition(current, after, CanteenBaseConstants.HISTORY_CHANGE_CONFIRM,
                CanteenBaseConstants.ACTION_READY, beforeJson, afterJson, reason, operator, key,
                fingerprint);
    }

    @Override
    public void serve(Long companyId, Long id, CanteenActionRequest request, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = CanteenSupport.requireCompany(companyId);
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long planId = ValueFormats.requireId(id, "供餐计划ID");
        String rawReason = request == null ? null
                : CanteenSupport.firstNonBlank(request.getReason(), request.getChangeReason());
        String reason = CanteenSupport.reasonOrDefault(rawReason,
                CanteenBaseConstants.DEFAULT_PLAN_SERVE_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, CanteenBaseConstants.ACTION_SERVE,
                CanteenSupport.str(resolvedCompanyId), CanteenSupport.str(planId), reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        CanteenServicePlan current = requireAccessible(resolvedCompanyId, planId);
        checkTransition(current.getServiceStatus(), CanteenBaseConstants.PLAN_STATUS_SERVING);
        String beforeJson = CanteenSupport.servicePlanSnapshot(current);
        CanteenServicePlan after = CanteenSupport.copyServicePlan(current);
        after.setServiceStatus(CanteenBaseConstants.PLAN_STATUS_SERVING);
        String afterJson = CanteenSupport.servicePlanSnapshot(after);
        txService.transition(current, after, CanteenBaseConstants.HISTORY_CHANGE_STATUS,
                CanteenBaseConstants.ACTION_SERVE, beforeJson, afterJson, reason, operator, key,
                fingerprint);
    }

    @Override
    public void complete(Long companyId, Long id, CanteenActionRequest request, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = CanteenSupport.requireCompany(companyId);
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long planId = ValueFormats.requireId(id, "供餐计划ID");
        String rawReason = request == null ? null
                : CanteenSupport.firstNonBlank(request.getReason(), request.getChangeReason());
        String reason = CanteenSupport.reasonOrDefault(rawReason,
                CanteenBaseConstants.DEFAULT_PLAN_COMPLETE_REASON);
        BigDecimal actualPortions = request == null ? null
                : CanteenSupport.optionalNotNegative(request.getActualPortions(), "实际供餐份数");
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, CanteenBaseConstants.ACTION_COMPLETE,
                CanteenSupport.str(resolvedCompanyId), CanteenSupport.str(planId), reason,
                CanteenSupport.decimal(actualPortions)));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        CanteenServicePlan current = requireAccessible(resolvedCompanyId, planId);
        checkTransition(current.getServiceStatus(), CanteenBaseConstants.PLAN_STATUS_COMPLETED);
        if (actualPortions != null && current.getPlannedPortions() != null
                && actualPortions.compareTo(current.getPlannedPortions()) > 0) {
            throw new ServiceException("实际供餐份数不能超过计划供餐份数");
        }
        String beforeJson = CanteenSupport.servicePlanSnapshot(current);
        CanteenServicePlan after = CanteenSupport.copyServicePlan(current);
        after.setServiceStatus(CanteenBaseConstants.PLAN_STATUS_COMPLETED);
        after.setCompletedAt(LocalDateTime.now());
        if (actualPortions != null) {
            after.setActualPortions(actualPortions);
        }
        String afterJson = CanteenSupport.servicePlanSnapshot(after);
        txService.transition(current, after, CanteenBaseConstants.HISTORY_CHANGE_STATUS,
                CanteenBaseConstants.ACTION_COMPLETE, beforeJson, afterJson, reason, operator, key,
                fingerprint);
    }

    @Override
    public void cancel(Long companyId, Long id, CanteenActionRequest request, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = CanteenSupport.requireCompany(companyId);
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long planId = ValueFormats.requireId(id, "供餐计划ID");
        String rawReason = request == null ? null
                : CanteenSupport.firstNonBlank(request.getReason(), request.getChangeReason());
        String reason = ValueFormats.requireText(rawReason, "取消原因",
                CanteenBaseConstants.REASON_MAX_LEN);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, CanteenBaseConstants.ACTION_CANCEL,
                CanteenSupport.str(resolvedCompanyId), CanteenSupport.str(planId), reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        CanteenServicePlan current = requireAccessible(resolvedCompanyId, planId);
        checkTransition(current.getServiceStatus(), CanteenBaseConstants.PLAN_STATUS_CANCELLED);
        String beforeJson = CanteenSupport.servicePlanSnapshot(current);
        CanteenServicePlan after = CanteenSupport.copyServicePlan(current);
        after.setServiceStatus(CanteenBaseConstants.PLAN_STATUS_CANCELLED);
        String afterJson = CanteenSupport.servicePlanSnapshot(after);
        txService.transition(current, after, CanteenBaseConstants.HISTORY_CHANGE_CANCEL,
                CanteenBaseConstants.ACTION_CANCEL, beforeJson, afterJson, reason, operator, key,
                fingerprint);
    }

    // ------------------------------------------------------------ 内部

    private CanteenServicePlan requireAccessible(Long companyId, Long planId) {
        CanteenServicePlan plan = planMapper.selectById(planId);
        if (plan == null || !companyId.equals(plan.getCompanyId())) {
            throw new ServiceException("供餐计划不存在或无权访问");
        }
        return plan;
    }

    private Canteen requireCanteen(Long companyId, Long canteenId) {
        Canteen canteen = canteenMapper.selectById(canteenId);
        if (canteen == null || !companyId.equals(canteen.getCompanyId())) {
            throw new ServiceException("餐厅不存在或无权访问");
        }
        return canteen;
    }

    private void requireMealPeriod(Long companyId, Long mealPeriodId, Long canteenId) {
        CanteenMealPeriod period = mealPeriodMapper.selectById(mealPeriodId);
        if (period == null || !companyId.equals(period.getCompanyId())) {
            throw new ServiceException("餐次不存在或无权访问");
        }
        if (!period.getCanteenId().equals(canteenId)) {
            throw new ServiceException("餐次与供餐计划餐厅不一致");
        }
    }

    private void validateMenu(Long companyId, Long menuId, Long canteenId, boolean requirePublished) {
        if (menuId == null) {
            return;
        }
        CanteenMenu menu = menuMapper.selectById(menuId);
        if (menu == null || !companyId.equals(menu.getCompanyId())) {
            throw new ServiceException("菜单不存在或无权访问");
        }
        if (!menu.getCanteenId().equals(canteenId)) {
            throw new ServiceException("关联菜单与供餐计划餐厅不一致");
        }
        if (requirePublished && !CanteenBaseConstants.MENU_STATUS_PUBLISHED.equals(menu.getStatus())) {
            throw new ServiceException("关联菜单必须为已发布状态");
        }
    }

    private void requireUniquePeriod(Long canteenId, LocalDate serviceDate, Long mealPeriodId,
                                     Long excludePlanId) {
        Long count = planMapper.selectCount(Wrappers.<CanteenServicePlan>lambdaQuery()
                .eq(CanteenServicePlan::getCanteenId, canteenId)
                .eq(CanteenServicePlan::getServiceDate, serviceDate)
                .eq(CanteenServicePlan::getMealPeriodId, mealPeriodId)
                .ne(excludePlanId != null, CanteenServicePlan::getId, excludePlanId));
        if (count != null && count > 0L) {
            throw new ServiceException("同餐厅同日期同餐次供餐计划已存在");
        }
    }

    private static void checkActualPortions(BigDecimal actualPortions, BigDecimal plannedPortions) {
        if (actualPortions != null && plannedPortions != null
                && actualPortions.compareTo(plannedPortions) > 0) {
            throw new ServiceException("实际供餐份数不能超过计划供餐份数");
        }
    }

    private static void checkTransition(String currentStatus, String targetStatus) {
        if (targetStatus.equals(currentStatus)) {
            throw new ServiceException("供餐计划状态不能从 " + currentStatus + " 变更为 " + targetStatus);
        }
        if (!CanteenBaseConstants.canTransitPlanStatus(currentStatus, targetStatus)) {
            throw new ServiceException("供餐计划状态不允许从 " + currentStatus + " 变更为 " + targetStatus);
        }
    }

    private static Fields normalizeFields(CanteenServicePlanUpsertRequest request) {
        Fields fields = new Fields();
        fields.planName = ValueFormats.requireText(request.getPlanName(), "计划名称",
                CanteenBaseConstants.NAME_MAX_LEN);
        if (request.getServiceDate() == null) {
            throw new ServiceException("供餐日期不能为空");
        }
        fields.serviceDate = request.getServiceDate();
        fields.mealPeriodId = ValueFormats.requireId(request.getMealPeriodId(), "餐次ID");
        CanteenSupport.checkOptionalId(request.getMenuId(), "菜单ID");
        fields.menuId = request.getMenuId();
        fields.expectedPeople = CanteenSupport.optionalIntegerNotNegative(request.getExpectedPeople(),
                "预计就餐人数");
        fields.plannedPortions = CanteenSupport.optionalNotNegative(request.getPlannedPortions(),
                "计划供餐份数");
        fields.actualPortions = CanteenSupport.optionalNotNegative(request.getActualPortions(),
                "实际供餐份数");
        fields.serviceStatus = CanteenSupport.normalizeOptionalOrNull(request.getServiceStatus(),
                CanteenBaseConstants.PLAN_STATUSES, "供餐计划状态");
        fields.remark = ValueFormats.trimToNull(request.getRemark(),
                CanteenBaseConstants.REMARK_LONG_MAX_LEN, "备注");
        return fields;
    }

    private static String fingerprint(String action, Long companyId, Long planId, Long canteenId,
                                      Fields fields, String reason) {
        return RequestFingerprint.of(Arrays.asList(BIZ, action, CanteenSupport.str(companyId),
                CanteenSupport.str(planId), CanteenSupport.str(canteenId), fields.planName,
                CanteenSupport.date(fields.serviceDate), CanteenSupport.str(fields.mealPeriodId),
                CanteenSupport.str(fields.menuId), CanteenSupport.str(fields.expectedPeople),
                CanteenSupport.decimal(fields.plannedPortions),
                CanteenSupport.decimal(fields.actualPortions), fields.serviceStatus, fields.remark,
                reason));
    }

    private CanteenServicePlanVO toVO(CanteenServicePlan plan) {
        CanteenServicePlanVO vo = new CanteenServicePlanVO();
        vo.setId(ValueFormats.id(plan.getId()));
        vo.setCompanyId(ValueFormats.id(plan.getCompanyId()));
        vo.setCanteenId(ValueFormats.id(plan.getCanteenId()));
        vo.setPlanNo(plan.getPlanNo());
        vo.setPlanName(plan.getPlanName());
        vo.setServiceDate(CanteenSupport.date(plan.getServiceDate()));
        vo.setMealPeriodId(ValueFormats.id(plan.getMealPeriodId()));
        vo.setMenuId(ValueFormats.id(plan.getMenuId()));
        vo.setExpectedPeople(plan.getExpectedPeople());
        vo.setPlannedPortions(CanteenSupport.decimal(plan.getPlannedPortions()));
        vo.setActualPortions(CanteenSupport.decimal(plan.getActualPortions()));
        vo.setServiceStatus(plan.getServiceStatus());
        vo.setConfirmedBy(ValueFormats.id(plan.getConfirmedBy()));
        vo.setConfirmedAt(ValueFormats.dateTime(plan.getConfirmedAt()));
        vo.setCompletedAt(ValueFormats.dateTime(plan.getCompletedAt()));
        vo.setRemark(plan.getRemark());
        vo.setCreatedBy(ValueFormats.id(plan.getCreatedBy()));
        vo.setCreatedAt(ValueFormats.dateTime(plan.getCreatedAt()));
        vo.setUpdatedAt(ValueFormats.dateTime(plan.getUpdatedAt()));
        return vo;
    }

    private static final class Fields {
        private String planName;
        private LocalDate serviceDate;
        private Long mealPeriodId;
        private Long menuId;
        private Integer expectedPeople;
        private BigDecimal plannedPortions;
        private BigDecimal actualPortions;
        private String serviceStatus;
        private String remark;
    }
}
