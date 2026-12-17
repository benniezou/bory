package com.bory.gad.vehicle.cost.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.BusinessNumberGenerator;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.common.support.RequestFingerprint;
import com.bory.gad.common.support.ValueFormats;
import com.bory.gad.vehicle.constants.VehicleConstants;
import com.bory.gad.vehicle.cost.constants.VehicleExpenseConstants;
import com.bory.gad.vehicle.cost.domain.VehicleExpense;
import com.bory.gad.vehicle.cost.domain.VehicleExpenseSyncLog;
import com.bory.gad.vehicle.cost.dto.VehicleExpenseActionRequest;
import com.bory.gad.vehicle.cost.dto.VehicleExpenseQuery;
import com.bory.gad.vehicle.cost.dto.VehicleExpenseSyncLogQuery;
import com.bory.gad.vehicle.cost.dto.VehicleExpenseSyncResultRequest;
import com.bory.gad.vehicle.cost.dto.VehicleExpenseUpsertRequest;
import com.bory.gad.vehicle.cost.service.IVehicleExpenseService;
import com.bory.gad.vehicle.cost.vo.VehicleExpenseSyncLogVO;
import com.bory.gad.vehicle.cost.vo.VehicleExpenseVO;
import com.bory.gad.vehicle.domain.Vehicle;
import com.bory.gad.vehicle.history.constants.VehicleHistoryConstants;
import com.bory.gad.vehicle.history.constants.VehicleHistorySnapshots;
import com.bory.gad.vehicle.history.service.IVehicleHistoryService;
import com.bory.gad.vehicle.mapper.VehicleMapper;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.stream.Collectors;

/**
 * 车辆费用登记及 GAD-10 费用归集交接编排（gad_vehicle_expense / gad_vehicle_expense_sync_log）。
 *
 * <p>状态流转：DRAFT（可改可删可确认）→ CONFIRMED（可取消，已归集成功不可取消）→ CANCELLED；
 * 确认同事务生成唯一归集交接记录，归集结果仅允许 SUCCESS/FAILED 且 SUCCESS 为终态。
 */
@Service
public class VehicleExpenseServiceImpl implements IVehicleExpenseService {

    private static final String BIZ = VehicleExpenseTxService.BIZ;

    private static final int REASON_MAX_LENGTH = 500;

    private static final int RESULT_MESSAGE_MAX_LENGTH = 2000;

    private final VehicleExpenseTxService txService;

    private final VehicleMapper vehicleMapper;

    private final IdempotencyGuard idempotencyGuard;

    private final CompanyScopeResolver companyScopeResolver;

    private final BusinessNumberGenerator numberGenerator;

    private final IVehicleHistoryService historyService;

    public VehicleExpenseServiceImpl(VehicleExpenseTxService txService,
                                     VehicleMapper vehicleMapper,
                                     IdempotencyGuard idempotencyGuard,
                                     CompanyScopeResolver companyScopeResolver,
                                     BusinessNumberGenerator numberGenerator,
                                     IVehicleHistoryService historyService) {
        this.txService = txService;
        this.vehicleMapper = vehicleMapper;
        this.idempotencyGuard = idempotencyGuard;
        this.companyScopeResolver = companyScopeResolver;
        this.numberGenerator = numberGenerator;
        this.historyService = historyService;
    }

    // ------------------------------------------------------------ 查询

    @Override
    public IPage<VehicleExpenseVO> page(VehicleExpenseQuery query) {
        if (query == null) {
            throw new ServiceException("查询条件不能为空");
        }
        Long companyId = requireCompany(query.getCompanyId());
        long pageNum = query.getPageNum() <= 0L ? 1L : query.getPageNum();
        long pageSize = query.getPageSize() <= 0L ? 10L : Math.min(query.getPageSize(), 200L);
        Page<VehicleExpense> page = new Page<>(pageNum, pageSize);
        var wrapper = Wrappers.<VehicleExpense>lambdaQuery()
                .eq(VehicleExpense::getCompanyId, companyId)
                .eq(query.getSiteId() != null, VehicleExpense::getSiteId, query.getSiteId())
                .eq(query.getVehicleId() != null, VehicleExpense::getVehicleId, query.getVehicleId())
                .eq(StringUtils.hasText(query.getExpenseType()), VehicleExpense::getExpenseType,
                        upperOrNull(query.getExpenseType()))
                .eq(StringUtils.hasText(query.getStatus()), VehicleExpense::getStatus,
                        upperOrNull(query.getStatus()))
                .eq(StringUtils.hasText(query.getGad10CollectStatus()), VehicleExpense::getGad10CollectStatus,
                        upperOrNull(query.getGad10CollectStatus()))
                .orderByDesc(VehicleExpense::getExpenseDate)
                .orderByDesc(VehicleExpense::getId);
        if (StringUtils.hasText(query.getKeyword())) {
            String kw = query.getKeyword().trim();
            wrapper.and(w -> w.like(VehicleExpense::getExpenseNo, kw).or()
                    .like(VehicleExpense::getExpenseDescription, kw));
        }
        IPage<VehicleExpense> source = txService.selectPage(page, wrapper);
        Page<VehicleExpenseVO> result = new Page<>(source.getCurrent(), source.getSize(), source.getTotal());
        result.setRecords(source.getRecords().stream().map(this::toVO).collect(Collectors.toList()));
        return result;
    }

