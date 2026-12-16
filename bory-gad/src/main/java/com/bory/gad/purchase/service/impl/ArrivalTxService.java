package com.bory.gad.purchase.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.purchase.domain.Arrival;
import com.bory.gad.purchase.domain.ArrivalItem;
import com.bory.gad.purchase.mapper.ArrivalItemMapper;
import com.bory.gad.purchase.mapper.ArrivalMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * 到货登记写事务（与编排服务分开，避免 Spring 自调用绕过事务代理）。
 *
 * <p>顺序固定：主表 CAS → 明细 → 状态流转日志 → 幂等记录，同事务提交，失败一起回滚。
 * 到货侧不产生任何库存动作（02.5.3.2.4 C-16），因此这里没有余额/流水写入。
 */
@Service
public class ArrivalTxService {

    static final String BIZ = Arrival.NUMBER_BUSINESS_TYPE;

    private static final String LABEL = "到货登记";

    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final ArrivalMapper arrivalMapper;

    private final ArrivalItemMapper arrivalItemMapper;

    private final AuditTrail auditTrail;

    private final IdempotencyGuard idempotencyGuard;

    public ArrivalTxService(ArrivalMapper arrivalMapper, ArrivalItemMapper arrivalItemMapper,
                           AuditTrail auditTrail, IdempotencyGuard idempotencyGuard) {
        this.arrivalMapper = arrivalMapper;
        this.arrivalItemMapper = arrivalItemMapper;
        this.auditTrail = auditTrail;
        this.idempotencyGuard = idempotencyGuard;
    }

    @Transactional(rollbackFor = Exception.class)
    public Long create(Arrival arrival, List<ArrivalItem> items, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        arrival.setStatus(Arrival.STATUS_REGISTERED);
        arrival.setVersionNo(0);
        arrival.setDelFlag("0");
        arrival.setCreatedBy(operator.getOperatorId());
        arrival.setCreatedAt(now);
        arrival.setUpdatedBy(operator.getOperatorId());
        arrival.setUpdatedAt(now);
        arrivalMapper.insert(arrival);
        for (ArrivalItem item : items) {
            item.setArrivalId(arrival.getId());
            item.setCompanyId(arrival.getCompanyId());
            item.setCreatedAt(now);
            item.setDelFlag("0");
            arrivalItemMapper.insert(item);
        }
        auditTrail.logStatus(arrival.getCompanyId(), BIZ, arrival.getId(), StatusLog.DIM_BUSINESS,
                null, Arrival.STATUS_REGISTERED, "REGISTER", operator, null);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, arrival.getId(),
                arrival.getCompanyId(), operator.getOperatorId());
        return arrival.getId();
    }

    /** 修改：明细整组重建（未进入验收前，历史可覆盖；进入验收后由编排层拒绝）。 */
    @Transactional(rollbackFor = Exception.class)
    public void update(Arrival patch, List<ArrivalItem> items, String fromStatus, OperatorContext operator,
                       String idempotencyKey, String fingerprint, String reason) {
        patch.setUpdatedBy(operator.getOperatorId());
        patch.setUpdatedAt(LocalDateTime.now());
        int rows = arrivalMapper.updateById(patch);
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        arrivalItemMapper.softDeleteByArrival(patch.getCompanyId(), patch.getId());
        LocalDateTime now = LocalDateTime.now();
        int lineNo = 1;
        for (ArrivalItem item : items) {
            item.setArrivalId(patch.getId());
            item.setCompanyId(patch.getCompanyId());
            item.setArrivalLineNo(lineNo++);
            item.setAcceptedQty(java.math.BigDecimal.ZERO);
            item.setUnacceptedQty(java.math.BigDecimal.ZERO);
            item.setCreatedAt(now);
            item.setDelFlag("0");
            arrivalItemMapper.insert(item);
        }
        auditTrail.logStatus(patch.getCompanyId(), BIZ, patch.getId(), StatusLog.DIM_BUSINESS,
                fromStatus, fromStatus, "EDIT", operator, reason);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, patch.getId(),
                patch.getCompanyId(), operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void cancel(Arrival current, String reason, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        int rows = arrivalMapper.cancel(current.getCompanyId(), current.getId(), reason, operator.getOperatorId());
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getStatus(), Arrival.STATUS_CANCELLED, "CANCEL", operator, reason);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    /**
     * 验收回写后刷新到货状态（矩阵 AR-T02/AR-T03）。
     *
     * <p>只前进不回退：CAS 谓词带上读到的原状态，冲突时重读重试（最多三次），
     * 目标状态由「是否还有未验量」重新计算，不接受调用方传目标值。
     */
    @Transactional(rollbackFor = Exception.class)
    public void refreshStatus(Long companyId, Long arrivalId, String reason, OperatorContext operator) {
        for (int attempt = 0; attempt < 3; attempt++) {
            Arrival current = selectInCompany(companyId, arrivalId);
            if (current == null || Arrival.STATUS_CANCELLED.equals(current.getStatus())) {
                return;
            }
            boolean finished = arrivalItemMapper.sumUninspectedQty(companyId, arrivalId).signum() <= 0;
            String target = finished ? Arrival.STATUS_ACCEPTED : Arrival.STATUS_PARTIAL_ACCEPTED;
            if (target.equals(current.getStatus())) {
                return;
            }
            int rows = arrivalMapper.casStatus(companyId, arrivalId, current.getStatus(), target,
                    operator.getOperatorId());
            if (rows > 0) {
                auditTrail.logStatus(companyId, BIZ, arrivalId, StatusLog.DIM_BUSINESS,
                        current.getStatus(), target, "ACCEPT_SYNC", operator, reason);
                return;
            }
        }
        throw new ServiceException("到货状态并发更新冲突，请刷新后重试");
    }

    /** 归属校验放在写事务里：company_id 谓词必须出现在同一条语句（防跨租户越权）。 */
    Arrival selectInCompany(Long companyId, Long id) {
        return arrivalMapper.selectOne(Wrappers.<Arrival>lambdaQuery()
                .eq(Arrival::getId, id)
                .eq(Arrival::getCompanyId, companyId)
                .last("LIMIT 1"));
    }

    /** yyyy-MM-dd HH:mm:ss / yyyy-MM-dd / ISO 本地日期，空值返回 null。 */
    static LocalDateTime parseDateTime(String value, String fieldName) {
        if (value == null || value.trim().isEmpty()) {
            return null;
        }
        String text = value.trim();
        try {
            if (text.length() <= 10) {
                return LocalDate.parse(text).atStartOfDay();
            }
            String normalized = text.replace('T', ' ');
            if (normalized.length() == 16) {
                normalized = normalized + ":00";
            }
            return LocalDateTime.parse(normalized, DATE_TIME);
        } catch (RuntimeException ex) {
            throw new ServiceException(fieldName + "格式应为 yyyy-MM-dd 或 yyyy-MM-dd HH:mm:ss");
        }
    }

    /** 业务日期缺省口径：优先取入参，其次取当前时间（02.1.6 §4 允许补录当日到货）。 */
    static LocalDateTime orNow(String value, String fieldName) {
        LocalDateTime parsed = parseDateTime(value, fieldName);
        return parsed == null ? LocalDateTime.now() : parsed;
    }
}
