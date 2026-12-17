package com.bory.gad.canteen.meal.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.canteen.base.domain.Canteen;
import com.bory.gad.canteen.base.domain.CanteenMealPeriod;
import com.bory.gad.canteen.base.domain.CanteenServicePlan;
import com.bory.gad.canteen.base.dto.CanteenActionRequest;
import com.bory.gad.canteen.base.mapper.CanteenMapper;
import com.bory.gad.canteen.base.mapper.CanteenMealPeriodMapper;
import com.bory.gad.canteen.base.mapper.CanteenServicePlanMapper;
import com.bory.gad.canteen.meal.constants.CanteenMealConstants;
import com.bory.gad.canteen.meal.domain.CanteenMealRecord;
import com.bory.gad.canteen.meal.dto.CanteenMealRecordQuery;
import com.bory.gad.canteen.meal.dto.CanteenMealRecordUpsertRequest;
import com.bory.gad.canteen.meal.mapper.CanteenMealRecordMapper;
import com.bory.gad.canteen.meal.service.ICanteenMealRecordService;
import com.bory.gad.canteen.meal.vo.CanteenMealRecordVO;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.common.support.RequestFingerprint;
import com.bory.gad.common.support.ValueFormats;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 员工就餐记录编排：编号由系统生成（拒绝手工填号）；外部来源校验外部消费流水防重复消费；
 * 按有效补贴标准与资格自动计算补贴（补贴/应付不可手工篡改）；仅 NORMAL 可改非消费字段或作废，禁止物理删除。
 */
@Service
public class CanteenMealRecordServiceImpl implements ICanteenMealRecordService {

    private static final String BIZ = CanteenMealConstants.BIZ_MEAL_RECORD;

    private static final BigDecimal ZERO_2 = BigDecimal.ZERO.setScale(CanteenMealConstants.AMOUNT_SCALE,
            RoundingMode.HALF_UP);

    private final CanteenMealRecordTxService txService;

    private final CanteenMealRecordMapper recordMapper;

    private final CanteenMapper canteenMapper;

    private final CanteenMealPeriodMapper mealPeriodMapper;

    private final CanteenServicePlanMapper servicePlanMapper;

    private final CanteenMealSubsidyCalculator subsidyCalculator;

    private final IdempotencyGuard idempotencyGuard;

    private final CompanyScopeResolver companyScopeResolver;

    public CanteenMealRecordServiceImpl(CanteenMealRecordTxService txService,
                                        CanteenMealRecordMapper recordMapper, CanteenMapper canteenMapper,
                                        CanteenMealPeriodMapper mealPeriodMapper,
                                        CanteenServicePlanMapper servicePlanMapper,
                                        CanteenMealSubsidyCalculator subsidyCalculator,
                                        IdempotencyGuard idempotencyGuard,
                                        CompanyScopeResolver companyScopeResolver) {
        this.txService = txService;
        this.recordMapper = recordMapper;
        this.canteenMapper = canteenMapper;
        this.mealPeriodMapper = mealPeriodMapper;
        this.servicePlanMapper = servicePlanMapper;
        this.subsidyCalculator = subsidyCalculator;
        this.idempotencyGuard = idempotencyGuard;
        this.companyScopeResolver = companyScopeResolver;
    }

