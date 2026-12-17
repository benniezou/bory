package com.bory.gad.canteen.finance.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.gad.canteen.finance.constants.CanteenFinanceConstants;
import com.bory.gad.canteen.finance.domain.CanteenDailyStatistics;
import com.bory.gad.canteen.finance.mapper.CanteenDailyStatisticsMapper;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.OperatorContext;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 餐厅营业日统计快照写事务：按 (company_id, canteen_id, statistics_date, meal_period_id) 先查后写实现 NULL 安全 upsert。
 *
 * <p>表唯一索引 uk_gad_canteen_daily_statistics 含可空列 meal_period_id，MySQL 下 NULL 不参与唯一性判定，
 * 因此全天汇总行（meal_period_id IS NULL）不能依赖唯一索引防重，必须在事务内先按
 * {@code meal_period_id IS NULL} 精确查询：存在则 CAS 刷新统计值，不存在才插入，避免产生重复汇总行；
 * 并发插入由 DuplicateKeyException 兜底转为业务冲突提示重试。
 */
@Service
public class CanteenDailyStatisticsTxService {

    private static final String BIZ = CanteenFinanceConstants.BIZ_DAILY_STATISTICS;

    private static final String LABEL = "餐厅营业日统计快照";

    private final CanteenDailyStatisticsMapper snapshotMapper;

    private final AuditTrail auditTrail;

    public CanteenDailyStatisticsTxService(CanteenDailyStatisticsMapper snapshotMapper,
                                           AuditTrail auditTrail) {
        this.snapshotMapper = snapshotMapper;
        this.auditTrail = auditTrail;
    }

    /**
     * 生成或刷新快照：同公司同餐厅同日期同餐次（含 NULL 全天汇总）已存在则 CAS 刷新全部统计列与 generated_at，否则新增。
     */
    @Transactional(rollbackFor = Exception.class)
    public CanteenDailyStatistics saveOrRefresh(CanteenDailyStatistics snapshot, String reason,
                                                OperatorContext operator) {
        Long companyId = snapshot.getCompanyId();
        Long canteenId = snapshot.getCanteenId();
        LocalDate statisticsDate = snapshot.getStatisticsDate();
        Long mealPeriodId = snapshot.getMealPeriodId();
        LocalDateTime now = LocalDateTime.now();
        if (snapshot.getGeneratedAt() == null) {
            snapshot.setGeneratedAt(now);
        }
        CanteenDailyStatistics existing = findExisting(companyId, canteenId, statisticsDate, mealPeriodId);
        if (existing != null) {
            int rows = snapshotMapper.update(null, Wrappers.<CanteenDailyStatistics>lambdaUpdate()
                    .set(CanteenDailyStatistics::getEligibleCount, snapshot.getEligibleCount())
                    .set(CanteenDailyStatistics::getActualDinerCount, snapshot.getActualDinerCount())
                    .set(CanteenDailyStatistics::getMealQuantity, snapshot.getMealQuantity())
                    .set(CanteenDailyStatistics::getGrossAmount, snapshot.getGrossAmount())
                    .set(CanteenDailyStatistics::getSubsidyAmount, snapshot.getSubsidyAmount())
                    .set(CanteenDailyStatistics::getPayableAmount, snapshot.getPayableAmount())
                    .set(CanteenDailyStatistics::getCurrencyCode, snapshot.getCurrencyCode())
                    .set(CanteenDailyStatistics::getGeneratedAt, snapshot.getGeneratedAt())
                    .eq(CanteenDailyStatistics::getId, existing.getId())
                    .eq(CanteenDailyStatistics::getCompanyId, companyId)
                    .eq(CanteenDailyStatistics::getCanteenId, canteenId)
                    .eq(CanteenDailyStatistics::getStatisticsDate, statisticsDate)
                    .eq(mealPeriodId != null, CanteenDailyStatistics::getMealPeriodId, mealPeriodId)
                    .isNull(mealPeriodId == null, CanteenDailyStatistics::getMealPeriodId));
            OptimisticLockUtils.checkUpdated(rows, LABEL);
            snapshot.setId(existing.getId());
            snapshot.setCreatedAt(existing.getCreatedAt());
            auditTrail.logStatus(companyId, BIZ, snapshot.getId(), StatusLog.DIM_BUSINESS,
                    CanteenFinanceConstants.SNAPSHOT_STATUS_GENERATED,
                    CanteenFinanceConstants.SNAPSHOT_STATUS_REFRESHED,
                    CanteenFinanceConstants.ACTION_GENERATE, operator,
                    CanteenFinanceSupport.truncate(reason,
                            CanteenFinanceConstants.STATUS_LOG_REASON_MAX_LEN));
            return snapshot;
        }
        snapshot.setId(null);
        snapshot.setCreatedAt(now);
        try {
            snapshotMapper.insert(snapshot);
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("餐厅营业日统计快照已存在，请刷新后重试");
        }
        auditTrail.logStatus(companyId, BIZ, snapshot.getId(), StatusLog.DIM_BUSINESS,
                null, CanteenFinanceConstants.SNAPSHOT_STATUS_GENERATED,
                CanteenFinanceConstants.ACTION_GENERATE, operator,
                CanteenFinanceSupport.truncate(reason,
                        CanteenFinanceConstants.STATUS_LOG_REASON_MAX_LEN));
        return snapshot;
    }

    /**
     * NULL 安全存在性查询：mealPeriodId 为空时必须用 meal_period_id IS NULL，不能用等值比较。
     */
    CanteenDailyStatistics findExisting(Long companyId, Long canteenId, LocalDate statisticsDate,
                                        Long mealPeriodId) {
        List<CanteenDailyStatistics> rows = snapshotMapper.selectList(
                Wrappers.<CanteenDailyStatistics>lambdaQuery()
                        .eq(CanteenDailyStatistics::getCompanyId, companyId)
                        .eq(CanteenDailyStatistics::getCanteenId, canteenId)
                        .eq(CanteenDailyStatistics::getStatisticsDate, statisticsDate)
                        .eq(mealPeriodId != null, CanteenDailyStatistics::getMealPeriodId, mealPeriodId)
                        .isNull(mealPeriodId == null, CanteenDailyStatistics::getMealPeriodId)
                        .orderByDesc(CanteenDailyStatistics::getId));
        return rows == null || rows.isEmpty() ? null : rows.get(0);
    }
}
