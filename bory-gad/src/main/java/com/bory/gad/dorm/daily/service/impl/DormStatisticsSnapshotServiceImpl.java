package com.bory.gad.dorm.daily.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.common.support.ValueFormats;
import com.bory.gad.dorm.base.constants.DormBaseConstants;
import com.bory.gad.dorm.base.domain.DormBed;
import com.bory.gad.dorm.base.domain.DormBuilding;
import com.bory.gad.dorm.base.domain.DormRoom;
import com.bory.gad.dorm.base.mapper.DormBedMapper;
import com.bory.gad.dorm.base.mapper.DormBuildingMapper;
import com.bory.gad.dorm.base.mapper.DormRoomMapper;
import com.bory.gad.dorm.daily.constants.DormDailyConstants;
import com.bory.gad.dorm.daily.domain.DormException;
import com.bory.gad.dorm.daily.domain.DormStatisticsSnapshot;
import com.bory.gad.dorm.daily.dto.DormStatisticsSnapshotGenerateRequest;
import com.bory.gad.dorm.daily.dto.DormStatisticsSnapshotQuery;
import com.bory.gad.dorm.daily.mapper.DormExceptionMapper;
import com.bory.gad.dorm.daily.mapper.DormStatisticsSnapshotMapper;
import com.bory.gad.dorm.daily.service.IDormStatisticsSnapshotService;
import com.bory.gad.dorm.daily.vo.DormStatisticsSnapshotVO;
import com.bory.gad.dorm.fee.constants.DormFeeConstants;
import com.bory.gad.dorm.fee.domain.DormBill;
import com.bory.gad.dorm.fee.mapper.DormBillMapper;
import com.bory.gad.dorm.residence.constants.DormResidenceConstants;
import com.bory.gad.dorm.residence.domain.DormAllocation;
import com.bory.gad.dorm.residence.mapper.DormAllocationMapper;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * 宿舍统计快照编排：基于 6A–6D 既有实体只读汇总，按 (company_id, snapshot_date, building_id) upsert。
 *
 * <p>口径：房间数=同公司（可选楼栋）全部房间（含所有状态）；床位按状态分别计数，
 * bed_maintenance 仅统计 MAINTENANCE（SUSPENDED 仅计入 bed_total）；
 * employee_count=CHECKED_IN 分配去重员工数；occupancy_rate=bed_occupied/bed_total（保留4位）；
 * monthly_fee_amount/outstanding_amount=当月非 VOID 账单合计；
 * exception_count=发生时间落在 snapshot_date 当日 [00:00, 次日 00:00) 的业务异常数。
 */
@Service
public class DormStatisticsSnapshotServiceImpl implements IDormStatisticsSnapshotService {

    private static final DateTimeFormatter BILLING_PERIOD = DateTimeFormatter.ofPattern("yyyy-MM");

    private final DormStatisticsSnapshotTxService txService;

    private final DormStatisticsSnapshotMapper snapshotMapper;

    private final DormBuildingMapper buildingMapper;

    private final DormRoomMapper roomMapper;

    private final DormBedMapper bedMapper;

    private final DormAllocationMapper allocationMapper;

    private final DormBillMapper billMapper;

    private final DormExceptionMapper exceptionMapper;

    private final CompanyScopeResolver companyScopeResolver;

    public DormStatisticsSnapshotServiceImpl(DormStatisticsSnapshotTxService txService,
                                             DormStatisticsSnapshotMapper snapshotMapper,
                                             DormBuildingMapper buildingMapper,
                                             DormRoomMapper roomMapper,
                                             DormBedMapper bedMapper,
                                             DormAllocationMapper allocationMapper,
                                             DormBillMapper billMapper,
                                             DormExceptionMapper exceptionMapper,
                                             CompanyScopeResolver companyScopeResolver) {
        this.txService = txService;
        this.snapshotMapper = snapshotMapper;
        this.buildingMapper = buildingMapper;
        this.roomMapper = roomMapper;
        this.bedMapper = bedMapper;
        this.allocationMapper = allocationMapper;
        this.billMapper = billMapper;
        this.exceptionMapper = exceptionMapper;
        this.companyScopeResolver = companyScopeResolver;
    }

