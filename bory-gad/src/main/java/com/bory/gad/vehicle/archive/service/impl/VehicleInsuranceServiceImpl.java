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
import com.bory.gad.vehicle.archive.constants.VehicleInsuranceConstants;
import com.bory.gad.vehicle.archive.domain.VehicleInsurance;
import com.bory.gad.vehicle.archive.dto.VehicleInsuranceQuery;
import com.bory.gad.vehicle.archive.dto.VehicleInsuranceUpsertRequest;
import com.bory.gad.vehicle.archive.mapper.VehicleInsuranceMapper;
import com.bory.gad.vehicle.archive.service.IVehicleInsuranceService;
import com.bory.gad.vehicle.archive.vo.VehicleInsuranceVO;
import com.bory.gad.vehicle.domain.Vehicle;
import com.bory.gad.vehicle.mapper.VehicleMapper;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * 车辆保险记录编排（gad_vehicle_insurance）。
 *
 * <p>状态流转：ACTIVE → CANCELLED（终态）；仅 ACTIVE 可修改与取消；同公司保单号唯一。
 */
@Service
public class VehicleInsuranceServiceImpl implements IVehicleInsuranceService {

    private static final String BIZ = VehicleInsuranceTxService.BIZ;

    private final VehicleInsuranceTxService txService;

    private final VehicleInsuranceMapper insuranceMapper;

    private final VehicleMapper vehicleMapper;

    private final IdempotencyGuard idempotencyGuard;

    private final CompanyScopeResolver companyScopeResolver;

    public VehicleInsuranceServiceImpl(VehicleInsuranceTxService txService, VehicleInsuranceMapper insuranceMapper,
                                       VehicleMapper vehicleMapper, IdempotencyGuard idempotencyGuard,
                                       CompanyScopeResolver companyScopeResolver) {
        this.txService = txService;
        this.insuranceMapper = insuranceMapper;
        this.vehicleMapper = vehicleMapper;
        this.idempotencyGuard = idempotencyGuard;
        this.companyScopeResolver = companyScopeResolver;
    }

    // ------------------------------------------------------------ 查询

    @Override
    public IPage<VehicleInsuranceVO> page(VehicleInsuranceQuery query) {
        if (query == null) {
            throw new ServiceException("查询条件不能为空");
        }
        Long companyId = requireCompany(query.getCompanyId());
        long pageNum = query.getPageNum() <= 0L ? 1L : query.getPageNum();
        long pageSize = query.getPageSize() <= 0L ? 10L : Math.min(query.getPageSize(), 200L);
        Page<VehicleInsurance> page = new Page<>(pageNum, pageSize);
        var wrapper = Wrappers.<VehicleInsurance>lambdaQuery()
                .eq(VehicleInsurance::getCompanyId, companyId)
                .eq(query.getVehicleId() != null, VehicleInsurance::getVehicleId, query.getVehicleId())
                .eq(StringUtils.hasText(query.getInsuranceType()), VehicleInsurance::getInsuranceType,
                        upperOrNull(query.getInsuranceType()))
                .eq(StringUtils.hasText(query.getInsuranceStatus()), VehicleInsurance::getInsuranceStatus,
                        upperOrNull(query.getInsuranceStatus()))
                .orderByDesc(VehicleInsurance::getCreatedAt)
                .orderByDesc(VehicleInsurance::getId);
        if (StringUtils.hasText(query.getKeyword())) {
            String kw = query.getKeyword().trim();
            wrapper.and(w -> w.like(VehicleInsurance::getPolicyNo, kw).or()
                    .like(VehicleInsurance::getInsuranceCompany, kw));
        }
        IPage<VehicleInsurance> source = insuranceMapper.selectPage(page, wrapper);
        Page<VehicleInsuranceVO> result = new Page<>(source.getCurrent(), source.getSize(), source.getTotal());
        result.setRecords(source.getRecords().stream().map(this::toVO).collect(Collectors.toList()));
        return result;
    }

    @Override
    public VehicleInsuranceVO detail(Long companyId, Long id) {
        Long company = requireCompany(companyId);
        return toVO(requireInsurance(company, id));
    }

    // ------------------------------------------------------------ 维护

