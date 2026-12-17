package com.bory.gad.vehicle.archive.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.common.support.RequestFingerprint;
import com.bory.gad.common.support.ValueFormats;
import com.bory.gad.vehicle.archive.constants.VehicleDriverConstants;
import com.bory.gad.vehicle.archive.domain.VehicleDriver;
import com.bory.gad.vehicle.archive.dto.VehicleDriverQuery;
import com.bory.gad.vehicle.archive.dto.VehicleDriverUpsertRequest;
import com.bory.gad.vehicle.archive.mapper.VehicleDriverMapper;
import com.bory.gad.vehicle.archive.service.IVehicleDriverService;
import com.bory.gad.vehicle.archive.vo.VehicleDriverVO;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.stream.Collectors;

/**
 * 车辆驾驶员及操作人员档案编排（gad_vehicle_driver）。
 *
 * <p>状态流转：ACTIVE ⇄ SUSPENDED，ACTIVE/SUSPENDED → INACTIVE（终态）；INACTIVE 不可修改。
 * 同公司员工仅允许一份驾驶员档案。
 */
@Service
public class VehicleDriverServiceImpl implements IVehicleDriverService {

    private static final String BIZ = VehicleDriverTxService.BIZ;

    private final VehicleDriverTxService txService;

    private final VehicleDriverMapper driverMapper;

    private final IdempotencyGuard idempotencyGuard;

    private final CompanyScopeResolver companyScopeResolver;

    public VehicleDriverServiceImpl(VehicleDriverTxService txService, VehicleDriverMapper driverMapper,
                                    IdempotencyGuard idempotencyGuard, CompanyScopeResolver companyScopeResolver) {
        this.txService = txService;
        this.driverMapper = driverMapper;
        this.idempotencyGuard = idempotencyGuard;
        this.companyScopeResolver = companyScopeResolver;
    }

    // ------------------------------------------------------------ 查询

    @Override
    public IPage<VehicleDriverVO> page(VehicleDriverQuery query) {
        if (query == null) {
            throw new ServiceException("查询条件不能为空");
        }
        Long companyId = requireCompany(query.getCompanyId());
        long pageNum = query.getPageNum() <= 0L ? 1L : query.getPageNum();
        long pageSize = query.getPageSize() <= 0L ? 10L : Math.min(query.getPageSize(), 200L);
        Page<VehicleDriver> page = new Page<>(pageNum, pageSize);
        var wrapper = Wrappers.<VehicleDriver>lambdaQuery()
                .eq(VehicleDriver::getCompanyId, companyId)
                .eq(query.getSiteId() != null, VehicleDriver::getSiteId, query.getSiteId())
                .eq(StringUtils.hasText(query.getDriverType()), VehicleDriver::getDriverType,
                        upperOrNull(query.getDriverType()))
                .eq(StringUtils.hasText(query.getDriverStatus()), VehicleDriver::getDriverStatus,
                        upperOrNull(query.getDriverStatus()))
                .eq(StringUtils.hasText(query.getQualificationStatus()), VehicleDriver::getQualificationStatus,
                        upperOrNull(query.getQualificationStatus()))
                .orderByDesc(VehicleDriver::getCreatedAt)
                .orderByDesc(VehicleDriver::getId);
        if (StringUtils.hasText(query.getKeyword())) {
            String kw = query.getKeyword().trim();
            wrapper.and(w -> w.like(VehicleDriver::getEmployeeName, kw).or()
                    .like(VehicleDriver::getEmployeeNo, kw).or()
                    .like(VehicleDriver::getMobile, kw));
        }
        IPage<VehicleDriver> source = driverMapper.selectPage(page, wrapper);
        Page<VehicleDriverVO> result = new Page<>(source.getCurrent(), source.getSize(), source.getTotal());
        result.setRecords(source.getRecords().stream().map(this::toVO).collect(Collectors.toList()));
        return result;
    }

    @Override
    public VehicleDriverVO detail(Long companyId, Long id) {
        Long company = requireCompany(companyId);
        return toVO(requireDriver(company, id));
    }

    // ------------------------------------------------------------ 维护

    @Override
    public String create(VehicleDriverUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = upsertFingerprint(VehicleDriverConstants.ACTION_CREATE, companyId, null, request);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        VehicleDriver driver = new VehicleDriver();
        driver.setCompanyId(companyId);
        applyFields(driver, request, null, null);
        requireEmployeeUnique(companyId, driver.getEmployeeId(), null);
        driver.setDriverStatus(VehicleDriverConstants.STATUS_ACTIVE);
        return String.valueOf(txService.create(driver, operator, key, fingerprint));
    }

