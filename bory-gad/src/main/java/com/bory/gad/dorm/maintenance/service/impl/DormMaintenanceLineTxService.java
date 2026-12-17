package com.bory.gad.dorm.maintenance.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.dorm.base.constants.DormBaseConstants;
import com.bory.gad.dorm.base.service.IDormBusinessHistoryService;
import com.bory.gad.dorm.maintenance.constants.DormMaintenanceConstants;
import com.bory.gad.dorm.maintenance.domain.DormMaintenance;
import com.bory.gad.dorm.maintenance.domain.DormMaintenanceLine;
import com.bory.gad.dorm.maintenance.mapper.DormMaintenanceLineMapper;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 宿舍维修费用明细写事务：明细表无 company_id，归属由维修单校验；
 * 业务历史统一记入 BUSINESS_MAINTENANCE（businessId = maintenanceId，changeType = UPDATE）；
 * 幂等记录业务类型使用 GAD_DORM_MAINTENANCE_LINE。
 */
@Service
public class DormMaintenanceLineTxService {

    private static final String LINE_BIZ = DormMaintenanceConstants.BIZ_MAINTENANCE_LINE;

    private static final String LABEL = "维修费用明细";

    private final DormMaintenanceLineMapper lineMapper;

    private final IDormBusinessHistoryService businessHistoryService;

    private final AuditTrail auditTrail;

    private final IdempotencyGuard idempotencyGuard;

    public DormMaintenanceLineTxService(DormMaintenanceLineMapper lineMapper,
                                        IDormBusinessHistoryService businessHistoryService,
                                        AuditTrail auditTrail,
                                        IdempotencyGuard idempotencyGuard) {
        this.lineMapper = lineMapper;
        this.businessHistoryService = businessHistoryService;
        this.auditTrail = auditTrail;
        this.idempotencyGuard = idempotencyGuard;
    }

