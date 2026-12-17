package com.bory.gad.canteen.finance.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.canteen.base.constants.CanteenBaseConstants;
import com.bory.gad.canteen.base.domain.Canteen;
import com.bory.gad.canteen.base.domain.CanteenEmployeeEligibility;
import com.bory.gad.canteen.base.domain.CanteenMealPeriod;
import com.bory.gad.canteen.base.mapper.CanteenEmployeeEligibilityMapper;
import com.bory.gad.canteen.base.mapper.CanteenMapper;
import com.bory.gad.canteen.base.mapper.CanteenMealPeriodMapper;
import com.bory.gad.canteen.finance.constants.CanteenFinanceConstants;
import com.bory.gad.canteen.finance.domain.CanteenDailyStatistics;
import com.bory.gad.canteen.finance.dto.CanteenDailyStatisticsGenerateRequest;
import com.bory.gad.canteen.finance.dto.CanteenDailyStatisticsQuery;
import com.bory.gad.canteen.finance.mapper.CanteenDailyStatisticsMapper;
import com.bory.gad.canteen.finance.service.ICanteenDailyStatisticsService;
import com.bory.gad.canteen.finance.vo.CanteenDailyStatisticsVO;
import com.bory.gad.canteen.meal.constants.CanteenMealConstants;
import com.bory.gad.canteen.meal.domain.CanteenMealRecord;
import com.bory.gad.canteen.meal.mapper.CanteenMealRecordMapper;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.common.support.ValueFormats;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 餐厅营业日统计快照编排（gad_canteen_daily_statistics，批次7C）：基于 7A/7B 既有实体只读汇总，
 * 按 (company_id, canteen_id, statistics_date, meal_period_id) 幂等 upsert（meal_period_id NULL = 全天）。
 *
 * <p>口径：
 * <ul>
 *   <li>eligible_count：当日有效就餐资格去重员工数（eligibility_status=ACTIVE，valid_from ≤ 当日，
 *       valid_to 为空或 ≥ 当日；餐厅为空或等于当前餐厅；指定餐次时餐次为空或等于当前餐次）；</li>
 *   <li>actual_diner_count：当日 NORMAL 就餐记录去重就餐人数（优先 employee_id，其次 employee_name、
 *       external_record_no、记录ID 兜底；排除 REVERSED/VOID）；</li>
 *   <li>meal_quantity/gross_amount/subsidy_amount/payable_amount：当日 NORMAL 记录合计
 *       （数量 4 位小数、金额 2 位小数 HALF_UP，无记录时为 0）；</li>
 *   <li>currency_code：记录币种唯一时取该币种，无记录或多币种为空。</li>
 * </ul>
 */
@Service
public class CanteenDailyStatisticsServiceImpl implements ICanteenDailyStatisticsService {

    private final CanteenDailyStatisticsTxService txService;

    private final CanteenDailyStatisticsMapper snapshotMapper;

    private final CanteenMapper canteenMapper;

    private final CanteenMealPeriodMapper mealPeriodMapper;

    private final CanteenEmployeeEligibilityMapper eligibilityMapper;

    private final CanteenMealRecordMapper mealRecordMapper;

    private final CompanyScopeResolver companyScopeResolver;

    public CanteenDailyStatisticsServiceImpl(CanteenDailyStatisticsTxService txService,
                                             CanteenDailyStatisticsMapper snapshotMapper,
                                             CanteenMapper canteenMapper,
                                             CanteenMealPeriodMapper mealPeriodMapper,
                                             CanteenEmployeeEligibilityMapper eligibilityMapper,
                                             CanteenMealRecordMapper mealRecordMapper,
                                             CompanyScopeResolver companyScopeResolver) {
        this.txService = txService;
        this.snapshotMapper = snapshotMapper;
        this.canteenMapper = canteenMapper;
        this.mealPeriodMapper = mealPeriodMapper;
        this.eligibilityMapper = eligibilityMapper;
        this.mealRecordMapper = mealRecordMapper;
        this.companyScopeResolver = companyScopeResolver;
    }

    // ------------------------------------------------------------ 查询