    @Override
    public void update(VehicleDriverUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        if (request.getId() == null) {
            throw new ServiceException("缺少驾驶员档案ID");
        }
        String fingerprint = upsertFingerprint(VehicleDriverConstants.ACTION_UPDATE, companyId,
                request.getId(), request);
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        VehicleDriver current = requireDriver(companyId, request.getId());
        if (VehicleDriverConstants.STATUS_INACTIVE.equals(current.getDriverStatus())) {
            throw new ServiceException("已停用的驾驶员档案不可修改，当前状态：INACTIVE");
        }
        VehicleDriver patch = new VehicleDriver();
        patch.setId(current.getId());
        applyFields(patch, request, current.getEmployeeId(), current.getQualificationStatus());
        requireEmployeeUnique(companyId, patch.getEmployeeId(), current.getId());
        patch.setUpdatedAt(LocalDateTime.now());
        txService.updateActiveOrSuspended(companyId, current, patch, operator, key, fingerprint);
    }

    private void applyFields(VehicleDriver target, VehicleDriverUpsertRequest request,
                             Long fallbackEmployeeId, String fallbackQualificationStatus) {
        target.setSiteId(ValueFormats.requireId(request.getSiteId(), "站点ID"));
        Long employeeId = request.getEmployeeId() != null ? request.getEmployeeId() : fallbackEmployeeId;
        target.setEmployeeId(ValueFormats.requireId(employeeId, "员工ID"));
        target.setEmployeeName(ValueFormats.requireText(request.getEmployeeName(), "员工姓名", 128));
        target.setEmployeeNo(ValueFormats.trimToNull(request.getEmployeeNo(), 64, "员工工号"));
        target.setDepartmentId(request.getDepartmentId());
        target.setDriverType(normalizeDriverType(request.getDriverType()));
        target.setMobile(ValueFormats.trimToNull(request.getMobile(), 64, "联系电话"));
        target.setQualificationStatus(normalizeQualificationStatus(
                request.getQualificationStatus(), fallbackQualificationStatus));
        LocalDate from = request.getEffectiveFrom();
        LocalDate to = request.getEffectiveTo();
        if (from != null && to != null && from.isAfter(to)) {
            throw new ServiceException("生效开始日期不能晚于结束日期");
        }
        target.setEffectiveFrom(from);
        target.setEffectiveTo(to);
        target.setRemark(ValueFormats.trimToNull(request.getRemark(), 1000, "备注"));
    }

    // ------------------------------------------------------------ 状态动作