    @Transactional(rollbackFor = Exception.class)
    public Long add(DormMaintenance maintenance, DormMaintenanceLine line, String reason,
                    OperatorContext operator, String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        List<DormMaintenanceLine> oldLines = loadLines(maintenance.getId());
        line.setId(null);
        line.setMaintenanceId(maintenance.getId());
        line.setCreatedAt(now);
        try {
            lineMapper.insert(line);
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("费用明细行号已存在");
        }
        List<DormMaintenanceLine> newLines = new ArrayList<>(oldLines);
        newLines.add(line);
        recordHistoryAndAudit(maintenance, oldLines, newLines, DormMaintenanceConstants.ACTION_ADD, reason, operator);
        idempotencyGuard.record(LINE_BIZ, idempotencyKey, fingerprint, line.getId(),
                maintenance.getCompanyId(), operator.getOperatorId());
        return line.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void update(DormMaintenance maintenance, DormMaintenanceLine current, DormMaintenanceLine patch,
                       String reason, OperatorContext operator, String idempotencyKey, String fingerprint) {
        List<DormMaintenanceLine> oldLines = loadLines(maintenance.getId());
        int rows = lineMapper.update(null, Wrappers.<DormMaintenanceLine>lambdaUpdate()
                .set(DormMaintenanceLine::getLineNo, patch.getLineNo())
                .set(DormMaintenanceLine::getLineType, patch.getLineType())
                .set(DormMaintenanceLine::getItemName, patch.getItemName())
                .set(DormMaintenanceLine::getSpecification, patch.getSpecification())
                .set(DormMaintenanceLine::getQuantity, patch.getQuantity())
                .set(DormMaintenanceLine::getUnitCode, patch.getUnitCode())
                .set(DormMaintenanceLine::getUnitPrice, patch.getUnitPrice())
                .set(DormMaintenanceLine::getAmount, patch.getAmount())
                .set(DormMaintenanceLine::getCurrencyCode, patch.getCurrencyCode())
                .set(DormMaintenanceLine::getSupplierId, patch.getSupplierId())
                .set(DormMaintenanceLine::getRemark, patch.getRemark())
                .eq(DormMaintenanceLine::getId, current.getId())
                .eq(DormMaintenanceLine::getMaintenanceId, maintenance.getId()));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        List<DormMaintenanceLine> newLines = replaceLine(oldLines, current.getId(), patch);
        recordHistoryAndAudit(maintenance, oldLines, newLines, DormMaintenanceConstants.ACTION_UPDATE,
                reason, operator);
        idempotencyGuard.record(LINE_BIZ, idempotencyKey, fingerprint, current.getId(),
                maintenance.getCompanyId(), operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void delete(DormMaintenance maintenance, DormMaintenanceLine line, String reason,
                       OperatorContext operator, String idempotencyKey, String fingerprint) {
        List<DormMaintenanceLine> oldLines = loadLines(maintenance.getId());
        int rows = lineMapper.delete(Wrappers.<DormMaintenanceLine>lambdaQuery()
                .eq(DormMaintenanceLine::getId, line.getId())
                .eq(DormMaintenanceLine::getMaintenanceId, maintenance.getId()));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        List<DormMaintenanceLine> newLines = new ArrayList<>();
        for (DormMaintenanceLine old : oldLines) {
            if (!line.getId().equals(old.getId())) {
                newLines.add(old);
            }
        }
        recordHistoryAndAudit(maintenance, oldLines, newLines, DormMaintenanceConstants.ACTION_DELETE,
                reason, operator);
        idempotencyGuard.record(LINE_BIZ, idempotencyKey, fingerprint, line.getId(),
                maintenance.getCompanyId(), operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public int replace(DormMaintenance maintenance, List<DormMaintenanceLine> items, String reason,
                       OperatorContext operator, String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        List<DormMaintenanceLine> oldLines = loadLines(maintenance.getId());
        lineMapper.delete(Wrappers.<DormMaintenanceLine>lambdaQuery()
                .eq(DormMaintenanceLine::getMaintenanceId, maintenance.getId()));
        int inserted = 0;
        if (items != null) {
            for (DormMaintenanceLine item : items) {
                item.setId(null);
                item.setMaintenanceId(maintenance.getId());
                item.setCreatedAt(now);
                try {
                    lineMapper.insert(item);
                } catch (DuplicateKeyException ex) {
                    throw new ServiceException("费用明细行号已存在");
                }
                inserted++;
            }
        }
        recordHistoryAndAudit(maintenance, oldLines, items == null ? List.of() : items,
                DormMaintenanceConstants.ACTION_REPLACE, reason, operator);
        idempotencyGuard.record(LINE_BIZ, idempotencyKey, fingerprint, maintenance.getId(),
                maintenance.getCompanyId(), operator.getOperatorId());
        return inserted;
    }

    // ------------------------------------------------------------ 内部

    private List<DormMaintenanceLine> loadLines(Long maintenanceId) {
        List<DormMaintenanceLine> lines = lineMapper.selectList(Wrappers.<DormMaintenanceLine>lambdaQuery()
                .eq(DormMaintenanceLine::getMaintenanceId, maintenanceId)
                .orderByAsc(DormMaintenanceLine::getLineNo)
                .orderByAsc(DormMaintenanceLine::getId));
        return lines == null ? new ArrayList<>() : new ArrayList<>(lines);
    }

    private static List<DormMaintenanceLine> replaceLine(List<DormMaintenanceLine> oldLines, Long lineId,
                                                         DormMaintenanceLine patch) {
        List<DormMaintenanceLine> newLines = new ArrayList<>();
        boolean replaced = false;
        for (DormMaintenanceLine old : oldLines) {
            if (lineId.equals(old.getId())) {
                newLines.add(patch);
                replaced = true;
            } else {
                newLines.add(old);
            }
        }
        if (!replaced) {
            newLines.add(patch);
        }
        return newLines;
    }

    private void recordHistoryAndAudit(DormMaintenance maintenance, List<DormMaintenanceLine> before,
                                       List<DormMaintenanceLine> after, String action, String reason,
                                       OperatorContext operator) {
        businessHistoryService.record(maintenance.getCompanyId(), DormBaseConstants.BUSINESS_MAINTENANCE,
                maintenance.getId(), DormBaseConstants.BIZ_CHANGE_UPDATE,
                DormMaintenanceSupport.lineListSnapshot(before),
                DormMaintenanceSupport.lineListSnapshot(after),
                reason, operator.getOperatorId());
        auditTrail.logStatus(maintenance.getCompanyId(), DormMaintenanceConstants.BIZ_MAINTENANCE_LINE,
                maintenance.getId(), StatusLog.DIM_BUSINESS, maintenance.getStatus(), maintenance.getStatus(),
                action, operator,
                DormMaintenanceSupport.truncate(reason, DormBaseConstants.STATUS_LOG_REASON_MAX_LEN));
    }
}