    @Override
    public IPage<CanteenDailyStatisticsVO> page(CanteenDailyStatisticsQuery query) {
        if (query == null) {
            throw new ServiceException("查询条件不能为空");
        }
        Long companyId = CanteenFinanceSupport.requireCompany(query.getCompanyId());
        long pageNum = CanteenFinanceSupport.pageNum(query.getPageNum());
        long pageSize = CanteenFinanceSupport.pageSize(query.getPageSize());
        CanteenFinanceSupport.checkOptionalId(query.getCanteenId(), "餐厅ID");
        CanteenFinanceSupport.checkOptionalId(query.getMealPeriodId(), "餐次ID");
        Page<CanteenDailyStatistics> page = new Page<>(pageNum, pageSize);
        var wrapper = Wrappers.<CanteenDailyStatistics>lambdaQuery()
                .eq(CanteenDailyStatistics::getCompanyId, companyId)
                .eq(query.getCanteenId() != null, CanteenDailyStatistics::getCanteenId, query.getCanteenId())
                .eq(query.getStatisticsDate() != null, CanteenDailyStatistics::getStatisticsDate,
                        query.getStatisticsDate())
                .eq(query.getMealPeriodId() != null, CanteenDailyStatistics::getMealPeriodId,
                        query.getMealPeriodId())
                .orderByDesc(CanteenDailyStatistics::getStatisticsDate)
                .orderByDesc(CanteenDailyStatistics::getId);
        IPage<CanteenDailyStatistics> source = snapshotMapper.selectPage(page, wrapper);
        if (source == null) {
            return new Page<>(pageNum, pageSize, 0);
        }
        Page<CanteenDailyStatisticsVO> result = new Page<>(source.getCurrent(), source.getSize(),
                source.getTotal());
        List<CanteenDailyStatistics> records = source.getRecords() == null ? List.of() : source.getRecords();
        result.setRecords(records.stream().map(this::toVO).collect(Collectors.toList()));
        return result;
    }

    @Override
    public CanteenDailyStatisticsVO detail(Long companyId, Long id) {
        Long resolvedCompanyId = CanteenFinanceSupport.requireCompany(companyId);
        Long snapshotId = ValueFormats.requireId(id, "统计快照ID");
        return toVO(requireAccessible(resolvedCompanyId, snapshotId));
    }

    @Override
    public CanteenDailyStatisticsVO detailByDimension(Long companyId, Long canteenId, LocalDate statisticsDate,
                                                      Long mealPeriodId) {
        Long resolvedCompanyId = CanteenFinanceSupport.requireCompany(companyId);
        if (statisticsDate == null) {
            throw new ServiceException("统计日期不能为空");
        }
        Long resolvedCanteenId = ValueFormats.requireId(canteenId, "餐厅ID");
        CanteenFinanceSupport.checkOptionalId(mealPeriodId, "餐次ID");
        CanteenDailyStatistics snapshot = txService.findExisting(resolvedCompanyId, resolvedCanteenId,
                statisticsDate, mealPeriodId);
        return snapshot == null ? null : toVO(snapshot);
    }

    // ------------------------------------------------------------ 生成 / 批量生成

