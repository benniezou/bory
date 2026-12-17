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
import com.bory.gad.vehicle.archive.constants.VehicleInspectionConstants;
import com.bory.gad.vehicle.archive.domain.VehicleInspection;
import com.bory.gad.vehicle.archive.dto.VehicleInspectionCreateRequest;
import com.bory.gad.vehicle.archive.dto.VehicleInspectionQuery;
import com.bory.gad.vehicle.archive.mapper.VehicleInspectionMapper;
import com.bory.gad.vehicle.archive.service.IVehicleInspectionService;
import com.bory.gad.vehicle.archive.vo.VehicleInspectionVO;
import com.bory.gad.vehicle.domain.Vehicle;
import com.bory.gad.vehicle.mapper.VehicleMapper;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.stream.Collectors;

/**
 * 车辆年检及定期检验记录编排（gad_vehicle_inspection）。
 *
 * <p>仅支持登记与整改完成：FAIL 强制 PENDING 且必须填写问题描述；PASS 强制 NOT_REQUIRED；
 * CONDITIONAL 允许 NOT_REQUIRED/PENDING；仅 PENDING 可整改为 COMPLETED。
 */
@Service
public class VehicleInspectionServiceImpl implements IVehicleInspectionService {

    private static final String BIZ = VehicleInspectionTxService.BIZ;

    private final VehicleInspectionTxService txService;

    private final VehicleInspectionMapper inspectionMapper;

    private final VehicleMapper vehicleMapper;

    private final IdempotencyGuard idempotencyGuard;

    private final CompanyScopeResolver companyScopeResolver;

    public VehicleInspectionServiceImpl(VehicleInspectionTxService txService,
                                        VehicleInspectionMapper inspectionMapper,
                                        VehicleMapper vehicleMapper, IdempotencyGuard idempotencyGuard,
                                        CompanyScopeResolver companyScopeResolver) {
        this.txService = txService;
        this.inspectionMapper = inspectionMapper;
        this.vehicleMapper = vehicleMapper;
        this.idempotencyGuard = idempotencyGuard;
        this.companyScopeResolver = companyScopeResolver;
    }

    // ------------------------------------------------------------ 查询

    @Override
    public IPage<VehicleInspectionVO> page(VehicleInspectionQuery query) {
        if (query == null) {
            throw new ServiceException("查询条件不能为空");
        }
        Long companyId = requireCompany(query.getCompanyId());
        long pageNum = query.getPageNum() <= 0L ? 1L : query.getPageNum();
        long pageSize = query.getPageSize() <= 0L ? 10L : Math.min(query.getPageSize(), 200L);
        Page<VehicleInspection> page = new Page<>(pageNum, pageSize);
        var wrapper = Wrappers.<VehicleInspection>lambdaQuery()
                .eq(VehicleInspection::getCompanyId, companyId)
                .eq(query.getSiteId() != null, VehicleInspection::getSiteId, query.getSiteId())
                .eq(query.getVehicleId() != null, VehicleInspection::getVehicleId, query.getVehicleId())
                .eq(StringUtils.hasText(query.getInspectionType()), VehicleInspection::getInspectionType,
                        upperOrNull(query.getInspectionType()))
                .eq(StringUtils.hasText(query.getInspectionResult()), VehicleInspection::getInspectionResult,
                        upperOrNull(query.getInspectionResult()))
                .eq(StringUtils.hasText(query.getRectificationStatus()),
                        VehicleInspection::getRectificationStatus, upperOrNull(query.getRectificationStatus()))
                .orderByDesc(VehicleInspection::getInspectionDate)
                .orderByDesc(VehicleInspection::getId);
        if (StringUtils.hasText(query.getKeyword())) {
            String kw = query.getKeyword().trim();
            wrapper.like(VehicleInspection::getInspectionOrg, kw);
        }
        IPage<VehicleInspection> source = inspectionMapper.selectPage(page, wrapper);
        Page<VehicleInspectionVO> result = new Page<>(source.getCurrent(), source.getSize(), source.getTotal());
        result.setRecords(source.getRecords().stream().map(this::toVO).collect(Collectors.toList()));
        return result;
    }

