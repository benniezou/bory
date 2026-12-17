package com.bory.gad.canteen.base.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.canteen.base.constants.CanteenBaseConstants;
import com.bory.gad.canteen.base.domain.Canteen;
import com.bory.gad.canteen.base.domain.CanteenMealPeriod;
import com.bory.gad.canteen.base.dto.CanteenMealPeriodQuery;
import com.bory.gad.canteen.base.dto.CanteenMealPeriodUpsertRequest;
import com.bory.gad.canteen.base.dto.CanteenStatusRequest;
import com.bory.gad.canteen.base.mapper.CanteenMapper;
import com.bory.gad.canteen.base.mapper.CanteenMealPeriodMapper;
import com.bory.gad.canteen.base.service.ICanteenMealPeriodService;
import com.bory.gad.canteen.base.vo.CanteenMealPeriodVO;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.common.support.RequestFingerprint;
import com.bory.gad.common.support.ValueFormats;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalTime;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 员工餐厅餐次定义编排：餐次编码在餐厅内唯一且不可修改；
 * 供餐开始时间必须早于结束时间；已关闭餐厅禁止维护餐次。
 */
@Service
public class CanteenMealPeriodServiceImpl implements ICanteenMealPeriodService {

    private static final String BIZ = CanteenBaseConstants.BIZ_MEAL_PERIOD;

    private final CanteenMealPeriodTxService txService;

    private final CanteenMealPeriodMapper mealPeriodMapper;

    private final CanteenMapper canteenMapper;

    private final IdempotencyGuard idempotencyGuard;

    private final CompanyScopeResolver companyScopeResolver;

    public CanteenMealPeriodServiceImpl(CanteenMealPeriodTxService txService,
                                        CanteenMealPeriodMapper mealPeriodMapper,
                                        CanteenMapper canteenMapper, IdempotencyGuard idempotencyGuard,
                                        CompanyScopeResolver companyScopeResolver) {
        this.txService = txService;
        this.mealPeriodMapper = mealPeriodMapper;
        this.canteenMapper = canteenMapper;
        this.idempotencyGuard = idempotencyGuard;
        this.companyScopeResolver = companyScopeResolver;
    }

    @Override
    public IPage<CanteenMealPeriodVO> page(CanteenMealPeriodQuery query) {
        if (query == null) {
            throw new ServiceException("查询条件不能为空");
        }
        Long companyId = CanteenSupport.requireCompany(query.getCompanyId());
        long pageNum = CanteenSupport.pageNum(query.getPageNum());
        long pageSize = CanteenSupport.pageSize(query.getPageSize());
        Page<CanteenMealPeriod> page = new Page<>(pageNum, pageSize);
        var wrapper = Wrappers.<CanteenMealPeriod>lambdaQuery()
                .eq(CanteenMealPeriod::getCompanyId, companyId)
                .eq(query.getCanteenId() != null, CanteenMealPeriod::getCanteenId, query.getCanteenId())
                .eq(StringUtils.hasText(query.getMealType()), CanteenMealPeriod::getMealType,
                        CanteenSupport.normalizeOptionalOrNull(query.getMealType(),
                                CanteenBaseConstants.MEAL_TYPES, "餐次类型"))
                .eq(StringUtils.hasText(query.getStatus()), CanteenMealPeriod::getStatus,
                        CanteenSupport.normalizeOptionalOrNull(query.getStatus(),
                                CanteenBaseConstants.ACTIVE_INACTIVE_STATUSES, "餐次状态"))
                .orderByAsc(CanteenMealPeriod::getSortOrder)
                .orderByDesc(CanteenMealPeriod::getId);
        if (StringUtils.hasText(query.getKeyword())) {
            String keyword = query.getKeyword().trim();
            wrapper.and(w -> w.like(CanteenMealPeriod::getMealCode, keyword)
                    .or().like(CanteenMealPeriod::getMealName, keyword));
        }
        IPage<CanteenMealPeriod> source = mealPeriodMapper.selectPage(page, wrapper);
        if (source == null) {
            return new Page<>(pageNum, pageSize, 0);
        }
        Page<CanteenMealPeriodVO> result = new Page<>(source.getCurrent(), source.getSize(),
                source.getTotal());
        List<CanteenMealPeriod> records = source.getRecords() == null ? List.of() : source.getRecords();
        result.setRecords(records.stream().map(this::toVO).collect(Collectors.toList()));
        return result;
    }