    @Override
    public IPage<CanteenMealRecordVO> page(CanteenMealRecordQuery query) {
        if (query == null) {
            throw new ServiceException("查询条件不能为空");
        }
        Long companyId = CanteenMealSupport.requireCompany(query.getCompanyId());
        long pageNum = CanteenMealSupport.pageNum(query.getPageNum());
        long pageSize = CanteenMealSupport.pageSize(query.getPageSize());
        String dinerType = CanteenMealSupport.normalizeOptionalOrNull(query.getDinerType(),
                CanteenMealConstants.DINER_TYPES, "就餐人类型");
        String recordSource = CanteenMealSupport.normalizeOptionalOrNull(query.getRecordSource(),
                CanteenMealConstants.RECORD_SOURCES, "就餐记录来源");
        String recordStatus = CanteenMealSupport.normalizeOptionalOrNull(query.getRecordStatus(),
                CanteenMealConstants.RECORD_STATUSES, "就餐记录状态");
        String externalRecordNo = CanteenMealSupport.trimToNull(query.getExternalRecordNo());
        var wrapper = Wrappers.<CanteenMealRecord>lambdaQuery()
                .eq(CanteenMealRecord::getCompanyId, companyId)
                .eq(query.getCanteenId() != null, CanteenMealRecord::getCanteenId, query.getCanteenId())
                .eq(query.getMealPeriodId() != null, CanteenMealRecord::getMealPeriodId,
                        query.getMealPeriodId())
                .eq(query.getEmployeeId() != null, CanteenMealRecord::getEmployeeId,
                        query.getEmployeeId())
                .eq(dinerType != null, CanteenMealRecord::getDinerType, dinerType)
                .eq(recordSource != null, CanteenMealRecord::getRecordSource, recordSource)
                .eq(recordStatus != null, CanteenMealRecord::getRecordStatus, recordStatus)
                .eq(externalRecordNo != null, CanteenMealRecord::getExternalRecordNo, externalRecordNo)
                .ge(query.getMealAtFrom() != null, CanteenMealRecord::getMealAt, query.getMealAtFrom())
                .le(query.getMealAtTo() != null, CanteenMealRecord::getMealAt, query.getMealAtTo())
                .orderByDesc(CanteenMealRecord::getMealAt)
                .orderByDesc(CanteenMealRecord::getCreatedAt)
                .orderByDesc(CanteenMealRecord::getId);
        if (StringUtils.hasText(query.getKeyword())) {
            String keyword = query.getKeyword().trim();
            wrapper.and(w -> w.like(CanteenMealRecord::getMealRecordNo, keyword)
                    .or().like(CanteenMealRecord::getEmployeeName, keyword)
                    .or().like(CanteenMealRecord::getExternalRecordNo, keyword));
        }
        IPage<CanteenMealRecord> source = recordMapper.selectPage(new Page<>(pageNum, pageSize),
                wrapper);
        if (source == null) {
            return new Page<>(pageNum, pageSize, 0);
        }
        Page<CanteenMealRecordVO> result = new Page<>(source.getCurrent(), source.getSize(),
                source.getTotal());
        List<CanteenMealRecord> records = source.getRecords() == null ? List.of()
                : source.getRecords();
        result.setRecords(records.stream().map(this::toVO).collect(Collectors.toList()));
        return result;
    }

    @Override
    public CanteenMealRecordVO detail(Long companyId, Long id) {
        Long resolvedCompanyId = CanteenMealSupport.requireCompany(companyId);
        Long recordId = ValueFormats.requireId(id, "就餐记录ID");
        return toVO(requireAccessible(resolvedCompanyId, recordId));
    }