    @Override
    public String create(VehicleInsuranceUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = upsertFingerprint(VehicleInsuranceConstants.ACTION_CREATE, companyId, null, request);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        VehicleInsurance insurance = new VehicleInsurance();
        insurance.setCompanyId(companyId);
        applyFields(insurance, request, null);
        requireVehicle(companyId, insurance.getVehicleId());
        requirePolicyNoUnique(companyId, insurance.getPolicyNo(), null);
        insurance.setInsuranceStatus(VehicleInsuranceConstants.STATUS_ACTIVE);
        return String.valueOf(txService.create(insurance, operator, key, fingerprint));
    }

    @Override
    public void update(VehicleInsuranceUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        if (request.getId() == null) {
            throw new ServiceException("缺少车辆保险ID");
        }
        String fingerprint = upsertFingerprint(VehicleInsuranceConstants.ACTION_UPDATE, companyId,
                request.getId(), request);
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        VehicleInsurance current = requireInsurance(companyId, request.getId());
        if (!VehicleInsuranceConstants.STATUS_ACTIVE.equals(current.getInsuranceStatus())) {
            throw new ServiceException("仅生效状态的车辆保险可修改，当前状态：" + current.getInsuranceStatus());
        }
        if (request.getVehicleId() != null && !Objects.equals(request.getVehicleId(), current.getVehicleId())) {
            throw new ServiceException("保险所属车辆不允许修改");
        }
        VehicleInsurance patch = new VehicleInsurance();
        patch.setId(current.getId());
        applyFields(patch, request, current.getVehicleId());
        requirePolicyNoUnique(companyId, patch.getPolicyNo(), current.getId());
        patch.setUpdatedAt(LocalDateTime.now());
        txService.updateActive(companyId, current, patch, operator, key, fingerprint);
    }

    private void applyFields(VehicleInsurance target, VehicleInsuranceUpsertRequest request, Long fallbackVehicleId) {
        Long vehicleId = request.getVehicleId() != null ? request.getVehicleId() : fallbackVehicleId;
        target.setVehicleId(ValueFormats.requireId(vehicleId, "车辆ID"));
        target.setInsuranceType(normalizeInsuranceType(request.getInsuranceType()));
        target.setInsuranceCompany(ValueFormats.requireText(request.getInsuranceCompany(), "保险公司", 128));
        target.setPolicyNo(ValueFormats.requireText(request.getPolicyNo(), "保单号", 128));
        if (request.getInsuredAmount() != null
                && request.getInsuredAmount().compareTo(BigDecimal.ZERO) < 0) {
            throw new ServiceException("保险金额不能为负数");
        }
        target.setInsuredAmount(request.getInsuredAmount());
        if (request.getPremiumAmount() != null
                && request.getPremiumAmount().compareTo(BigDecimal.ZERO) < 0) {
            throw new ServiceException("保费不能为负数");
        }
        target.setPremiumAmount(request.getPremiumAmount());
        target.setCurrencyCode(ValueFormats.trimToNull(request.getCurrencyCode(), 8, "币种编码"));
        LocalDate effectiveFrom = request.getEffectiveFrom();
        if (effectiveFrom == null) {
            throw new ServiceException("保险开始日期不能为空");
        }
        LocalDate effectiveTo = request.getEffectiveTo();
        if (effectiveTo == null) {
            throw new ServiceException("保险结束日期不能为空");
        }
        if (effectiveTo.isBefore(effectiveFrom)) {
            throw new ServiceException("保险结束日期不能早于开始日期");
        }
        target.setEffectiveFrom(effectiveFrom);
        target.setEffectiveTo(effectiveTo);
        target.setFileRelationId(request.getFileRelationId());
        target.setRemark(ValueFormats.trimToNull(request.getRemark(), 1000, "备注"));
    }

    // ------------------------------------------------------------ 状态动作