    @Override
    public CanteenMealPeriodVO detail(Long companyId, Long id) {
        Long resolvedCompanyId = CanteenSupport.requireCompany(companyId);
        Long periodId = ValueFormats.requireId(id, "餐次ID");
        return toVO(requireAccessible(resolvedCompanyId, periodId));
    }

    @Override
    public String create(CanteenMealPeriodUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = CanteenSupport.requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        Long canteenId = ValueFormats.requireId(request.getCanteenId(), "餐厅ID");
        Canteen canteen = requireCanteen(companyId, canteenId);
        if (CanteenBaseConstants.CANTEEN_STATUS_CLOSED.equals(canteen.getStatus())) {
            throw new ServiceException("已关闭餐厅不允许维护餐次");
        }
        Fields fields = normalizeFields(request);
        if (fields.mealCode == null) {
            throw new ServiceException("餐次编码不能为空");
        }
        String initialStatus = fields.status == null
                ? CanteenBaseConstants.STATUS_ACTIVE : fields.status;
        String reason = CanteenSupport.reasonOrDefault(request.getChangeReason(),
                CanteenBaseConstants.DEFAULT_CREATE_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = fingerprint(CanteenBaseConstants.ACTION_CREATE, companyId, null, canteenId,
                fields, reason);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        requireUniqueCode(canteenId, fields.mealCode);
        CanteenMealPeriod period = new CanteenMealPeriod();
        period.setCompanyId(companyId);
        period.setCanteenId(canteenId);
        period.setMealCode(fields.mealCode);
        applyFields(period, fields);
        period.setStatus(initialStatus);
        String afterJson = CanteenSupport.mealPeriodSnapshot(period);
        return String.valueOf(txService.create(period, afterJson, reason, operator, key, fingerprint));
    }

    @Override
    public void update(CanteenMealPeriodUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = CanteenSupport.requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        Long periodId = ValueFormats.requireId(request.getId(), "餐次ID");
        Fields fields = normalizeFields(request);
        String reason = CanteenSupport.reasonOrDefault(request.getChangeReason(),
                CanteenBaseConstants.DEFAULT_UPDATE_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        CanteenMealPeriod current = requireAccessible(companyId, periodId);
        String fingerprint = fingerprint(CanteenBaseConstants.ACTION_UPDATE, companyId, periodId,
                current.getCanteenId(), fields, reason);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        if (request.getCanteenId() != null && !request.getCanteenId().equals(current.getCanteenId())) {
            throw new ServiceException("餐次所属餐厅不允许修改");
        }
        Canteen canteen = requireCanteen(companyId, current.getCanteenId());
        if (CanteenBaseConstants.CANTEEN_STATUS_CLOSED.equals(canteen.getStatus())) {
            throw new ServiceException("已关闭餐厅不允许维护餐次");
        }
        if (fields.mealCode != null && !fields.mealCode.equals(current.getMealCode())) {
            throw new ServiceException("餐次编码不允许修改");
        }
        if (fields.status != null && !fields.status.equals(current.getStatus())) {
            throw new ServiceException("餐次状态请通过状态变更接口维护");
        }
        String beforeJson = CanteenSupport.mealPeriodSnapshot(current);
        CanteenMealPeriod after = CanteenSupport.copyMealPeriod(current);
        applyFields(after, fields);
        String afterJson = CanteenSupport.mealPeriodSnapshot(after);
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
        Long periodId = ValueFormats.requireId(id, "餐次ID");
        String targetStatus = CanteenSupport.normalizeRequired(
                CanteenSupport.firstNonBlank(request.getTargetStatus(), request.getStatus()),
                CanteenBaseConstants.ACTIVE_INACTIVE_STATUSES, "目标状态");
        String reason = CanteenSupport.reasonOrDefault(
                CanteenSupport.firstNonBlank(request.getChangeReason(), request.getReason()),
                CanteenBaseConstants.DEFAULT_STATUS_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, CanteenBaseConstants.ACTION_STATUS,
                CanteenSupport.str(resolvedCompanyId), CanteenSupport.str(periodId), targetStatus, reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        CanteenMealPeriod current = requireAccessible(resolvedCompanyId, periodId);
        if (targetStatus.equals(current.getStatus())) {
            throw new ServiceException("餐次状态不能从 " + current.getStatus() + " 变更为 " + targetStatus);
        }
        if (!CanteenBaseConstants.canTransitActiveInactive(current.getStatus(), targetStatus)) {
            throw new ServiceException("餐次状态不允许从 " + current.getStatus()
                    + " 变更为 " + targetStatus);
        }
        String beforeJson = CanteenSupport.mealPeriodSnapshot(current);
        CanteenMealPeriod after = CanteenSupport.copyMealPeriod(current);
        after.setStatus(targetStatus);
        String afterJson = CanteenSupport.mealPeriodSnapshot(after);
        txService.transition(current, targetStatus, beforeJson, afterJson, reason, operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 内部

    private Canteen requireCanteen(Long companyId, Long canteenId) {
        Canteen canteen = canteenMapper.selectById(canteenId);
        if (canteen == null || !companyId.equals(canteen.getCompanyId())) {
            throw new ServiceException("餐厅不存在或无权访问");
        }
        return canteen;
    }

    private CanteenMealPeriod requireAccessible(Long companyId, Long periodId) {
        CanteenMealPeriod period = mealPeriodMapper.selectById(periodId);
        if (period == null || !companyId.equals(period.getCompanyId())) {
            throw new ServiceException("餐次不存在或无权访问");
        }
        return period;
    }

    private void requireUniqueCode(Long canteenId, String mealCode) {
        Long count = mealPeriodMapper.selectCount(Wrappers.<CanteenMealPeriod>lambdaQuery()
                .eq(CanteenMealPeriod::getCanteenId, canteenId)
                .eq(CanteenMealPeriod::getMealCode, mealCode));
        if (count != null && count > 0L) {
            throw new ServiceException("餐次编码已存在");
        }
    }

    private static Fields normalizeFields(CanteenMealPeriodUpsertRequest request) {
        Fields fields = new Fields();
        fields.mealCode = ValueFormats.trimToNull(request.getMealCode(),
                CanteenBaseConstants.MEAL_CODE_MAX_LEN, "餐次编码");
        fields.mealName = ValueFormats.requireText(request.getMealName(), "餐次名称",
                CanteenBaseConstants.MEAL_NAME_MAX_LEN);
        fields.mealType = CanteenSupport.normalizeRequired(request.getMealType(),
                CanteenBaseConstants.MEAL_TYPES, "餐次类型");
        if (request.getServiceStartTime() == null) {
            throw new ServiceException("供餐开始时间不能为空");
        }
        if (request.getServiceEndTime() == null) {
            throw new ServiceException("供餐结束时间不能为空");
        }
        if (!request.getServiceStartTime().isBefore(request.getServiceEndTime())) {
            throw new ServiceException("供餐开始时间必须早于结束时间");
        }
        fields.serviceStartTime = request.getServiceStartTime();
        fields.serviceEndTime = request.getServiceEndTime();
        Integer bookingRequired = request.getBookingRequired();
        if (bookingRequired != null && bookingRequired != 0 && bookingRequired != 1) {
            throw new ServiceException("是否需要预约仅支持 0 或 1");
        }
        fields.bookingRequired = bookingRequired == null ? 0 : bookingRequired;
        fields.bookingCutoffMinutes = CanteenSupport.integerNotNegative(
                request.getBookingCutoffMinutes(), 0, "预约截止提前分钟数");
        fields.defaultPrice = CanteenSupport.optionalNotNegative(request.getDefaultPrice(), "默认餐价");
        fields.currencyCode = ValueFormats.trimToNull(request.getCurrencyCode(),
                CanteenBaseConstants.CURRENCY_CODE_MAX_LEN, "币种");
        fields.sortOrder = CanteenSupport.integerNotNegative(request.getSortOrder(), 0, "排序号");
        fields.status = CanteenSupport.normalizeOptionalOrNull(request.getStatus(),
                CanteenBaseConstants.ACTIVE_INACTIVE_STATUSES, "餐次状态");
        return fields;
    }

    private static void applyFields(CanteenMealPeriod period, Fields fields) {
        period.setMealName(fields.mealName);
        period.setMealType(fields.mealType);
        period.setServiceStartTime(fields.serviceStartTime);
        period.setServiceEndTime(fields.serviceEndTime);
        period.setBookingRequired(fields.bookingRequired);
        period.setBookingCutoffMinutes(fields.bookingCutoffMinutes);
        period.setDefaultPrice(fields.defaultPrice);
        period.setCurrencyCode(fields.currencyCode);
        period.setSortOrder(fields.sortOrder);
    }

    private static String fingerprint(String action, Long companyId, Long periodId, Long canteenId,
                                      Fields fields, String reason) {
        return RequestFingerprint.of(Arrays.asList(BIZ, action, CanteenSupport.str(companyId),
                CanteenSupport.str(periodId), CanteenSupport.str(canteenId), fields.mealCode,
                fields.mealName, fields.mealType, CanteenSupport.time(fields.serviceStartTime),
                CanteenSupport.time(fields.serviceEndTime), CanteenSupport.str(fields.bookingRequired),
                CanteenSupport.str(fields.bookingCutoffMinutes),
                CanteenSupport.decimal(fields.defaultPrice), fields.currencyCode,
                CanteenSupport.str(fields.sortOrder), fields.status, reason));
    }

    private CanteenMealPeriodVO toVO(CanteenMealPeriod period) {
        CanteenMealPeriodVO vo = new CanteenMealPeriodVO();
        vo.setId(ValueFormats.id(period.getId()));
        vo.setCompanyId(ValueFormats.id(period.getCompanyId()));
        vo.setCanteenId(ValueFormats.id(period.getCanteenId()));
        vo.setMealCode(period.getMealCode());
        vo.setMealName(period.getMealName());
        vo.setMealType(period.getMealType());
        vo.setServiceStartTime(CanteenSupport.time(period.getServiceStartTime()));
        vo.setServiceEndTime(CanteenSupport.time(period.getServiceEndTime()));
        vo.setBookingRequired(period.getBookingRequired());
        vo.setBookingCutoffMinutes(period.getBookingCutoffMinutes());
        vo.setDefaultPrice(CanteenSupport.decimal(period.getDefaultPrice()));
        vo.setCurrencyCode(period.getCurrencyCode());
        vo.setStatus(period.getStatus());
        vo.setSortOrder(period.getSortOrder());
        vo.setCreatedAt(ValueFormats.dateTime(period.getCreatedAt()));
        vo.setUpdatedAt(ValueFormats.dateTime(period.getUpdatedAt()));
        return vo;
    }

    private static final class Fields {
        private String mealCode;
        private String mealName;
        private String mealType;
        private LocalTime serviceStartTime;
        private LocalTime serviceEndTime;
        private Integer bookingRequired;
        private Integer bookingCutoffMinutes;
        private BigDecimal defaultPrice;
        private String currencyCode;
        private Integer sortOrder;
        private String status;
    }
}