    @Override
    public VehicleInspectionVO detail(Long companyId, Long id) {
        Long company = requireCompany(companyId);
        return toVO(requireInspection(company, id));
    }

    // ------------------------------------------------------------ 登记

    @Override
    public String create(VehicleInspectionCreateRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = upsertFingerprint(VehicleInspectionConstants.ACTION_CREATE, companyId, request);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        VehicleInspection inspection = new VehicleInspection();
        inspection.setCompanyId(companyId);
        inspection.setSiteId(ValueFormats.requireId(request.getSiteId(), "站点ID"));
        inspection.setVehicleId(ValueFormats.requireId(request.getVehicleId(), "车辆ID"));
        inspection.setInspectionType(normalizeInspectionType(request.getInspectionType()));
        LocalDate inspectionDate = request.getInspectionDate();
        if (inspectionDate == null) {
            throw new ServiceException("检验日期不能为空");
        }
        LocalDate nextDate = request.getNextInspectionDate();
        if (nextDate != null && !nextDate.isAfter(inspectionDate)) {
            throw new ServiceException("下次检验日期必须晚于检验日期");
        }
        inspection.setInspectionDate(inspectionDate);
        inspection.setNextInspectionDate(nextDate);
        inspection.setInspectionOrg(ValueFormats.trimToNull(request.getInspectionOrg(), 128, "检验机构"));
        String result = normalizeInspectionResult(request.getInspectionResult());
        inspection.setInspectionResult(result);
        if (request.getInspectionFee() != null
                && request.getInspectionFee().compareTo(BigDecimal.ZERO) < 0) {
            throw new ServiceException("检验费用不能为负数");
        }
        inspection.setInspectionFee(request.getInspectionFee());
        inspection.setCurrencyCode(ValueFormats.trimToNull(request.getCurrencyCode(), 8, "币种编码"));
        String defectDescription = ValueFormats.trimToNull(request.getDefectDescription(), 2000, "问题描述");
        inspection.setDefectDescription(defectDescription);
        inspection.setRectificationStatus(resolveRectificationStatus(
                result, defectDescription, request.getRectificationStatus()));
        inspection.setFileRelationId(request.getFileRelationId());
        inspection.setOperatorId(operator.getOperatorId());
        requireVehicle(companyId, inspection.getVehicleId());
        return String.valueOf(txService.create(inspection, operator, key, fingerprint));
    }

    private static String resolveRectificationStatus(String result, String defectDescription, String rawStatus) {
        String requested = null;
        if (StringUtils.hasText(rawStatus)) {
            requested = rawStatus.trim().toUpperCase();
            if (!VehicleInspectionConstants.RECTIFICATION_STATUSES.contains(requested)) {
                throw new ServiceException("整改状态不正确，仅支持 NOT_REQUIRED/PENDING/COMPLETED");
            }
        }
        if (VehicleInspectionConstants.RESULT_FAIL.equals(result)) {
            if (defectDescription == null) {
                throw new ServiceException("检验不合格时必须填写问题描述");
            }
            if (requested != null && !VehicleInspectionConstants.RECTIFICATION_PENDING.equals(requested)) {
                throw new ServiceException("检验不合格时整改状态必须为待整改 PENDING");
            }
            return VehicleInspectionConstants.RECTIFICATION_PENDING;
        }
        if (VehicleInspectionConstants.RESULT_PASS.equals(result)) {
            return VehicleInspectionConstants.RECTIFICATION_NOT_REQUIRED;
        }
        if (requested == null) {
            return VehicleInspectionConstants.RECTIFICATION_NOT_REQUIRED;
        }
        if (VehicleInspectionConstants.RECTIFICATION_COMPLETED.equals(requested)) {
            throw new ServiceException("检验结果为 CONDITIONAL 时整改状态只能为 NOT_REQUIRED 或 PENDING");
        }
        return requested;
    }

    // ------------------------------------------------------------ 状态动作