    @Override
    public void changeStatus(Long companyIdRaw, Long id, String targetStatus, String reason, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(companyIdRaw);
        Long driverId = ValueFormats.requireId(id, "驾驶员档案ID");
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        String target = normalizeDriverStatus(targetStatus);
        String reasonText = ValueFormats.trimToNull(reason, 1000, "状态变更原因");
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, VehicleDriverConstants.ACTION_STATUS,
                str(companyId), str(driverId), target, trim(reasonText)));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        VehicleDriver current = requireDriver(companyId, driverId);
        String fromStatus = current.getDriverStatus();
        if (VehicleDriverConstants.STATUS_INACTIVE.equals(fromStatus)) {
            throw new ServiceException("驾驶员档案已停用，状态不可再变更");
        }
        if (target.equals(fromStatus)) {
            throw new ServiceException("驾驶员状态不能从 " + fromStatus + " 变更为 " + target);
        }
        boolean allowed = (VehicleDriverConstants.STATUS_ACTIVE.equals(fromStatus)
                && (VehicleDriverConstants.STATUS_SUSPENDED.equals(target)
                || VehicleDriverConstants.STATUS_INACTIVE.equals(target)))
                || (VehicleDriverConstants.STATUS_SUSPENDED.equals(fromStatus)
                && (VehicleDriverConstants.STATUS_ACTIVE.equals(target)
                || VehicleDriverConstants.STATUS_INACTIVE.equals(target)));
        if (!allowed) {
            throw new ServiceException("驾驶员状态不允许从 " + fromStatus + " 变更为 " + target);
        }
        VehicleDriver patch = new VehicleDriver();
        patch.setDriverStatus(target);
        patch.setUpdatedAt(LocalDateTime.now());
        txService.transition(companyId, driverId, fromStatus, patch, actionForStatus(target),
                reasonText, operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 内部方法

    private VehicleDriver requireDriver(Long companyId, Long id) {
        Long driverId = ValueFormats.requireId(id, "驾驶员档案ID");
        VehicleDriver driver = txService.selectInCompany(companyId, driverId);
        if (driver == null) {
            throw new ServiceException("驾驶员档案不存在或无权访问");
        }
        return driver;
    }

    private void requireEmployeeUnique(Long companyId, Long employeeId, Long excludeId) {
        Long count = driverMapper.selectCount(Wrappers.<VehicleDriver>lambdaQuery()
                .eq(VehicleDriver::getCompanyId, companyId)
                .eq(VehicleDriver::getEmployeeId, employeeId)
                .ne(excludeId != null, VehicleDriver::getId, excludeId));
        if (count != null && count > 0L) {
            throw new ServiceException("该员工已存在驾驶员档案");
        }
    }

    private String upsertFingerprint(String action, Long companyId, Long id, VehicleDriverUpsertRequest request) {
        return RequestFingerprint.of(Arrays.asList(BIZ, action, str(companyId), str(id),
                str(request.getSiteId()), str(request.getEmployeeId()), trim(request.getEmployeeName()),
                trim(request.getEmployeeNo()), str(request.getDepartmentId()), trim(request.getDriverType()),
                trim(request.getMobile()), trim(request.getQualificationStatus()),
                str(request.getEffectiveFrom()), str(request.getEffectiveTo()), trim(request.getRemark())));
    }

    private static String normalizeDriverType(String value) {
        if (!StringUtils.hasText(value)) {
            throw new ServiceException("驾驶员类型不能为空");
        }
        String normalized = value.trim().toUpperCase();
        if (!VehicleDriverConstants.DRIVER_TYPES.contains(normalized)) {
            throw new ServiceException("驾驶员类型不正确，仅支持 DRIVER/FORKLIFT_OPERATOR/BOTH");
        }
        return normalized;
    }

    private static String normalizeDriverStatus(String value) {
        if (!StringUtils.hasText(value)) {
            throw new ServiceException("目标状态不能为空");
        }
        String normalized = value.trim().toUpperCase();
        if (!VehicleDriverConstants.DRIVER_STATUSES.contains(normalized)) {
            throw new ServiceException("驾驶员状态不正确，仅支持 ACTIVE/SUSPENDED/INACTIVE");
        }
        return normalized;
    }

    private static String normalizeQualificationStatus(String value, String fallback) {
        if (!StringUtils.hasText(value)) {
            return fallback == null ? VehicleDriverConstants.QUALIFICATION_PENDING : fallback;
        }
        String normalized = value.trim().toUpperCase();
        if (!VehicleDriverConstants.QUALIFICATION_STATUSES.contains(normalized)) {
            throw new ServiceException("资格状态不正确，仅支持 PENDING/QUALIFIED/EXPIRED/UNQUALIFIED");
        }
        return normalized;
    }

    private static String actionForStatus(String targetStatus) {
        if (VehicleDriverConstants.STATUS_ACTIVE.equals(targetStatus)) {
            return VehicleDriverConstants.ACTION_ACTIVATE;
        }
        if (VehicleDriverConstants.STATUS_SUSPENDED.equals(targetStatus)) {
            return VehicleDriverConstants.ACTION_SUSPEND;
        }
        return VehicleDriverConstants.ACTION_DEACTIVATE;
    }

    private VehicleDriverVO toVO(VehicleDriver driver) {
        VehicleDriverVO vo = new VehicleDriverVO();
        vo.setId(ValueFormats.id(driver.getId()));
        vo.setCompanyId(ValueFormats.id(driver.getCompanyId()));
        vo.setSiteId(ValueFormats.id(driver.getSiteId()));
        vo.setEmployeeId(ValueFormats.id(driver.getEmployeeId()));
        vo.setEmployeeName(driver.getEmployeeName());
        vo.setEmployeeNo(driver.getEmployeeNo());
        vo.setDepartmentId(ValueFormats.id(driver.getDepartmentId()));
        vo.setDriverType(driver.getDriverType());
        vo.setMobile(driver.getMobile());
        vo.setDriverStatus(driver.getDriverStatus());
        vo.setQualificationStatus(driver.getQualificationStatus());
        vo.setEffectiveFrom(driver.getEffectiveFrom() == null ? null : driver.getEffectiveFrom().toString());
        vo.setEffectiveTo(driver.getEffectiveTo() == null ? null : driver.getEffectiveTo().toString());
        vo.setRemark(driver.getRemark());
        vo.setCreatedBy(ValueFormats.id(driver.getCreatedBy()));
        vo.setCreatedAt(ValueFormats.dateTime(driver.getCreatedAt()));
        vo.setUpdatedAt(ValueFormats.dateTime(driver.getUpdatedAt()));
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
