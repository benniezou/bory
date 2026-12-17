package com.bory.gad.vehicle.archive.service.impl;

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
import com.bory.gad.vehicle.archive.constants.VehicleCheckConstants;
import com.bory.gad.vehicle.archive.domain.VehicleCheckRecord;
import com.bory.gad.vehicle.archive.dto.VehicleCheckCreateRequest;
import com.bory.gad.vehicle.archive.dto.VehicleCheckQuery;
import com.bory.gad.vehicle.archive.mapper.VehicleCheckRecordMapper;
import com.bory.gad.vehicle.archive.service.IVehicleCheckService;
import com.bory.gad.vehicle.archive.vo.VehicleCheckRecordVO;
import com.bory.gad.vehicle.domain.Vehicle;
import com.bory.gad.vehicle.mapper.VehicleMapper;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.stream.Collectors;

/**
 * 车辆日常安全检查记录编排（gad_vehicle_check_record）。
 *
 * <p>检查编号按 GAD_VEHICLE_CHECK 规则生成；记录仅创建与一次复核确认（confirmed_by 为空时可确认）。
 */
@Service
public class VehicleCheckServiceImpl implements IVehicleCheckService {

    private static final String BIZ = VehicleCheckTxService.BIZ;

    private final VehicleCheckTxService txService;

    private final VehicleCheckRecordMapper checkMapper;

    private final VehicleMapper vehicleMapper;

    private final IdempotencyGuard idempotencyGuard;

    private final CompanyScopeResolver companyScopeResolver;

    private final BusinessNumberGenerator numberGenerator;

    public VehicleCheckServiceImpl(VehicleCheckTxService txService, VehicleCheckRecordMapper checkMapper,
                                   VehicleMapper vehicleMapper, IdempotencyGuard idempotencyGuard,
                                   CompanyScopeResolver companyScopeResolver,
                                   BusinessNumberGenerator numberGenerator) {
        this.txService = txService;
        this.checkMapper = checkMapper;
        this.vehicleMapper = vehicleMapper;
        this.idempotencyGuard = idempotencyGuard;
        this.companyScopeResolver = companyScopeResolver;
        this.numberGenerator = numberGenerator;
    }

    // ------------------------------------------------------------ 查询

    @Override
    public IPage<VehicleCheckRecordVO> page(VehicleCheckQuery query) {
        if (query == null) {
            throw new ServiceException("查询条件不能为空");
        }
        Long companyId = requireCompany(query.getCompanyId());
        long pageNum = query.getPageNum() <= 0L ? 1L : query.getPageNum();
        long pageSize = query.getPageSize() <= 0L ? 10L : Math.min(query.getPageSize(), 200L);
        Page<VehicleCheckRecord> page = new Page<>(pageNum, pageSize);
        var wrapper = Wrappers.<VehicleCheckRecord>lambdaQuery()
                .eq(VehicleCheckRecord::getCompanyId, companyId)
                .eq(query.getSiteId() != null, VehicleCheckRecord::getSiteId, query.getSiteId())
                .eq(query.getVehicleId() != null, VehicleCheckRecord::getVehicleId, query.getVehicleId())
                .eq(StringUtils.hasText(query.getCheckType()), VehicleCheckRecord::getCheckType,
                        upperOrNull(query.getCheckType()))
                .eq(StringUtils.hasText(query.getCheckResult()), VehicleCheckRecord::getCheckResult,
                        upperOrNull(query.getCheckResult()))
                .eq(query.getCheckerId() != null, VehicleCheckRecord::getCheckerId, query.getCheckerId())
                .ge(query.getDateFrom() != null, VehicleCheckRecord::getCheckAt, query.getDateFrom())
                .le(query.getDateTo() != null, VehicleCheckRecord::getCheckAt, query.getDateTo())
                .orderByDesc(VehicleCheckRecord::getCheckAt)
                .orderByDesc(VehicleCheckRecord::getId);
        if (StringUtils.hasText(query.getKeyword())) {
            String kw = query.getKeyword().trim();
            wrapper.and(w -> w.like(VehicleCheckRecord::getCheckNo, kw).or()
                    .like(VehicleCheckRecord::getCheckerName, kw));
        }
        IPage<VehicleCheckRecord> source = checkMapper.selectPage(page, wrapper);
        Page<VehicleCheckRecordVO> result = new Page<>(source.getCurrent(), source.getSize(), source.getTotal());
        result.setRecords(source.getRecords().stream().map(this::toVO).collect(Collectors.toList()));
        return result;
    }

    @Override
    public VehicleCheckRecordVO detail(Long companyId, Long id) {
        Long company = requireCompany(companyId);
        return toVO(requireCheck(company, id));
    }

    // ------------------------------------------------------------ 登记

