package com.bory.gad.dorm.daily.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.dorm.base.constants.DormBaseConstants;
import com.bory.gad.dorm.daily.constants.DormDailyConstants;
import com.bory.gad.dorm.daily.domain.DormStatisticsSnapshot;
import com.bory.gad.dorm.daily.mapper.DormStatisticsSnapshotMapper;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 宿舍统计快照写事务：按 (company_id, snapshot_date, building_id) 先查后写实现 NULL 安全 upsert。
 *
 * <p>表唯一索引 uk_gad_dormitory_statistics 含可空列 building_id，MySQL 下 NULL 不参与唯一性判定，
 * 因此公司汇总行（building_id IS NULL）不能依赖唯一索引防重，必须在事务内先按
 * {@code building_id IS NULL} 精确查询：存在则刷新统计值，不存在才插入，避免产生重复汇总行。
 */
@Service
public class DormStatisticsSnapshotTxService {

    private static final String BIZ = DormDailyConstants.BIZ_STATISTICS;

    private static final String LABEL = "宿舍统计快照";

    private final DormStatisticsSnapshotMapper snapshotMapper;

    private final AuditTrail auditTrail;

    public DormStatisticsSnapshotTxService(DormStatisticsSnapshotMapper snapshotMapper,
                                           AuditTrail auditTrail) {
        this.snapshotMapper = snapshotMapper;
        this.auditTrail = auditTrail;
    }

    /**
     * 生成或刷新快照：同公司同日期同楼栋（含 NULL 汇总）已存在则刷新全部统计列与 generated_at，否则新增。
     */
    @Transactional(rollbackFor = Exception.class)
    public DormStatisticsSnapshot saveOrRefresh(DormStatisticsSnapshot snapshot, String reason,
                                                OperatorContext operator) {
        Long companyId = snapshot.getCompanyId();
        LocalDate snapshotDate = snapshot.getSnapshotDate();
        Long buildingId = snapshot.getBuildingId();
        LocalDateTime now = LocalDateTime.now();
        if (snapshot.getGeneratedAt() == null) {
            snapshot.setGeneratedAt(now);
        }
        DormStatisticsSnapshot existing = findExisting(companyId, snapshotDate, buildingId);
        if (existing != null) {
            int rows = snapshotMapper.update(null, Wrappers.<DormStatisticsSnapshot>lambdaUpdate()
                    .set(DormStatisticsSnapshot::getRoomTotal, snapshot.getRoomTotal())
                    .set(DormStatisticsSnapshot::getBedTotal, snapshot.getBedTotal())
                    .set(DormStatisticsSnapshot::getBedOccupied, snapshot.getBedOccupied())
                    .set(DormStatisticsSnapshot::getBedReserved, snapshot.getBedReserved())
                    .set(DormStatisticsSnapshot::getBedAvailable, snapshot.getBedAvailable())
                    .set(DormStatisticsSnapshot::getBedMaintenance, snapshot.getBedMaintenance())
                    .set(DormStatisticsSnapshot::getEmployeeCount, snapshot.getEmployeeCount())
                    .set(DormStatisticsSnapshot::getOccupancyRate, snapshot.getOccupancyRate())
                    .set(DormStatisticsSnapshot::getMonthlyFeeAmount, snapshot.getMonthlyFeeAmount())
                    .set(DormStatisticsSnapshot::getOutstandingAmount, snapshot.getOutstandingAmount())
                    .set(DormStatisticsSnapshot::getExceptionCount, snapshot.getExceptionCount())
                    .set(DormStatisticsSnapshot::getGeneratedAt, snapshot.getGeneratedAt())
                    .eq(DormStatisticsSnapshot::getId, existing.getId())
                    .eq(DormStatisticsSnapshot::getCompanyId, companyId)
                    .eq(DormStatisticsSnapshot::getSnapshotDate, snapshotDate)
                    .eq(buildingId != null, DormStatisticsSnapshot::getBuildingId, buildingId)
                    .isNull(buildingId == null, DormStatisticsSnapshot::getBuildingId));
            OptimisticLockUtils.checkUpdated(rows, LABEL);
            snapshot.setId(existing.getId());
            snapshot.setCreatedAt(existing.getCreatedAt());
            auditTrail.logStatus(companyId, BIZ, snapshot.getId(), StatusLog.DIM_BUSINESS,
                    DormDailyConstants.SNAPSHOT_STATUS_GENERATED,
                    DormDailyConstants.SNAPSHOT_STATUS_REFRESHED,
                    DormDailyConstants.ACTION_GENERATE, operator,
                    DormDailySupport.truncate(reason, DormBaseConstants.STATUS_LOG_REASON_MAX_LEN));
            return snapshot;
        }
        snapshot.setId(null);
        snapshot.setCreatedAt(now);
        try {
            snapshotMapper.insert(snapshot);
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("统计快照已存在，请刷新后重试");
        }
        auditTrail.logStatus(companyId, BIZ, snapshot.getId(), StatusLog.DIM_BUSINESS,
                null, DormDailyConstants.SNAPSHOT_STATUS_GENERATED, DormDailyConstants.ACTION_GENERATE,
                operator, DormDailySupport.truncate(reason, DormBaseConstants.STATUS_LOG_REASON_MAX_LEN));
        return snapshot;
    }

    /**
     * NULL 安全存在性查询：buildingId 为空时必须用 building_id IS NULL，不能用等值比较。
     */
    DormStatisticsSnapshot findExisting(Long companyId, LocalDate snapshotDate, Long buildingId) {
        List<DormStatisticsSnapshot> rows = snapshotMapper.selectList(
                Wrappers.<DormStatisticsSnapshot>lambdaQuery()
                        .eq(DormStatisticsSnapshot::getCompanyId, companyId)
                        .eq(DormStatisticsSnapshot::getSnapshotDate, snapshotDate)
                        .eq(buildingId != null, DormStatisticsSnapshot::getBuildingId, buildingId)
                        .isNull(buildingId == null, DormStatisticsSnapshot::getBuildingId)
                        .orderByDesc(DormStatisticsSnapshot::getId));
        return rows == null || rows.isEmpty() ? null : rows.get(0);
    }
}