    @Override
    public VehicleExpenseVO detail(Long companyId, Long id) {
        Long company = requireCompany(companyId);
        return toVO(requireExpense(company, id));
    }

    @Override
    public IPage<VehicleExpenseSyncLogVO> syncLogsPage(VehicleExpenseSyncLogQuery query) {
        if (query == null) {
            throw new ServiceException("查询条件不能为空");
        }
        Long companyId = requireCompany(query.getCompanyId());
        long pageNum = query.getPageNum() <= 0L ? 1L : query.getPageNum();
        long pageSize = query.getPageSize() <= 0L ? 10L : Math.min(query.getPageSize(), 200L);
        Page<VehicleExpenseSyncLog> page = new Page<>(pageNum, pageSize);
        var wrapper = Wrappers.<VehicleExpenseSyncLog>lambdaQuery()
                .eq(VehicleExpenseSyncLog::getCompanyId, companyId)
                .eq(query.getSourceId() != null, VehicleExpenseSyncLog::getSourceId, query.getSourceId())
                .eq(StringUtils.hasText(query.getSyncStatus()), VehicleExpenseSyncLog::getSyncStatus,
                        upperOrNull(query.getSyncStatus()))
                .orderByDesc(VehicleExpenseSyncLog::getCreatedAt)
                .orderByDesc(VehicleExpenseSyncLog::getId);
        IPage<VehicleExpenseSyncLog> source = txService.selectSyncLogPage(page, wrapper);
        Page<VehicleExpenseSyncLogVO> result = new Page<>(source.getCurrent(), source.getSize(), source.getTotal());
        result.setRecords(source.getRecords().stream().map(this::toSyncLogVO).collect(Collectors.toList()));
        return result;
    }

    // ------------------------------------------------------------ 维护

    @Override
    public String create(VehicleExpenseUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = upsertFingerprint(VehicleExpenseConstants.ACTION_CREATE, companyId, null, request);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        VehicleExpense record = new VehicleExpense();
        record.setCompanyId(companyId);
        applyFields(companyId, record, request);
        record.setStatus(VehicleExpenseConstants.STATUS_DRAFT);
        record.setGad10CollectStatus(VehicleExpenseConstants.COLLECT_PENDING);
        record.setGad10ExpenseId(null);
        record.setCreatedBy(operator.getOperatorId());
        record.setExpenseNo(numberGenerator.next(VehicleExpenseConstants.NUMBER_EXPENSE, null));
        Long id = txService.create(record, operator, key, fingerprint);
        historyService.record(companyId, VehicleExpenseConstants.HISTORY_BUSINESS_TYPE, id,
                VehicleHistoryConstants.CHANGE_CREATE, null,
                VehicleHistorySnapshots.snapshot(id, record.getExpenseNo(), VehicleExpenseConstants.STATUS_DRAFT),
                null, operator.getOperatorId());
        return String.valueOf(id);
    }