    @Override
    public void rectify(Long companyIdRaw, Long id, String remark, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(companyIdRaw);
        Long inspectionId = ValueFormats.requireId(id, "车辆年检记录ID");
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        String remarkText = ValueFormats.trimToNull(remark, 1000, "整改说明");
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, VehicleInspectionConstants.ACTION_RECTIFY,
                str(companyId), str(inspectionId), trim(remarkText)));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        VehicleInspection current = requireInspection(companyId, inspectionId);
        if (!VehicleInspectionConstants.RECTIFICATION_PENDING.equals(current.getRectificationStatus())) {
            throw new ServiceException("仅待整改状态的车辆年检记录可完成整改，当前状态："
                    + current.getRectificationStatus());
        }
        txService.rectify(companyId, inspectionId, remarkText, operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 内部方法

    private VehicleInspection requireInspection(Long companyId, Long id) {
        Long inspectionId = ValueFormats.requireId(id, "车辆年检记录ID");
        VehicleInspection inspection = txService.selectInCompany(companyId, inspectionId);
        if (inspection == null) {
            throw new ServiceException("车辆年检记录不存在或无权访问");
        }
        return inspection;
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

    private String upsertFingerprint(String action, Long companyId, VehicleInspectionCreateRequest request) {
        return RequestFingerprint.of(Arrays.asList(BIZ, action, str(companyId),
                str(request.getSiteId()), str(request.getVehicleId()), trim(request.getInspectionType()),
                str(request.getInspectionDate()), str(request.getNextInspectionDate()),
                trim(request.getInspectionOrg()), trim(request.getInspectionResult()),
                str(request.getInspectionFee()), trim(request.getCurrencyCode()),
                trim(request.getDefectDescription()), trim(request.getRectificationStatus()),
                str(request.getFileRelationId())));
    }

    private static String normalizeInspectionType(String value) {
        if (!StringUtils.hasText(value)) {
            throw new ServiceException("检验类型不能为空");
        }
        String normalized = value.trim().toUpperCase();
        if (!VehicleInspectionConstants.INSPECTION_TYPES.contains(normalized)) {
            throw new ServiceException("检验类型不正确，仅支持 ANNUAL/SAFETY/EMISSION/SPECIAL/OTHER");
        }
        return normalized;
    }

    private static String normalizeInspectionResult(String value) {
        if (!StringUtils.hasText(value)) {
            throw new ServiceException("检验结果不能为空");
        }
        String normalized = value.trim().toUpperCase();
        if (!VehicleInspectionConstants.INSPECTION_RESULTS.contains(normalized)) {
            throw new ServiceException("检验结果不正确，仅支持 PASS/FAIL/CONDITIONAL");
        }
        return normalized;
    }

    private VehicleInspectionVO toVO(VehicleInspection inspection) {
        VehicleInspectionVO vo = new VehicleInspectionVO();
        vo.setId(ValueFormats.id(inspection.getId()));
        vo.setCompanyId(ValueFormats.id(inspection.getCompanyId()));
        vo.setSiteId(ValueFormats.id(inspection.getSiteId()));
        vo.setVehicleId(ValueFormats.id(inspection.getVehicleId()));
        vo.setInspectionType(inspection.getInspectionType());
        vo.setInspectionDate(inspection.getInspectionDate() == null
                ? null : inspection.getInspectionDate().toString());
        vo.setNextInspectionDate(inspection.getNextInspectionDate() == null
                ? null : inspection.getNextInspectionDate().toString());
        vo.setInspectionOrg(inspection.getInspectionOrg());
        vo.setInspectionResult(inspection.getInspectionResult());
        vo.setInspectionFee(ValueFormats.decimal(inspection.getInspectionFee()));
        vo.setCurrencyCode(inspection.getCurrencyCode());
        vo.setDefectDescription(inspection.getDefectDescription());
        vo.setRectificationStatus(inspection.getRectificationStatus());
        vo.setFileRelationId(ValueFormats.id(inspection.getFileRelationId()));
        vo.setOperatorId(ValueFormats.id(inspection.getOperatorId()));
        vo.setCreatedAt(ValueFormats.dateTime(inspection.getCreatedAt()));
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