    @Override
    public String create(VehicleCheckCreateRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = upsertFingerprint(companyId, request);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        VehicleCheckRecord record = new VehicleCheckRecord();
        record.setCompanyId(companyId);
        record.setSiteId(ValueFormats.requireId(request.getSiteId(), "站点ID"));
        record.setVehicleId(ValueFormats.requireId(request.getVehicleId(), "车辆ID"));
        record.setCheckType(normalizeCheckType(request.getCheckType()));
        if (request.getCheckAt() == null) {
            throw new ServiceException("检查时间不能为空");
        }
        record.setCheckAt(request.getCheckAt());
        record.setCheckerId(ValueFormats.requireId(request.getCheckerId(), "检查人ID"));
        record.setCheckerName(ValueFormats.requireText(request.getCheckerName(), "检查人姓名", 128));
        if (request.getMileageReading() != null
                && request.getMileageReading().compareTo(BigDecimal.ZERO) < 0) {
            throw new ServiceException("检查时里程不能为负数");
        }
        record.setMileageReading(request.getMileageReading());
        if (request.getOperatingHours() != null
                && request.getOperatingHours().compareTo(BigDecimal.ZERO) < 0) {
            throw new ServiceException("检查时运行小时不能为负数");
        }
        record.setOperatingHours(request.getOperatingHours());
        record.setCheckResult(normalizeCheckResult(request.getCheckResult()));
        int defectCount = request.getDefectCount() == null ? 0 : request.getDefectCount();
        if (defectCount < 0) {
            throw new ServiceException("异常项数量不能为负数");
        }
        record.setDefectCount(defectCount);
        int restricted = request.getVehicleRestricted() == null
                ? VehicleCheckConstants.RESTRICTED_NO : request.getVehicleRestricted();
        if (restricted != VehicleCheckConstants.RESTRICTED_NO
                && restricted != VehicleCheckConstants.RESTRICTED_YES) {
            throw new ServiceException("是否限制继续使用只能为 0 或 1");
        }
        record.setVehicleRestricted(restricted);
        record.setRemark(ValueFormats.trimToNull(request.getRemark(), 2000, "备注"));
        requireVehicle(companyId, record.getVehicleId());
        record.setCheckNo(numberGenerator.next(VehicleCheckConstants.NUMBER_BIZ, null));
        return String.valueOf(txService.create(record, operator, key, fingerprint));
    }

    // ------------------------------------------------------------ 状态动作

    @Override
    public void confirm(Long companyIdRaw, Long id, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(companyIdRaw);
        Long checkId = ValueFormats.requireId(id, "车辆检查记录ID");
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, VehicleCheckConstants.ACTION_CONFIRM,
                str(companyId), str(checkId)));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        VehicleCheckRecord current = requireCheck(companyId, checkId);
        if (current.getConfirmedBy() != null) {
            throw new ServiceException("车辆检查记录已复核，不能重复确认");
        }
        txService.confirm(companyId, checkId, operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 内部方法

    private VehicleCheckRecord requireCheck(Long companyId, Long id) {
        Long checkId = ValueFormats.requireId(id, "车辆检查记录ID");
        VehicleCheckRecord record = txService.selectInCompany(companyId, checkId);
        if (record == null) {
            throw new ServiceException("车辆检查记录不存在或无权访问");
        }
        return record;
    }

    private void requireVehicle(Long companyId, Long vehicleId) {
        Vehicle vehicle = vehicleMapper.selectById(vehicleId);
        if (vehicle == null || !companyId.equals(vehicle.getCompanyId()) || isDeleted(vehicle)) {
            throw new ServiceException("车辆不存在或不属于当前公司");
        }
    }

    private static boolean isDeleted(Vehicle vehicle) {
        return StringUtils.hasText(vehicle.getDelFlag()) && !"0".equals(vehicle.getDelFlag());
    }

    private String upsertFingerprint(Long companyId, VehicleCheckCreateRequest request) {
        return RequestFingerprint.of(Arrays.asList(BIZ, VehicleCheckConstants.ACTION_CREATE, str(companyId),
                str(request.getSiteId()), str(request.getVehicleId()), trim(request.getCheckType()),
                str(request.getCheckAt()), str(request.getCheckerId()), trim(request.getCheckerName()),
                str(request.getMileageReading()), str(request.getOperatingHours()),
                trim(request.getCheckResult()), str(request.getDefectCount()),
                str(request.getVehicleRestricted()), trim(request.getRemark())));
    }

    private static String normalizeCheckType(String value) {
        if (!StringUtils.hasText(value)) {
            throw new ServiceException("检查类型不能为空");
        }
        String normalized = value.trim().toUpperCase();
        if (!VehicleCheckConstants.CHECK_TYPES.contains(normalized)) {
            throw new ServiceException("检查类型不正确，仅支持 PRE_USE/DAILY/PERIODIC/RETURN/OTHER");
        }
        return normalized;
    }

    private static String normalizeCheckResult(String value) {
        if (!StringUtils.hasText(value)) {
            throw new ServiceException("检查结果不能为空");
        }
        String normalized = value.trim().toUpperCase();
        if (!VehicleCheckConstants.CHECK_RESULTS.contains(normalized)) {
            throw new ServiceException("检查结果不正确，仅支持 PASS/FAIL/CONDITIONAL");
        }
        return normalized;
    }

    private VehicleCheckRecordVO toVO(VehicleCheckRecord record) {
        VehicleCheckRecordVO vo = new VehicleCheckRecordVO();
        vo.setId(ValueFormats.id(record.getId()));
        vo.setCompanyId(ValueFormats.id(record.getCompanyId()));
        vo.setSiteId(ValueFormats.id(record.getSiteId()));
        vo.setVehicleId(ValueFormats.id(record.getVehicleId()));
        vo.setCheckNo(record.getCheckNo());
        vo.setCheckType(record.getCheckType());
        vo.setCheckAt(ValueFormats.dateTime(record.getCheckAt()));
        vo.setCheckerId(ValueFormats.id(record.getCheckerId()));
        vo.setCheckerName(record.getCheckerName());
        vo.setMileageReading(ValueFormats.decimal(record.getMileageReading()));
        vo.setOperatingHours(ValueFormats.decimal(record.getOperatingHours()));
        vo.setCheckResult(record.getCheckResult());
        vo.setDefectCount(record.getDefectCount());
        vo.setVehicleRestricted(record.getVehicleRestricted());
        vo.setRemark(record.getRemark());
        vo.setConfirmedBy(ValueFormats.id(record.getConfirmedBy()));
        vo.setConfirmedAt(ValueFormats.dateTime(record.getConfirmedAt()));
        vo.setCreatedAt(ValueFormats.dateTime(record.getCreatedAt()));
        return vo;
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