    @Override
    public void cancel(Long companyIdRaw, Long id, String reason, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(companyIdRaw);
        Long insuranceId = ValueFormats.requireId(id, "车辆保险ID");
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        String reasonText = ValueFormats.trimToNull(reason, 1000, "取消原因");
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, VehicleInsuranceConstants.ACTION_CANCEL,
                str(companyId), str(insuranceId), trim(reasonText)));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        VehicleInsurance current = requireInsurance(companyId, insuranceId);
        if (!VehicleInsuranceConstants.STATUS_ACTIVE.equals(current.getInsuranceStatus())) {
            throw new ServiceException("仅生效状态的车辆保险可取消，当前状态：" + current.getInsuranceStatus());
        }
        VehicleInsurance patch = new VehicleInsurance();
        patch.setInsuranceStatus(VehicleInsuranceConstants.STATUS_CANCELLED);
        patch.setUpdatedAt(LocalDateTime.now());
        txService.transition(companyId, insuranceId, VehicleInsuranceConstants.STATUS_ACTIVE, patch,
                VehicleInsuranceConstants.ACTION_CANCEL, reasonText, operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 内部方法

    private VehicleInsurance requireInsurance(Long companyId, Long id) {
        Long insuranceId = ValueFormats.requireId(id, "车辆保险ID");
        VehicleInsurance insurance = txService.selectInCompany(companyId, insuranceId);
        if (insurance == null) {
            throw new ServiceException("车辆保险不存在或无权访问");
        }
        return insurance;
    }

    private void requirePolicyNoUnique(Long companyId, String policyNo, Long excludeId) {
        Long count = insuranceMapper.selectCount(Wrappers.<VehicleInsurance>lambdaQuery()
                .eq(VehicleInsurance::getCompanyId, companyId)
                .eq(VehicleInsurance::getPolicyNo, policyNo)
                .ne(excludeId != null, VehicleInsurance::getId, excludeId));
        if (count != null && count > 0L) {
            throw new ServiceException("保单号已存在");
        }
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

    private String upsertFingerprint(String action, Long companyId, Long id, VehicleInsuranceUpsertRequest request) {
        return RequestFingerprint.of(Arrays.asList(BIZ, action, str(companyId), str(id),
                str(request.getVehicleId()), trim(request.getInsuranceType()), trim(request.getInsuranceCompany()),
                trim(request.getPolicyNo()), str(request.getInsuredAmount()), str(request.getPremiumAmount()),
                trim(request.getCurrencyCode()), str(request.getEffectiveFrom()), str(request.getEffectiveTo()),
                str(request.getFileRelationId()), trim(request.getRemark())));
    }

    private static String normalizeInsuranceType(String value) {
        if (!StringUtils.hasText(value)) {
            throw new ServiceException("保险类型不能为空");
        }
        String normalized = value.trim().toUpperCase();
        if (!VehicleInsuranceConstants.INSURANCE_TYPES.contains(normalized)) {
            throw new ServiceException("保险类型不正确，仅支持 COMPULSORY/COMMERCIAL/THIRD_PARTY/OTHER");
        }
        return normalized;
    }

    private VehicleInsuranceVO toVO(VehicleInsurance insurance) {
        VehicleInsuranceVO vo = new VehicleInsuranceVO();
        vo.setId(ValueFormats.id(insurance.getId()));
        vo.setCompanyId(ValueFormats.id(insurance.getCompanyId()));
        vo.setVehicleId(ValueFormats.id(insurance.getVehicleId()));
        vo.setInsuranceType(insurance.getInsuranceType());
        vo.setInsuranceCompany(insurance.getInsuranceCompany());
        vo.setPolicyNo(insurance.getPolicyNo());
        vo.setInsuredAmount(ValueFormats.decimal(insurance.getInsuredAmount()));
        vo.setPremiumAmount(ValueFormats.decimal(insurance.getPremiumAmount()));
        vo.setCurrencyCode(insurance.getCurrencyCode());
        vo.setEffectiveFrom(insurance.getEffectiveFrom() == null ? null : insurance.getEffectiveFrom().toString());
        vo.setEffectiveTo(insurance.getEffectiveTo() == null ? null : insurance.getEffectiveTo().toString());
        vo.setInsuranceStatus(insurance.getInsuranceStatus());
        vo.setFileRelationId(ValueFormats.id(insurance.getFileRelationId()));
        vo.setRemark(insurance.getRemark());
        vo.setCreatedBy(ValueFormats.id(insurance.getCreatedBy()));
        vo.setCreatedAt(ValueFormats.dateTime(insurance.getCreatedAt()));
        vo.setUpdatedAt(ValueFormats.dateTime(insurance.getUpdatedAt()));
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