    @Override
    public IPage<DormStatisticsSnapshotVO> page(DormStatisticsSnapshotQuery query) {
        if (query == null) {
            throw new ServiceException("查询条件不能为空");
        }
        Long companyId = DormDailySupport.requireCompany(query.getCompanyId());
        long pageNum = DormDailySupport.pageNum(query.getPageNum());
        long pageSize = DormDailySupport.pageSize(query.getPageSize());
        Page<DormStatisticsSnapshot> page = new Page<>(pageNum, pageSize);
        var wrapper = Wrappers.<DormStatisticsSnapshot>lambdaQuery()
                .eq(DormStatisticsSnapshot::getCompanyId, companyId)
                .eq(query.getSnapshotDate() != null, DormStatisticsSnapshot::getSnapshotDate,
                        query.getSnapshotDate())
                .eq(query.getBuildingId() != null, DormStatisticsSnapshot::getBuildingId,
                        query.getBuildingId())
                .orderByDesc(DormStatisticsSnapshot::getSnapshotDate)
                .orderByDesc(DormStatisticsSnapshot::getId);
        IPage<DormStatisticsSnapshot> source = snapshotMapper.selectPage(page, wrapper);
        if (source == null) {
            return new Page<>(pageNum, pageSize, 0);
        }
        Page<DormStatisticsSnapshotVO> result = new Page<>(source.getCurrent(), source.getSize(),
                source.getTotal());
        List<DormStatisticsSnapshot> records = source.getRecords() == null ? List.of() : source.getRecords();
        result.setRecords(records.stream().map(this::toVO).collect(Collectors.toList()));
        return result;
    }

    @Override
    public DormStatisticsSnapshotVO detail(Long companyId, Long id) {
        Long resolvedCompanyId = DormDailySupport.requireCompany(companyId);
        Long snapshotId = ValueFormats.requireId(id, "统计快照ID");
        return toVO(requireAccessible(resolvedCompanyId, snapshotId));
    }

    @Override
    public DormStatisticsSnapshotVO byDate(Long companyId, LocalDate snapshotDate, Long buildingId) {
        Long resolvedCompanyId = DormDailySupport.requireCompany(companyId);
        if (snapshotDate == null) {
            throw new ServiceException("快照日期不能为空");
        }
        DormDailySupport.checkOptionalId(buildingId, "楼栋ID");
        DormStatisticsSnapshot snapshot = txService.findExisting(resolvedCompanyId, snapshotDate, buildingId);
        return snapshot == null ? null : toVO(snapshot);
    }