    @Override
    public CanteenDailyStatisticsVO generate(CanteenDailyStatisticsGenerateRequest request) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = CanteenFinanceSupport.requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        Long canteenId = ValueFormats.requireId(request.getCanteenId(), "餐厅ID");
        LocalDate statisticsDate = request.getStatisticsDate() == null
                ? LocalDate.now() : request.getStatisticsDate();
        Long mealPeriodId = CanteenFinanceSupport.optionalId(request.getMealPeriodId(), "餐次ID");
        String reason = CanteenFinanceSupport.reasonOrDefault(request.getReason(),
                CanteenFinanceConstants.DEFAULT_STATISTICS_GENERATE_REASON);
        validateCanteen(companyId, canteenId);
        if (mealPeriodId != null) {
            validateMealPeriod(companyId, canteenId, mealPeriodId);
        }
        CanteenDailyStatistics snapshot = computeSnapshot(companyId, canteenId, statisticsDate, mealPeriodId);
        return toVO(txService.saveOrRefresh(snapshot, reason, operator));
    }

    @Override
    public List<CanteenDailyStatisticsVO> generateAll(CanteenDailyStatisticsGenerateRequest request) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = CanteenFinanceSupport.requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        LocalDate statisticsDate = request.getStatisticsDate() == null
                ? LocalDate.now() : request.getStatisticsDate();
        Long canteenId = CanteenFinanceSupport.optionalId(request.getCanteenId(), "餐厅ID");
        Long mealPeriodId = CanteenFinanceSupport.optionalId(request.getMealPeriodId(), "餐次ID");
        if (mealPeriodId != null && canteenId == null) {
            throw new ServiceException("批量生成统计快照指定餐次时必须指定餐厅");
        }
        String reason = CanteenFinanceSupport.reasonOrDefault(request.getReason(),
                CanteenFinanceConstants.DEFAULT_STATISTICS_GENERATE_REASON);
        List<Long> targetCanteenIds = new ArrayList<>();
        if (canteenId != null) {
            validateCanteen(companyId, canteenId);
            targetCanteenIds.add(canteenId);
        } else {
            List<Canteen> canteens = canteenMapper.selectList(Wrappers.<Canteen>lambdaQuery()
                    .eq(Canteen::getCompanyId, companyId)
                    .orderByAsc(Canteen::getId));
            if (canteens != null) {
                for (Canteen canteen : canteens) {
                    if (canteen != null && canteen.getId() != null) {
                        targetCanteenIds.add(canteen.getId());
                    }
                }
            }
        }
        List<CanteenDailyStatisticsVO> results = new ArrayList<>();
        for (Long targetCanteenId : targetCanteenIds) {
            if (mealPeriodId != null) {
                validateMealPeriod(companyId, targetCanteenId, mealPeriodId);
                results.add(saveSnapshot(companyId, targetCanteenId, statisticsDate, mealPeriodId,
                        reason, operator));
                continue;
            }
            // 全天汇总（meal_period_id = NULL）
            results.add(saveSnapshot(companyId, targetCanteenId, statisticsDate, null, reason, operator));
            List<CanteenMealPeriod> periods = mealPeriodMapper.selectList(
                    Wrappers.<CanteenMealPeriod>lambdaQuery()
                            .eq(CanteenMealPeriod::getCompanyId, companyId)
                            .eq(CanteenMealPeriod::getCanteenId, targetCanteenId)
                            .orderByAsc(CanteenMealPeriod::getSortOrder)
                            .orderByAsc(CanteenMealPeriod::getId));
            if (periods != null) {
                for (CanteenMealPeriod period : periods) {
                    if (period == null || period.getId() == null) {
                        continue;
                    }
                    results.add(saveSnapshot(companyId, targetCanteenId, statisticsDate, period.getId(),
                            reason, operator));
                }
            }
        }
        return results;
    }

    private CanteenDailyStatisticsVO saveSnapshot(Long companyId, Long canteenId, LocalDate statisticsDate,
                                                  Long mealPeriodId, String reason, OperatorContext operator) {
        CanteenDailyStatistics snapshot = computeSnapshot(companyId, canteenId, statisticsDate, mealPeriodId);
        return toVO(txService.saveOrRefresh(snapshot, reason, operator));
    }

    // ------------------------------------------------------------ 统计口径

    private CanteenDailyStatistics computeSnapshot(Long companyId, Long canteenId, LocalDate statisticsDate,
                                                   Long mealPeriodId) {
        CanteenDailyStatistics snapshot = new CanteenDailyStatistics();
        snapshot.setCompanyId(companyId);
        snapshot.setCanteenId(canteenId);
        snapshot.setStatisticsDate(statisticsDate);
        snapshot.setMealPeriodId(mealPeriodId);

        // 符合就餐资格人数：当日在有效期内且状态为 ACTIVE 的资格去重员工数（餐厅/餐次为空表示通用）
        var eligibilityWrapper = Wrappers.<CanteenEmployeeEligibility>lambdaQuery()
                .eq(CanteenEmployeeEligibility::getCompanyId, companyId)
                .eq(CanteenEmployeeEligibility::getEligibilityStatus,
                        CanteenBaseConstants.ELIGIBILITY_STATUS_ACTIVE)
                .le(CanteenEmployeeEligibility::getValidFrom, statisticsDate)
                .and(w -> w.isNull(CanteenEmployeeEligibility::getValidTo)
                        .or().ge(CanteenEmployeeEligibility::getValidTo, statisticsDate))
                .and(w -> w.isNull(CanteenEmployeeEligibility::getCanteenId)
                        .or().eq(CanteenEmployeeEligibility::getCanteenId, canteenId));
        if (mealPeriodId != null) {
            eligibilityWrapper
                    .and(w -> w.isNull(CanteenEmployeeEligibility::getMealPeriodId)
                            .or().eq(CanteenEmployeeEligibility::getMealPeriodId, mealPeriodId));
        }
        List<CanteenEmployeeEligibility> eligibilities = eligibilityMapper.selectList(eligibilityWrapper);
        Set<Long> eligibleEmployees = new LinkedHashSet<>();
        if (eligibilities != null) {
            for (CanteenEmployeeEligibility eligibility : eligibilities) {
                if (eligibility != null && eligibility.getEmployeeId() != null) {
                    eligibleEmployees.add(eligibility.getEmployeeId());
                }
            }
        }
        snapshot.setEligibleCount(toNonNegativeInt(eligibleEmployees.size()));

        // 当日就餐记录：NORMAL（排除 REVERSED/VOID），按餐次可选过滤，时间范围 [当日 00:00, 次日 00:00)
        LocalDateTime dayStart = statisticsDate.atStartOfDay();
        LocalDateTime dayEnd = statisticsDate.plusDays(1).atStartOfDay();
        List<CanteenMealRecord> records = mealRecordMapper.selectList(
                Wrappers.<CanteenMealRecord>lambdaQuery()
                        .eq(CanteenMealRecord::getCompanyId, companyId)
                        .eq(CanteenMealRecord::getCanteenId, canteenId)
                        .ge(CanteenMealRecord::getMealAt, dayStart)
                        .lt(CanteenMealRecord::getMealAt, dayEnd)
                        .eq(mealPeriodId != null, CanteenMealRecord::getMealPeriodId, mealPeriodId)
                        .notIn(CanteenMealRecord::getRecordStatus,
                                List.of(CanteenMealConstants.RECORD_STATUS_REVERSED,
                                        CanteenMealConstants.RECORD_STATUS_VOID)));
        Set<String> diners = new LinkedHashSet<>();
        Set<String> currencies = new LinkedHashSet<>();
        BigDecimal mealQuantity = BigDecimal.ZERO;
        BigDecimal grossAmount = BigDecimal.ZERO;
        BigDecimal subsidyAmount = BigDecimal.ZERO;
        BigDecimal payableAmount = BigDecimal.ZERO;
        if (records != null) {
            for (CanteenMealRecord record : records) {
                if (record == null) {
                    continue;
                }
                if (record.getQuantity() != null) {
                    mealQuantity = mealQuantity.add(record.getQuantity());
                }
                if (record.getGrossAmount() != null) {
                    grossAmount = grossAmount.add(record.getGrossAmount());
                }
                if (record.getSubsidyAmount() != null) {
                    subsidyAmount = subsidyAmount.add(record.getSubsidyAmount());
                }
                if (record.getPayableAmount() != null) {
                    payableAmount = payableAmount.add(record.getPayableAmount());
                }
                String dinerKey = dinerKey(record);
                if (dinerKey != null) {
                    diners.add(dinerKey);
                }
                String currency = CanteenFinanceSupport.upperOrNull(record.getCurrencyCode());
                if (currency != null) {
                    currencies.add(currency);
                }
            }
        }
        snapshot.setActualDinerCount(toNonNegativeInt(diners.size()));
        snapshot.setMealQuantity(mealQuantity.setScale(CanteenFinanceConstants.QUANTITY_SCALE,
                RoundingMode.HALF_UP));
        snapshot.setGrossAmount(grossAmount.setScale(CanteenFinanceConstants.AMOUNT_SCALE,
                RoundingMode.HALF_UP));
        snapshot.setSubsidyAmount(subsidyAmount.setScale(CanteenFinanceConstants.AMOUNT_SCALE,
                RoundingMode.HALF_UP));
        snapshot.setPayableAmount(payableAmount.setScale(CanteenFinanceConstants.AMOUNT_SCALE,
                RoundingMode.HALF_UP));
        snapshot.setCurrencyCode(currencies.size() == 1 ? currencies.iterator().next() : null);
        snapshot.setGeneratedAt(LocalDateTime.now());
        return snapshot;
    }

    /** 就餐人去重键：employee_id 优先，其次姓名、外部流水号、记录ID 兜底。 */
    private static String dinerKey(CanteenMealRecord record) {
        if (record.getEmployeeId() != null) {
            return "E:" + record.getEmployeeId();
        }
        String name = CanteenFinanceSupport.trimToNull(record.getEmployeeName());
        if (name != null) {
            return "N:" + name;
        }
        String externalNo = CanteenFinanceSupport.trimToNull(record.getExternalRecordNo());
        if (externalNo != null) {
            return "X:" + externalNo;
        }
        if (record.getId() != null) {
            return "R:" + record.getId();
        }
        return null;
    }

    private static int toNonNegativeInt(long value) {
        if (value <= 0L) {
            return 0;
        }
        return (int) Math.min(value, Integer.MAX_VALUE);
    }

    // ------------------------------------------------------------ 内部：校验与映射

    private CanteenDailyStatistics requireAccessible(Long companyId, Long snapshotId) {
        CanteenDailyStatistics snapshot = snapshotMapper.selectById(snapshotId);
        if (snapshot == null || !companyId.equals(snapshot.getCompanyId())) {
            throw new ServiceException("餐厅营业日统计快照不存在或无权访问");
        }
        return snapshot;
    }

    private void validateCanteen(Long companyId, Long canteenId) {
        Canteen canteen = canteenMapper.selectById(canteenId);
        if (canteen == null || !companyId.equals(canteen.getCompanyId())) {
            throw new ServiceException("餐厅不存在或无权访问");
        }
    }

    private void validateMealPeriod(Long companyId, Long canteenId, Long mealPeriodId) {
        CanteenMealPeriod period = mealPeriodMapper.selectById(mealPeriodId);
        if (period == null || !companyId.equals(period.getCompanyId())) {
            throw new ServiceException("餐次不存在或无权访问");
        }
        if (!canteenId.equals(period.getCanteenId())) {
            throw new ServiceException("餐次不属于所选餐厅");
        }
    }

    private CanteenDailyStatisticsVO toVO(CanteenDailyStatistics snapshot) {
        CanteenDailyStatisticsVO vo = new CanteenDailyStatisticsVO();
        vo.setId(ValueFormats.id(snapshot.getId()));
        vo.setCompanyId(ValueFormats.id(snapshot.getCompanyId()));
        vo.setCanteenId(ValueFormats.id(snapshot.getCanteenId()));
        vo.setStatisticsDate(CanteenFinanceSupport.date(snapshot.getStatisticsDate()));
        vo.setMealPeriodId(ValueFormats.id(snapshot.getMealPeriodId()));
        vo.setEligibleCount(snapshot.getEligibleCount());
        vo.setActualDinerCount(snapshot.getActualDinerCount());
        vo.setMealQuantity(ValueFormats.decimal(snapshot.getMealQuantity()));
        vo.setGrossAmount(ValueFormats.decimal(snapshot.getGrossAmount()));
        vo.setSubsidyAmount(ValueFormats.decimal(snapshot.getSubsidyAmount()));
        vo.setPayableAmount(ValueFormats.decimal(snapshot.getPayableAmount()));
        vo.setCurrencyCode(snapshot.getCurrencyCode());
        vo.setGeneratedAt(ValueFormats.dateTime(snapshot.getGeneratedAt()));
        vo.setCreatedAt(ValueFormats.dateTime(snapshot.getCreatedAt()));
        return vo;
    }
}