    @Override
    public void update(VehicleExpenseUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        if (request.getId() == null) {
            throw new ServiceException("缺少车辆费用ID");
        }
        String fingerprint = upsertFingerprint(VehicleExpenseConstants.ACTION_UPDATE, companyId, request.getId(),
                request);
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        VehicleExpense current = requireExpense(companyId, request.getId());
        if (!VehicleExpenseConstants.STATUS_DRAFT.equals(current.getStatus())) {
            throw new ServiceException("仅草稿状态的车辆费用可修改，当前状态：" + current.getStatus());
        }
        VehicleExpense patch = new VehicleExpense();
        patch.setId(current.getId());
        applyFields(companyId, patch, request);
        txService.updateDraft(companyId, current, patch, operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 状态动作

    @Override
    public void confirm(Long companyIdRaw, Long id, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(companyIdRaw);
        Long expenseId = ValueFormats.requireId(id, "车辆费用ID");
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, VehicleExpenseConstants.ACTION_CONFIRM,
                str(companyId), str(expenseId)));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        VehicleExpense current = requireExpense(companyId, expenseId);
        if (!VehicleExpenseConstants.STATUS_DRAFT.equals(current.getStatus())) {
            throw new ServiceException("仅草稿状态的车辆费用可确认，当前状态：" + current.getStatus());
        }
        String syncKey = VehicleExpenseConstants.SYNC_KEY_PREFIX + current.getExpenseNo();
        if (txService.countSyncLogBySyncKey(companyId, syncKey) > 0L) {
            throw new ServiceException("费用归集交接记录已存在");
        }
        VehicleExpense patch = new VehicleExpense();
        patch.setId(current.getId());
        patch.setStatus(VehicleExpenseConstants.STATUS_CONFIRMED);
        patch.setConfirmedBy(operator.getOperatorId());
        patch.setConfirmedAt(LocalDateTime.now());
        VehicleExpenseSyncLog syncLog = new VehicleExpenseSyncLog();
        syncLog.setCompanyId(companyId);
        syncLog.setSourceType(VehicleExpenseConstants.SYNC_SOURCE_VEHICLE_EXPENSE);
        syncLog.setSourceId(current.getId());
        syncLog.setSyncKey(syncKey);
        syncLog.setTargetModule(VehicleExpenseConstants.SYNC_TARGET_MODULE);
        syncLog.setPayloadSnapshot(payloadSnapshot(current));
        syncLog.setSyncStatus(VehicleExpenseConstants.SYNC_STATUS_PENDING);
        syncLog.setAttemptCount(0);
        txService.confirm(companyId, current, patch, syncLog, operator, key, fingerprint);
        historyService.record(companyId, VehicleExpenseConstants.HISTORY_BUSINESS_TYPE, current.getId(),
                VehicleHistoryConstants.CHANGE_STATUS_CHANGE,
                VehicleHistorySnapshots.snapshot(current.getId(), current.getExpenseNo(),
                        VehicleExpenseConstants.STATUS_DRAFT),
                VehicleHistorySnapshots.snapshot(current.getId(), current.getExpenseNo(),
                        VehicleExpenseConstants.STATUS_CONFIRMED),
                null, operator.getOperatorId());
    }