    @Override
    public String create(CanteenMealRecordUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        if (StringUtils.hasText(request.getMealRecordNo())) {
            throw new ServiceException("就餐记录编号由系统生成，不允许手工填写");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = CanteenMealSupport.requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        Fields fields = normalizeCreateFields(request);
        if (fields.recordStatus != null
                && !CanteenMealConstants.RECORD_STATUS_NORMAL.equals(fields.recordStatus)) {
            throw new ServiceException("新建就餐记录状态仅支持 NORMAL");
        }
        String reason = CanteenMealSupport.reasonOrDefault(request.getChangeReason(),
                CanteenMealConstants.DEFAULT_CREATE_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = createFingerprint(companyId, fields, request.getSubsidyAmount(),
                request.getPayableAmount(), reason);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        validateReferences(companyId, fields);
        if (fields.externalRecordNo != null) {
            long duplicates = recordMapper.selectCount(Wrappers.<CanteenMealRecord>lambdaQuery()
                    .eq(CanteenMealRecord::getCompanyId, companyId)
                    .eq(CanteenMealRecord::getRecordSource, fields.recordSource)
                    .eq(CanteenMealRecord::getExternalRecordNo, fields.externalRecordNo));
            if (duplicates > 0) {
                throw new ServiceException("外部消费流水已存在，疑似重复消费");
            }
        }
        CanteenMealSubsidyCalculator.Result calculation = subsidyCalculator.calculate(companyId,
                fields.canteenId, fields.mealPeriodId, fields.employeeId, fields.departmentId,
                fields.dinerType, fields.mealAt.toLocalDate(), fields.grossAmount);
        BigDecimal subsidy = calculation.getSubsidyAmount() == null ? ZERO_2
                : calculation.getSubsidyAmount();
        if (request.getSubsidyAmount() != null) {
            BigDecimal requested = CanteenMealSupport.normalizeAmount(request.getSubsidyAmount(),
                    "补贴金额");
            if (requested.compareTo(subsidy) != 0) {
                throw new ServiceException("补贴金额由系统按补贴标准计算，不允许手工指定");
            }
        }
        if (subsidy.compareTo(fields.grossAmount) > 0) {
            throw new ServiceException("补贴金额不得超过原始金额");
        }
        BigDecimal payable = fields.grossAmount.subtract(subsidy)
                .setScale(CanteenMealConstants.AMOUNT_SCALE, RoundingMode.HALF_UP);
        if (request.getPayableAmount() != null) {
            BigDecimal requested = CanteenMealSupport.normalizeAmount(request.getPayableAmount(),
                    "应付金额");
            if (requested.compareTo(payable) != 0) {
                throw new ServiceException("原始金额必须等于补贴金额与个人应付金额之和");
            }
        }
        CanteenMealRecord record = new CanteenMealRecord();
        record.setCompanyId(companyId);
        record.setCanteenId(fields.canteenId);
        record.setServicePlanId(fields.servicePlanId);
        record.setMealPeriodId(fields.mealPeriodId);
        record.setEmployeeId(fields.employeeId);
        record.setEmployeeName(fields.employeeName);
        record.setDepartmentId(fields.departmentId);
        record.setDinerType(fields.dinerType);
        record.setMealMethod(fields.mealMethod);
        record.setMealAt(fields.mealAt);
        record.setQuantity(fields.quantity);
        record.setGrossAmount(fields.grossAmount);
        record.setSubsidyAmount(subsidy);
        record.setPayableAmount(payable);
        record.setCurrencyCode(fields.currencyCode);
        record.setPaymentMethod(fields.paymentMethod);
        record.setExternalRecordNo(fields.externalRecordNo);
        record.setRecordSource(fields.recordSource);
        record.setRecordStatus(CanteenMealConstants.RECORD_STATUS_NORMAL);
        record.setRecordedBy(operator.getOperatorId());
        record.setRecordedAt(LocalDateTime.now());
        record.setRemark(fields.remark);
        return String.valueOf(txService.create(record, calculation.toSnapshot(), reason, operator,
                key, fingerprint));
    }

    @Override
    public void update(CanteenMealRecordUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = CanteenMealSupport.requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        Long recordId = ValueFormats.requireId(request.getId(), "就餐记录ID");
        String reason = CanteenMealSupport.reasonOrDefault(request.getChangeReason(),
                CanteenMealConstants.DEFAULT_UPDATE_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ,
                CanteenMealConstants.ACTION_UPDATE, CanteenMealSupport.str(companyId),
                CanteenMealSupport.str(recordId), CanteenMealSupport.upperOrNull(request.getMealMethod()),
                CanteenMealSupport.upperOrNull(request.getPaymentMethod()),
                CanteenMealSupport.trimToNull(request.getEmployeeName()),
                CanteenMealSupport.str(request.getDepartmentId()),
                CanteenMealSupport.trimToNull(request.getRemark()), reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        CanteenMealRecord current = requireAccessible(companyId, recordId);
        if (!CanteenMealConstants.RECORD_STATUS_NORMAL.equals(current.getRecordStatus())) {
            throw new ServiceException("仅正常状态就餐记录允许修改");
        }
        checkImmutableFields(request, current);
        CanteenMealRecord after = CanteenMealSupport.copyMealRecord(current);
        if (StringUtils.hasText(request.getMealMethod())) {
            after.setMealMethod(CanteenMealSupport.normalizeOptionalOrNull(request.getMealMethod(),
                    CanteenMealConstants.MEAL_METHODS, "就餐方式"));
        }
        if (StringUtils.hasText(request.getPaymentMethod())) {
            after.setPaymentMethod(CanteenMealSupport.normalizeOptionalOrNull(
                    request.getPaymentMethod(), CanteenMealConstants.PAYMENT_METHODS, "支付方式"));
        }
        if (request.getEmployeeName() != null) {
            after.setEmployeeName(ValueFormats.trimToNull(request.getEmployeeName(),
                    CanteenMealConstants.EMPLOYEE_NAME_MAX_LEN, "员工姓名"));
        }
        if (request.getDepartmentId() != null) {
            CanteenMealSupport.checkOptionalId(request.getDepartmentId(), "部门ID");
            after.setDepartmentId(request.getDepartmentId());
        }
        if (request.getRemark() != null) {
            after.setRemark(ValueFormats.trimToNull(request.getRemark(),
                    CanteenMealConstants.REMARK_MAX_LEN, "备注"));
        }
        String beforeJson = CanteenMealSupport.mealRecordSnapshot(current);
        String afterJson = CanteenMealSupport.mealRecordSnapshot(after);
        txService.update(current, after, beforeJson, afterJson, reason, operator, key, fingerprint);
    }

    @Override
    public void voidRecord(Long companyId, Long id, CanteenActionRequest request, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = CanteenMealSupport.requireCompany(companyId);
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long recordId = ValueFormats.requireId(id, "就餐记录ID");
        String rawReason = request == null ? null
                : CanteenMealSupport.firstNonBlank(request.getReason(), request.getChangeReason());
        String reason = CanteenMealSupport.requireReason(rawReason, "作废原因");
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, CanteenMealConstants.ACTION_VOID,
                CanteenMealSupport.str(resolvedCompanyId), CanteenMealSupport.str(recordId), reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        CanteenMealRecord current = requireAccessible(resolvedCompanyId, recordId);
        if (CanteenMealConstants.RECORD_STATUS_REVERSED.equals(current.getRecordStatus())) {
            throw new ServiceException("已冲销的就餐记录不允许作废");
        }
        if (CanteenMealConstants.RECORD_STATUS_VOID.equals(current.getRecordStatus())) {
            throw new ServiceException("就餐记录已作废");
        }
        if (!CanteenMealConstants.RECORD_STATUS_NORMAL.equals(current.getRecordStatus())) {
            throw new ServiceException("仅正常状态就餐记录允许作废");
        }
        String beforeJson = CanteenMealSupport.mealRecordSnapshot(current);
        CanteenMealRecord after = CanteenMealSupport.copyMealRecord(current);
        after.setRecordStatus(CanteenMealConstants.RECORD_STATUS_VOID);
        String afterJson = CanteenMealSupport.mealRecordSnapshot(after);
        txService.voidRecord(current, beforeJson, afterJson, reason, operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 内部

    private CanteenMealRecord requireAccessible(Long companyId, Long recordId) {
        CanteenMealRecord record = recordMapper.selectById(recordId);
        if (record == null || !companyId.equals(record.getCompanyId())) {
            throw new ServiceException("就餐记录不存在或无权访问");
        }
        return record;
    }

    private void validateReferences(Long companyId, Fields fields) {
        Canteen canteen = canteenMapper.selectById(fields.canteenId);
        if (canteen == null || !companyId.equals(canteen.getCompanyId())) {
            throw new ServiceException("餐厅不存在或无权访问");
        }
        CanteenMealPeriod period = mealPeriodMapper.selectById(fields.mealPeriodId);
        if (period == null || !companyId.equals(period.getCompanyId())) {
            throw new ServiceException("餐次不存在或无权访问");
        }
        if (!fields.canteenId.equals(period.getCanteenId())) {
            throw new ServiceException("餐次不属于所选餐厅");
        }
        if (fields.servicePlanId != null) {
            CanteenServicePlan plan = servicePlanMapper.selectById(fields.servicePlanId);
            if (plan == null || !companyId.equals(plan.getCompanyId())) {
                throw new ServiceException("供餐计划不存在或无权访问");
            }
            if (!fields.canteenId.equals(plan.getCanteenId())) {
                throw new ServiceException("供餐计划与就餐餐厅不一致");
            }
            if (!fields.mealPeriodId.equals(plan.getMealPeriodId())) {
                throw new ServiceException("供餐计划与就餐餐次不一致");
            }
            if (plan.getServiceDate() == null
                    || !plan.getServiceDate().equals(fields.mealAt.toLocalDate())) {
                throw new ServiceException("供餐计划日期与就餐日期不一致");
            }
        }
    }

    private static void checkImmutableFields(CanteenMealRecordUpsertRequest request,
                                             CanteenMealRecord current) {
        if (request.getCanteenId() != null && !request.getCanteenId().equals(current.getCanteenId())) {
            throw new ServiceException("就餐记录消费信息不允许修改");
        }
        if (request.getServicePlanId() != null
                && !request.getServicePlanId().equals(current.getServicePlanId())) {
            throw new ServiceException("就餐记录消费信息不允许修改");
        }
        if (request.getMealPeriodId() != null
                && !request.getMealPeriodId().equals(current.getMealPeriodId())) {
            throw new ServiceException("就餐记录消费信息不允许修改");
        }
        if (request.getEmployeeId() != null
                && !request.getEmployeeId().equals(current.getEmployeeId())) {
            throw new ServiceException("就餐记录消费信息不允许修改");
        }
        if (StringUtils.hasText(request.getDinerType())) {
            String dinerType = CanteenMealSupport.normalizeOptionalOrNull(request.getDinerType(),
                    CanteenMealConstants.DINER_TYPES, "就餐人类型");
            if (!dinerType.equals(current.getDinerType())) {
                throw new ServiceException("就餐记录消费信息不允许修改");
            }
        }
        if (request.getMealAt() != null
                && (current.getMealAt() == null
                || !current.getMealAt().withNano(0).equals(request.getMealAt().withNano(0)))) {
            throw new ServiceException("就餐记录消费信息不允许修改");
        }
        if (request.getQuantity() != null) {
            BigDecimal quantity = CanteenMealSupport.requireQuantity(request.getQuantity(), "就餐份数");
            if (current.getQuantity() == null || quantity.compareTo(current.getQuantity()) != 0) {
                throw new ServiceException("就餐记录消费信息不允许修改");
            }
        }
        if (request.getGrossAmount() != null) {
            BigDecimal gross = CanteenMealSupport.normalizeAmount(request.getGrossAmount(), "原始金额");
            if (current.getGrossAmount() == null || gross.compareTo(current.getGrossAmount()) != 0) {
                throw new ServiceException("就餐记录消费信息不允许修改");
            }
        }
        if (request.getSubsidyAmount() != null) {
            BigDecimal subsidy = CanteenMealSupport.normalizeAmount(request.getSubsidyAmount(), "补贴金额");
            if (current.getSubsidyAmount() == null || subsidy.compareTo(current.getSubsidyAmount()) != 0) {
                throw new ServiceException("就餐记录消费信息不允许修改");
            }
        }
        if (request.getPayableAmount() != null) {
            BigDecimal payable = CanteenMealSupport.normalizeAmount(request.getPayableAmount(), "应付金额");
            if (current.getPayableAmount() == null || payable.compareTo(current.getPayableAmount()) != 0) {
                throw new ServiceException("就餐记录消费信息不允许修改");
            }
        }
        if (StringUtils.hasText(request.getCurrencyCode())) {
            String currency = CanteenMealSupport.requireCurrency(request.getCurrencyCode());
            if (!currency.equals(current.getCurrencyCode())) {
                throw new ServiceException("就餐记录消费信息不允许修改");
            }
        }
        if (StringUtils.hasText(request.getExternalRecordNo())) {
            String external = ValueFormats.requireText(request.getExternalRecordNo(), "外部消费流水号",
                    CanteenMealConstants.EXTERNAL_RECORD_NO_MAX_LEN);
            if (!external.equals(current.getExternalRecordNo())) {
                throw new ServiceException("就餐记录消费信息不允许修改");
            }
        }
        if (StringUtils.hasText(request.getRecordSource())) {
            String source = CanteenMealSupport.normalizeOptionalOrNull(request.getRecordSource(),
                    CanteenMealConstants.RECORD_SOURCES, "就餐记录来源");
            if (!source.equals(current.getRecordSource())) {
                throw new ServiceException("就餐记录消费信息不允许修改");
            }
        }
        if (StringUtils.hasText(request.getRecordStatus())) {
            String status = CanteenMealSupport.normalizeOptionalOrNull(request.getRecordStatus(),
                    CanteenMealConstants.RECORD_STATUSES, "就餐记录状态");
            if (!CanteenMealConstants.RECORD_STATUS_NORMAL.equals(status)) {
                throw new ServiceException("就餐记录状态请通过作废或冲销接口维护");
            }
        }
    }

    private static Fields normalizeCreateFields(CanteenMealRecordUpsertRequest request) {
        Fields fields = new Fields();
        fields.canteenId = ValueFormats.requireId(request.getCanteenId(), "餐厅ID");
        CanteenMealSupport.checkOptionalId(request.getServicePlanId(), "供餐计划ID");
        fields.servicePlanId = request.getServicePlanId();
        fields.mealPeriodId = ValueFormats.requireId(request.getMealPeriodId(), "餐次ID");
        CanteenMealSupport.checkOptionalId(request.getEmployeeId(), "员工ID");
        fields.employeeId = request.getEmployeeId();
        fields.employeeName = ValueFormats.trimToNull(request.getEmployeeName(),
                CanteenMealConstants.EMPLOYEE_NAME_MAX_LEN, "员工姓名");
        CanteenMealSupport.checkOptionalId(request.getDepartmentId(), "部门ID");
        fields.departmentId = request.getDepartmentId();
        String dinerType = CanteenMealSupport.trimToNull(request.getDinerType());
        fields.dinerType = dinerType == null ? CanteenMealConstants.DINER_EMPLOYEE
                : CanteenMealSupport.normalizeRequired(dinerType, CanteenMealConstants.DINER_TYPES,
                "就餐人类型");
        String mealMethod = CanteenMealSupport.trimToNull(request.getMealMethod());
        fields.mealMethod = mealMethod == null ? CanteenMealConstants.MEAL_METHOD_DINE_IN
                : CanteenMealSupport.normalizeRequired(mealMethod,
                CanteenMealConstants.MEAL_METHODS, "就餐方式");
        if (request.getMealAt() == null) {
            throw new ServiceException("就餐时间不能为空");
        }
        fields.mealAt = request.getMealAt().withNano(0);
        fields.quantity = CanteenMealSupport.requireQuantity(request.getQuantity(), "就餐份数");
        fields.grossAmount = CanteenMealSupport.requireAmount(request.getGrossAmount(), "原始金额");
        fields.currencyCode = CanteenMealSupport.requireCurrency(request.getCurrencyCode());
        if (StringUtils.hasText(request.getPaymentMethod())) {
            fields.paymentMethod = CanteenMealSupport.normalizeOptionalOrNull(
                    request.getPaymentMethod(), CanteenMealConstants.PAYMENT_METHODS, "支付方式");
        }
        fields.externalRecordNo = ValueFormats.trimToNull(request.getExternalRecordNo(),
                CanteenMealConstants.EXTERNAL_RECORD_NO_MAX_LEN, "外部消费流水号");
        String recordSource = CanteenMealSupport.trimToNull(request.getRecordSource());
        fields.recordSource = recordSource == null ? CanteenMealConstants.RECORD_SOURCE_MANUAL
                : CanteenMealSupport.normalizeRequired(recordSource,
                CanteenMealConstants.RECORD_SOURCES, "就餐记录来源");
        if (CanteenMealConstants.EXTERNAL_REQUIRED_SOURCES.contains(fields.recordSource)
                && fields.externalRecordNo == null) {
            throw new ServiceException("外部消费流水号不能为空");
        }
        fields.recordStatus = CanteenMealSupport.normalizeOptionalOrNull(request.getRecordStatus(),
                CanteenMealConstants.RECORD_STATUSES, "就餐记录状态");
        fields.remark = ValueFormats.trimToNull(request.getRemark(),
                CanteenMealConstants.REMARK_MAX_LEN, "备注");
        return fields;
    }

    private static String createFingerprint(Long companyId, Fields fields, BigDecimal subsidyAmount,
                                            BigDecimal payableAmount, String reason) {
        return RequestFingerprint.of(Arrays.asList(BIZ, CanteenMealConstants.ACTION_CREATE,
                CanteenMealSupport.str(companyId), CanteenMealSupport.str(fields.canteenId),
                CanteenMealSupport.str(fields.servicePlanId),
                CanteenMealSupport.str(fields.mealPeriodId),
                CanteenMealSupport.str(fields.employeeId), fields.employeeName,
                CanteenMealSupport.str(fields.departmentId), fields.dinerType, fields.mealMethod,
                CanteenMealSupport.dateTime(fields.mealAt), CanteenMealSupport.str(fields.quantity),
                CanteenMealSupport.str(fields.grossAmount), CanteenMealSupport.str(subsidyAmount),
                CanteenMealSupport.str(payableAmount), fields.currencyCode, fields.paymentMethod,
                fields.externalRecordNo, fields.recordSource, fields.recordStatus, fields.remark,
                reason));
    }

    private CanteenMealRecordVO toVO(CanteenMealRecord record) {
        CanteenMealRecordVO vo = new CanteenMealRecordVO();
        vo.setId(ValueFormats.id(record.getId()));
        vo.setCompanyId(ValueFormats.id(record.getCompanyId()));
        vo.setMealRecordNo(record.getMealRecordNo());
        vo.setCanteenId(ValueFormats.id(record.getCanteenId()));
        vo.setServicePlanId(ValueFormats.id(record.getServicePlanId()));
        vo.setMealPeriodId(ValueFormats.id(record.getMealPeriodId()));
        vo.setEmployeeId(ValueFormats.id(record.getEmployeeId()));
        vo.setEmployeeName(record.getEmployeeName());
        vo.setDepartmentId(ValueFormats.id(record.getDepartmentId()));
        vo.setDinerType(record.getDinerType());
        vo.setMealMethod(record.getMealMethod());
        vo.setMealAt(ValueFormats.dateTime(record.getMealAt()));
        vo.setQuantity(CanteenMealSupport.decimal(record.getQuantity()));
        vo.setGrossAmount(ValueFormats.decimal(record.getGrossAmount()));
        vo.setSubsidyAmount(ValueFormats.decimal(record.getSubsidyAmount()));
        vo.setPayableAmount(ValueFormats.decimal(record.getPayableAmount()));
        vo.setCurrencyCode(record.getCurrencyCode());
        vo.setPaymentMethod(record.getPaymentMethod());
        vo.setExternalRecordNo(record.getExternalRecordNo());
        vo.setRecordSource(record.getRecordSource());
        vo.setRecordStatus(record.getRecordStatus());
        vo.setRecordedBy(ValueFormats.id(record.getRecordedBy()));
        vo.setRecordedAt(ValueFormats.dateTime(record.getRecordedAt()));
        vo.setRemark(record.getRemark());
        vo.setCreatedAt(ValueFormats.dateTime(record.getCreatedAt()));
        return vo;
    }

    private static final class Fields {
        private Long canteenId;
        private Long servicePlanId;
        private Long mealPeriodId;
        private Long employeeId;
        private String employeeName;
        private Long departmentId;
        private String dinerType;
        private String mealMethod;
        private LocalDateTime mealAt;
        private BigDecimal quantity;
        private BigDecimal grossAmount;
        private String currencyCode;
        private String paymentMethod;
        private String externalRecordNo;
        private String recordSource;
        private String recordStatus;
        private String remark;
    }
}