    @Override
    public DormStatisticsSnapshotVO generate(DormStatisticsSnapshotGenerateRequest request) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = DormDailySupport.requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        LocalDate snapshotDate = request.getSnapshotDate() == null ? LocalDate.now() : request.getSnapshotDate();
        Long buildingId = request.getBuildingId();
        DormDailySupport.checkOptionalId(buildingId, "楼栋ID");
        if (buildingId != null) {
            validateBuilding(companyId, buildingId);
        }
        String reason = DormDailySupport.reasonOrDefault(request.getReason(),
                DormDailyConstants.DEFAULT_SNAPSHOT_GENERATE_REASON);
        DormStatisticsSnapshot snapshot = computeSnapshot(companyId, snapshotDate, buildingId);
        DormStatisticsSnapshot saved = txService.saveOrRefresh(snapshot, reason, operator);
        return toVO(saved);
    }

    @Override
    public List<DormStatisticsSnapshotVO> generateAll(DormStatisticsSnapshotGenerateRequest request) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        if (request.getBuildingId() != null) {
            throw new ServiceException("批量生成统计快照不接受指定楼栋，请使用单条生成接口");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = DormDailySupport.requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        LocalDate snapshotDate = request.getSnapshotDate() == null ? LocalDate.now() : request.getSnapshotDate();
        String reason = DormDailySupport.reasonOrDefault(request.getReason(),
                DormDailyConstants.DEFAULT_SNAPSHOT_GENERATE_REASON);
        List<DormStatisticsSnapshotVO> results = new ArrayList<>();
        DormStatisticsSnapshot summary = computeSnapshot(companyId, snapshotDate, null);
        results.add(toVO(txService.saveOrRefresh(summary, reason, operator)));
        List<DormBuilding> buildings = buildingMapper.selectList(Wrappers.<DormBuilding>lambdaQuery()
                .eq(DormBuilding::getCompanyId, companyId)
                .orderByAsc(DormBuilding::getId));
        if (buildings != null) {
            for (DormBuilding building : buildings) {
                DormStatisticsSnapshot row = computeSnapshot(companyId, snapshotDate, building.getId());
                results.add(toVO(txService.saveOrRefresh(row, reason, operator)));
            }
        }
        return results;
    }

    // ------------------------------------------------------------ 统计口径

    private DormStatisticsSnapshot computeSnapshot(Long companyId, LocalDate snapshotDate, Long buildingId) {
        DormStatisticsSnapshot snapshot = new DormStatisticsSnapshot();
        snapshot.setCompanyId(companyId);
        snapshot.setSnapshotDate(snapshotDate);
        snapshot.setBuildingId(buildingId);

        // 房间总数：同公司（可选楼栋）全部房间，不按状态过滤
        Long roomCount = roomMapper.selectCount(Wrappers.<DormRoom>lambdaQuery()
                .eq(DormRoom::getCompanyId, companyId)
                .eq(buildingId != null, DormRoom::getBuildingId, buildingId));
        snapshot.setRoomTotal(roomCount == null ? 0 : toNonNegativeInt(roomCount));

        // 床位统计：bed_total 为全部床位；bed_maintenance 仅统计 MAINTENANCE（SUSPENDED 不计入）
        List<DormBed> beds = bedMapper.selectList(Wrappers.<DormBed>lambdaQuery()
                .eq(DormBed::getCompanyId, companyId)
                .eq(buildingId != null, DormBed::getBuildingId, buildingId));
        int bedTotal = 0;
        int bedOccupied = 0;
        int bedReserved = 0;
        int bedAvailable = 0;
        int bedMaintenance = 0;
        if (beds != null) {
            for (DormBed bed : beds) {
                bedTotal++;
                String status = bed.getStatus();
                if (DormBaseConstants.BED_STATUS_OCCUPIED.equals(status)) {
                    bedOccupied++;
                } else if (DormBaseConstants.BED_STATUS_RESERVED.equals(status)) {
                    bedReserved++;
                } else if (DormBaseConstants.BED_STATUS_AVAILABLE.equals(status)) {
                    bedAvailable++;
                } else if (DormBaseConstants.BED_STATUS_MAINTENANCE.equals(status)) {
                    bedMaintenance++;
                }
            }
        }
        snapshot.setBedTotal(bedTotal);
        snapshot.setBedOccupied(bedOccupied);
        snapshot.setBedReserved(bedReserved);
        snapshot.setBedAvailable(bedAvailable);
        snapshot.setBedMaintenance(bedMaintenance);

        // 在住员工数：CHECKED_IN 分配的去重 employee_id
        List<DormAllocation> allocations = allocationMapper.selectList(
                Wrappers.<DormAllocation>lambdaQuery()
                        .eq(DormAllocation::getCompanyId, companyId)
                        .eq(DormAllocation::getStatus, DormResidenceConstants.ALLOCATION_STATUS_CHECKED_IN)
                        .eq(buildingId != null, DormAllocation::getBuildingId, buildingId));
        long employees = allocations == null ? 0L : allocations.stream()
                .map(DormAllocation::getEmployeeId)
                .filter(Objects::nonNull)
                .distinct()
                .count();
        snapshot.setEmployeeCount((int) Math.min(employees, Integer.MAX_VALUE));

        // 入住率：bed_occupied / bed_total，范围 0–1，保留 4 位 HALF_UP；床位为 0 时取 0.0000
        BigDecimal occupancyRate;
        if (bedTotal <= 0) {
            occupancyRate = BigDecimal.ZERO.setScale(DormDailyConstants.OCCUPANCY_RATE_SCALE,
                    RoundingMode.HALF_UP);
        } else {
            occupancyRate = BigDecimal.valueOf(bedOccupied)
                    .divide(BigDecimal.valueOf(bedTotal), DormDailyConstants.OCCUPANCY_RATE_SCALE,
                            RoundingMode.HALF_UP);
            BigDecimal one = BigDecimal.ONE.setScale(DormDailyConstants.OCCUPANCY_RATE_SCALE,
                    RoundingMode.HALF_UP);
            if (occupancyRate.compareTo(one) > 0) {
                occupancyRate = one;
            }
            if (occupancyRate.signum() < 0) {
                occupancyRate = BigDecimal.ZERO.setScale(DormDailyConstants.OCCUPANCY_RATE_SCALE,
                        RoundingMode.HALF_UP);
            }
        }
        snapshot.setOccupancyRate(occupancyRate);

        // 当月账单金额：billing_period = yyyy-MM，排除 VOID，合计 total_amount / outstanding_amount
        String billingPeriod = snapshotDate.format(BILLING_PERIOD);
        List<DormBill> bills = billMapper.selectList(Wrappers.<DormBill>lambdaQuery()
                .eq(DormBill::getCompanyId, companyId)
                .eq(DormBill::getBillingPeriod, billingPeriod)
                .ne(DormBill::getBillStatus, DormFeeConstants.BILL_STATUS_VOID)
                .eq(buildingId != null, DormBill::getBuildingId, buildingId));
        BigDecimal monthlyFee = BigDecimal.ZERO;
        BigDecimal outstanding = BigDecimal.ZERO;
        if (bills != null) {
            for (DormBill bill : bills) {
                if (bill.getTotalAmount() != null) {
                    monthlyFee = monthlyFee.add(bill.getTotalAmount());
                }
                if (bill.getOutstandingAmount() != null) {
                    outstanding = outstanding.add(bill.getOutstandingAmount());
                }
            }
        }
        snapshot.setMonthlyFeeAmount(normalizeMoney(monthlyFee));
        snapshot.setOutstandingAmount(normalizeMoney(outstanding));

        // 当日业务异常数：occurred_at ∈ [snapshotDate 00:00, 次日 00:00)
        LocalDateTime dayStart = snapshotDate.atStartOfDay();
        LocalDateTime dayEnd = snapshotDate.plusDays(1).atStartOfDay();
        Long exceptionCount = exceptionMapper.selectCount(Wrappers.<DormException>lambdaQuery()
                .eq(DormException::getCompanyId, companyId)
                .eq(buildingId != null, DormException::getBuildingId, buildingId)
                .ge(DormException::getOccurredAt, dayStart)
                .lt(DormException::getOccurredAt, dayEnd));
        snapshot.setExceptionCount(exceptionCount == null ? 0 : toNonNegativeInt(exceptionCount));

        snapshot.setGeneratedAt(LocalDateTime.now());
        return snapshot;
    }

    // ------------------------------------------------------------ 内部

    private static int toNonNegativeInt(Long value) {
        if (value == null || value <= 0L) {
            return 0;
        }
        return (int) Math.min(value, Integer.MAX_VALUE);
    }

    private static BigDecimal normalizeMoney(BigDecimal value) {
        BigDecimal safe = value == null || value.signum() < 0 ? BigDecimal.ZERO : value;
        return safe.setScale(DormDailyConstants.MONEY_SCALE, RoundingMode.HALF_UP);
    }

    private DormStatisticsSnapshot requireAccessible(Long companyId, Long snapshotId) {
        DormStatisticsSnapshot snapshot = snapshotMapper.selectById(snapshotId);
        if (snapshot == null || !companyId.equals(snapshot.getCompanyId())) {
            throw new ServiceException("宿舍统计快照不存在或无权访问");
        }
        return snapshot;
    }

    private void validateBuilding(Long companyId, Long buildingId) {
        DormBuilding building = buildingMapper.selectById(buildingId);
        if (building == null || !companyId.equals(building.getCompanyId())) {
            throw new ServiceException("楼栋不存在或无权访问");
        }
    }

    private DormStatisticsSnapshotVO toVO(DormStatisticsSnapshot snapshot) {
        DormStatisticsSnapshotVO vo = new DormStatisticsSnapshotVO();
        vo.setId(ValueFormats.id(snapshot.getId()));
        vo.setCompanyId(ValueFormats.id(snapshot.getCompanyId()));
        vo.setSnapshotDate(DormDailySupport.date(snapshot.getSnapshotDate()));
        vo.setBuildingId(ValueFormats.id(snapshot.getBuildingId()));
        vo.setRoomTotal(snapshot.getRoomTotal());
        vo.setBedTotal(snapshot.getBedTotal());
        vo.setBedOccupied(snapshot.getBedOccupied());
        vo.setBedReserved(snapshot.getBedReserved());
        vo.setBedAvailable(snapshot.getBedAvailable());
        vo.setBedMaintenance(snapshot.getBedMaintenance());
        vo.setEmployeeCount(snapshot.getEmployeeCount());
        vo.setOccupancyRate(ValueFormats.decimal(snapshot.getOccupancyRate()));
        vo.setMonthlyFeeAmount(ValueFormats.decimal(snapshot.getMonthlyFeeAmount()));
        vo.setOutstandingAmount(ValueFormats.decimal(snapshot.getOutstandingAmount()));
        vo.setExceptionCount(snapshot.getExceptionCount());
        vo.setGeneratedAt(ValueFormats.dateTime(snapshot.getGeneratedAt()));
        vo.setCreatedAt(ValueFormats.dateTime(snapshot.getCreatedAt()));
        return vo;
    }
}