    @Override
    public void cancel(Long companyIdRaw, Long id, VehicleExpenseActionRequest request, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(companyIdRaw);
        Long expenseId = ValueFormats.requireId(id, "车辆费用ID");
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        String reason = truncateReason(actionReason(request));
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, VehicleExpenseConstants.ACTION_CANCEL,
                str(companyId), str(expenseId), trim(reason)));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        VehicleExpense current = requireExpense(companyId, expenseId);
        String fromStatus = current.getStatus();
        VehicleExpense patch = new VehicleExpense();
        patch.setStatus(VehicleExpenseConstants.STATUS_CANCELLED);
        VehicleExpenseSyncLog cancelLog = null;
        if (VehicleExpenseConstants.STATUS_DRAFT.equals(fromStatus)) {
            // 草稿未生成交接记录，直接取消
        } else if (VehicleExpenseConstants.STATUS_CONFIRMED.equals(fromStatus)) {
            if (!VehicleExpenseConstants.CANCELLABLE_COLLECT_STATUSES.contains(current.getGad10CollectStatus())) {
                throw new ServiceException("已归集至GAD-10的费用不可取消");
            }
            patch.setGad10CollectStatus(VehicleExpenseConstants.COLLECT_REVERSED);
            cancelLog = txService.selectSyncLogBySource(companyId, current.getId());
        } else {
            throw new ServiceException("当前状态不可取消：" + fromStatus);
        }
        txService.cancel(companyId, current, patch, cancelLog, operator, key, fingerprint, reason);
        historyService.record(companyId, VehicleExpenseConstants.HISTORY_BUSINESS_TYPE, current.getId(),
                VehicleHistoryConstants.CHANGE_STATUS_CHANGE,
                VehicleHistorySnapshots.snapshot(current.getId(), current.getExpenseNo(), fromStatus),
                VehicleHistorySnapshots.snapshot(current.getId(), current.getExpenseNo(),
                        VehicleExpenseConstants.STATUS_CANCELLED),
                reason, operator.getOperatorId());
    }

    @Override
    public void markSyncResult(Long companyIdRaw, Long logIdRaw, VehicleExpenseSyncResultRequest request,
                               String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(companyIdRaw);
        Long logId = ValueFormats.requireId(logIdRaw, "归集交接记录ID");
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        String syncStatus = normalizeSyncResultStatus(request.getSyncStatus());
        Long targetRecordId = null;
        if (VehicleExpenseConstants.SYNC_STATUS_SUCCESS.equals(syncStatus)) {
            targetRecordId = ValueFormats.requireId(request.getTargetRecordId(), "目标费用记录ID");
        }
        String resultMessage = ValueFormats.trimToNull(request.getResultMessage(), RESULT_MESSAGE_MAX_LENGTH,
                "归集结果说明");
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, VehicleExpenseConstants.ACTION_SYNC_RESULT,
                str(companyId), str(logId), syncStatus, str(targetRecordId), trim(resultMessage)));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        VehicleExpenseSyncLog log = txService.selectSyncLogInCompany(companyId, logId);
        if (log == null) {
            throw new ServiceException("归集交接记录不存在或无权访问");
        }
        if (VehicleExpenseConstants.SYNC_STATUS_SUCCESS.equals(log.getSyncStatus())) {
            throw new ServiceException("归集已成功，不可重复登记结果");
        }
        if (!VehicleExpenseConstants.SYNC_MARKABLE_STATUSES.contains(log.getSyncStatus())) {
            throw new ServiceException("当前归集状态不可登记结果：" + log.getSyncStatus());
        }
        VehicleExpense expense = null;
        if (VehicleExpenseConstants.SYNC_SOURCE_VEHICLE_EXPENSE.equals(log.getSourceType())) {
            expense = txService.selectInCompany(companyId, log.getSourceId());
            if (expense == null) {
                throw new ServiceException("关联车辆费用不存在或无权访问");
            }
            if (VehicleExpenseConstants.STATUS_CANCELLED.equals(expense.getStatus())
                    || VehicleExpenseConstants.COLLECT_REVERSED.equals(expense.getGad10CollectStatus())) {
                throw new ServiceException("关联费用已取消或归集已冲回，不可登记归集结果");
            }
        }
        txService.markSyncResult(companyId, log, syncStatus, targetRecordId, resultMessage, expense, operator,
                key, fingerprint);
    }

    // ------------------------------------------------------------ 内部方法

    private void applyFields(Long companyId, VehicleExpense target, VehicleExpenseUpsertRequest request) {
        target.setSiteId(ValueFormats.requireId(request.getSiteId(), "站点ID"));
        Long vehicleId = ValueFormats.requireId(request.getVehicleId(), "车辆ID");
        requireUsableVehicle(companyId, vehicleId);
        target.setVehicleId(vehicleId);
        target.setTripId(optionalId(request.getTripId(), "行程ID"));
        target.setExpenseType(normalizeExpenseType(request.getExpenseType()));
        if (request.getExpenseDate() == null) {
            throw new ServiceException("费用发生日期不能为空");
        }
        target.setExpenseDate(request.getExpenseDate());
        target.setExpenseDescription(ValueFormats.requireText(request.getExpenseDescription(), "费用说明", 1000));
        target.setSupplierId(optionalId(request.getSupplierId(), "供应商ID"));
        target.setSourceType(normalizeSourceType(request.getSourceType()));
        target.setSourceId(optionalId(request.getSourceId(), "来源业务ID"));
        target.setAmount(ValueFormats.requirePositive(request.getAmount(), "费用金额"));
        if (request.getTaxAmount() != null && request.getTaxAmount().compareTo(BigDecimal.ZERO) < 0) {
            throw new ServiceException("税额不能为负数");
        }
        target.setTaxAmount(request.getTaxAmount());
        target.setCurrencyCode(ValueFormats.requireText(request.getCurrencyCode(), "币种", 8));
        target.setCostDepartmentId(optionalId(request.getCostDepartmentId(), "费用承担部门ID"));
        target.setRemark(ValueFormats.trimToNull(request.getRemark(), 1000, "备注"));
    }

    private VehicleExpense requireExpense(Long companyId, Long id) {
        Long expenseId = ValueFormats.requireId(id, "车辆费用ID");
        VehicleExpense expense = txService.selectInCompany(companyId, expenseId);
        if (expense == null) {
            throw new ServiceException("车辆费用不存在或无权访问");
        }
        return expense;
    }

    private Vehicle requireUsableVehicle(Long companyId, Long vehicleId) {
        Vehicle vehicle = vehicleMapper.selectById(vehicleId);
        if (vehicle == null || (vehicle.getDelFlag() != null && !"0".equals(vehicle.getDelFlag()))) {
            throw new ServiceException("车辆不存在或已删除");
        }
        if (!companyId.equals(vehicle.getCompanyId())) {
            throw new ServiceException("车辆不存在或无权访问");
        }
        if (VehicleConstants.STATUS_SCRAPPED.equals(vehicle.getVehicleStatus())) {
            throw new ServiceException("车辆已报废，不能登记车辆费用");
        }
        return vehicle;
    }

    private static String normalizeExpenseType(String value) {
        if (!StringUtils.hasText(value)) {
            throw new ServiceException("费用类型不能为空");
        }
        String normalized = value.trim().toUpperCase();
        if (!VehicleExpenseConstants.EXPENSE_TYPES.contains(normalized)) {
            throw new ServiceException("费用类型不正确，仅支持 FUEL/CHARGING/REPAIR/INSURANCE/INSPECTION/TOLL/PARKING/RENTAL/VIOLATION/OTHER");
        }
        return normalized;
    }

    private static String normalizeSourceType(String value) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        String normalized = value.trim().toUpperCase();
        if (!VehicleExpenseConstants.SOURCE_TYPES.contains(normalized)) {
            throw new ServiceException("来源类型不正确，仅支持 ENERGY/MAINTENANCE/INSURANCE/INSPECTION/MANUAL/OTHER");
        }
        return normalized;
    }

    private static String normalizeSyncResultStatus(String value) {
        if (!StringUtils.hasText(value)) {
            throw new ServiceException("归集结果状态不能为空");
        }
        String normalized = value.trim().toUpperCase();
        if (!VehicleExpenseConstants.SYNC_RESULT_STATUSES.contains(normalized)) {
            throw new ServiceException("归集结果状态不正确，仅支持 SUCCESS/FAILED");
        }
        return normalized;
    }

    private static Long optionalId(Long value, String fieldName) {
        if (value == null) {
            return null;
        }
        if (value <= 0L) {
            throw new ServiceException(fieldName + "不正确");
        }
        return value;
    }

    private static String payloadSnapshot(VehicleExpense expense) {
        return "{\"id\":" + (expense.getId() == null ? "null" : String.valueOf(expense.getId()))
                + ",\"expenseNo\":" + jsonString(expense.getExpenseNo())
                + ",\"vehicleId\":" + (expense.getVehicleId() == null ? "null"
                : String.valueOf(expense.getVehicleId()))
                + ",\"amount\":" + jsonString(expense.getAmount() == null ? null
                : expense.getAmount().toPlainString())
                + ",\"currencyCode\":" + jsonString(expense.getCurrencyCode())
                + ",\"expenseDate\":" + jsonString(expense.getExpenseDate() == null ? null
                : expense.getExpenseDate().toString())
                + ",\"expenseType\":" + jsonString(expense.getExpenseType())
                + "}";
    }

    private static String jsonString(String value) {
        if (value == null) {
            return "null";
        }
        StringBuilder sb = new StringBuilder();
        sb.append('"');
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            switch (c) {
                case '"':
                    sb.append("\\\"");
                    break;
                case '\\':
                    sb.append("\\\\");
                    break;
                case '\n':
                    sb.append("\\n");
                    break;
                case '\r':
                    sb.append("\\r");
                    break;
                case '\t':
                    sb.append("\\t");
                    break;
                default:
                    if (c < 0x20) {
                        sb.append(String.format("\\u%04x", (int) c));
                    } else {
                        sb.append(c);
                    }
            }
        }
        sb.append('"');
        return sb.toString();
    }

    private String upsertFingerprint(String action, Long companyId, Long id, VehicleExpenseUpsertRequest request) {
        return RequestFingerprint.of(Arrays.asList(BIZ, action, str(companyId), str(id),
                str(request.getSiteId()), str(request.getVehicleId()), str(request.getTripId()),
                trim(request.getExpenseType()), str(request.getExpenseDate()),
                trim(request.getExpenseDescription()), str(request.getSupplierId()),
                trim(request.getSourceType()), str(request.getSourceId()), str(request.getAmount()),
                str(request.getTaxAmount()), trim(request.getCurrencyCode()),
                str(request.getCostDepartmentId()), trim(request.getRemark())));
    }

    private VehicleExpenseVO toVO(VehicleExpense expense) {
        VehicleExpenseVO vo = new VehicleExpenseVO();
        vo.setId(ValueFormats.id(expense.getId()));
        vo.setCompanyId(ValueFormats.id(expense.getCompanyId()));
        vo.setSiteId(ValueFormats.id(expense.getSiteId()));
        vo.setExpenseNo(expense.getExpenseNo());
        vo.setVehicleId(ValueFormats.id(expense.getVehicleId()));
        vo.setTripId(ValueFormats.id(expense.getTripId()));
        vo.setExpenseType(expense.getExpenseType());
        vo.setExpenseDate(expense.getExpenseDate() == null ? null : expense.getExpenseDate().toString());
        vo.setExpenseDescription(expense.getExpenseDescription());
        vo.setSupplierId(ValueFormats.id(expense.getSupplierId()));
        vo.setSourceType(expense.getSourceType());
        vo.setSourceId(ValueFormats.id(expense.getSourceId()));
        vo.setAmount(ValueFormats.decimal(expense.getAmount()));
        vo.setTaxAmount(ValueFormats.decimal(expense.getTaxAmount()));
        vo.setCurrencyCode(expense.getCurrencyCode());
        vo.setCostDepartmentId(ValueFormats.id(expense.getCostDepartmentId()));
        vo.setStatus(expense.getStatus());
        vo.setGad10CollectStatus(expense.getGad10CollectStatus());
        vo.setGad10ExpenseId(ValueFormats.id(expense.getGad10ExpenseId()));
        vo.setConfirmedBy(ValueFormats.id(expense.getConfirmedBy()));
        vo.setConfirmedAt(ValueFormats.dateTime(expense.getConfirmedAt()));
        vo.setRemark(expense.getRemark());
        vo.setCreatedBy(ValueFormats.id(expense.getCreatedBy()));
        vo.setCreatedAt(ValueFormats.dateTime(expense.getCreatedAt()));
        vo.setUpdatedAt(ValueFormats.dateTime(expense.getUpdatedAt()));
        return vo;
    }

    private VehicleExpenseSyncLogVO toSyncLogVO(VehicleExpenseSyncLog log) {
        VehicleExpenseSyncLogVO vo = new VehicleExpenseSyncLogVO();
        vo.setId(ValueFormats.id(log.getId()));
        vo.setCompanyId(ValueFormats.id(log.getCompanyId()));
        vo.setSourceType(log.getSourceType());
        vo.setSourceId(ValueFormats.id(log.getSourceId()));
        vo.setSyncKey(log.getSyncKey());
        vo.setTargetModule(log.getTargetModule());
        vo.setTargetRecordId(ValueFormats.id(log.getTargetRecordId()));
        vo.setPayloadSnapshot(log.getPayloadSnapshot());
        vo.setSyncStatus(log.getSyncStatus());
        vo.setAttemptCount(log.getAttemptCount());
        vo.setLastAttemptAt(ValueFormats.dateTime(log.getLastAttemptAt()));
        vo.setResultMessage(log.getResultMessage());
        vo.setCreatedAt(ValueFormats.dateTime(log.getCreatedAt()));
        vo.setUpdatedAt(ValueFormats.dateTime(log.getUpdatedAt()));
        return vo;
    }

    private static String actionReason(VehicleExpenseActionRequest request) {
        if (request == null) {
            return null;
        }
        if (StringUtils.hasText(request.getReason())) {
            return request.getReason().trim();
        }
        if (StringUtils.hasText(request.getComment())) {
            return request.getComment().trim();
        }
        if (StringUtils.hasText(request.getRemark())) {
            return request.getRemark().trim();
        }
        return null;
    }

    private static String truncateReason(String value) {
        if (value == null || value.length() <= REASON_MAX_LENGTH) {
            return value;
        }
        return value.substring(0, REASON_MAX_LENGTH);
    }

    private static Long requireCompany(Long companyId) {
        if (companyId == null || companyId <= 0L) {
            throw new ServiceException("缺少公司ID");
        }
        return companyId;
    }

    private static String upperOrNull(String value) {
        return StringUtils.hasText(value) ? value.trim().toUpperCase() : null;
    }

    private static String str(Object value) {
        return value == null ? "" : String.valueOf(value);
    }

    private static String trim(String value) {
        return value == null ? "" : value.trim();
    }
}
