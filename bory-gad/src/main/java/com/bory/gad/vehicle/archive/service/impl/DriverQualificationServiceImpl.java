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
import com.bory.gad.vehicle.archive.constants.DriverQualificationConstants;
import com.bory.gad.vehicle.archive.domain.DriverQualification;
import com.bory.gad.vehicle.archive.domain.VehicleDriver;
import com.bory.gad.vehicle.archive.dto.DriverQualificationQuery;
import com.bory.gad.vehicle.archive.dto.DriverQualificationUpsertRequest;
import com.bory.gad.vehicle.archive.mapper.DriverQualificationMapper;
import com.bory.gad.vehicle.archive.service.IDriverQualificationService;
import com.bory.gad.vehicle.archive.vo.DriverQualificationVO;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * 驾驶员及车辆操作人员资格证照编排（gad_vehicle_driver_qualification）。
 *
 * <p>状态流转：VALID ⇄ EXPIRED/SUSPENDED，VALID/EXPIRED/SUSPENDED → REVOKED（终态）。
 * 同一公司同类型证照编号唯一；REVOKED 不可修改，核验仅允许一次。
 */
@Service
public class DriverQualificationServiceImpl implements IDriverQualificationService {

    private static final String BIZ = DriverQualificationTxService.BIZ;

    private final DriverQualificationTxService txService;

    private final DriverQualificationMapper qualificationMapper;

    private final VehicleDriverTxService driverTxService;

    private final IdempotencyGuard idempotencyGuard;

    private final CompanyScopeResolver companyScopeResolver;

    public DriverQualificationServiceImpl(DriverQualificationTxService txService,
                                          DriverQualificationMapper qualificationMapper,
                                          VehicleDriverTxService driverTxService,
                                          IdempotencyGuard idempotencyGuard,
                                          CompanyScopeResolver companyScopeResolver) {
        this.txService = txService;
        this.qualificationMapper = qualificationMapper;
        this.driverTxService = driverTxService;
        this.idempotencyGuard = idempotencyGuard;
        this.companyScopeResolver = companyScopeResolver;
    }

    // ------------------------------------------------------------ 查询

    @Override
    public IPage<DriverQualificationVO> page(DriverQualificationQuery query) {
        if (query == null) {
            throw new ServiceException("查询条件不能为空");
        }
        Long companyId = requireCompany(query.getCompanyId());
        long pageNum = query.getPageNum() <= 0L ? 1L : query.getPageNum();
        long pageSize = query.getPageSize() <= 0L ? 10L : Math.min(query.getPageSize(), 200L);
        Page<DriverQualification> page = new Page<>(pageNum, pageSize);
        var wrapper = Wrappers.<DriverQualification>lambdaQuery()
                .eq(DriverQualification::getCompanyId, companyId)
                .eq(query.getDriverId() != null, DriverQualification::getDriverId, query.getDriverId())
                .eq(StringUtils.hasText(query.getQualificationType()), DriverQualification::getQualificationType,
                        upperOrNull(query.getQualificationType()))
                .eq(StringUtils.hasText(query.getQualificationStatus()), DriverQualification::getQualificationStatus,
                        upperOrNull(query.getQualificationStatus()))
                .orderByDesc(DriverQualification::getCreatedAt)
                .orderByDesc(DriverQualification::getId);
        if (StringUtils.hasText(query.getKeyword())) {
            String kw = query.getKeyword().trim();
            wrapper.and(w -> w.like(DriverQualification::getQualificationNo, kw).or()
                    .like(DriverQualification::getQualificationLevel, kw).or()
                    .like(DriverQualification::getIssuingAuthority, kw));
        }
        IPage<DriverQualification> source = qualificationMapper.selectPage(page, wrapper);
        Page<DriverQualificationVO> result = new Page<>(source.getCurrent(), source.getSize(), source.getTotal());
        result.setRecords(source.getRecords().stream().map(this::toVO).collect(Collectors.toList()));
        return result;
    }

    @Override
    public DriverQualificationVO detail(Long companyId, Long id) {
        Long company = requireCompany(companyId);
        return toVO(requireQualification(company, id));
    }

    // ------------------------------------------------------------ 维护

    @Override
    public String create(DriverQualificationUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = upsertFingerprint(DriverQualificationConstants.ACTION_CREATE, companyId, null, request);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        DriverQualification qualification = new DriverQualification();
        qualification.setCompanyId(companyId);
        applyFields(qualification, request, null);
        requireDriver(companyId, qualification.getDriverId());
        requireQualificationNoUnique(companyId, qualification.getQualificationType(),
                qualification.getQualificationNo(), null);
        qualification.setQualificationStatus(DriverQualificationConstants.STATUS_VALID);
        return String.valueOf(txService.create(qualification, operator, key, fingerprint));
    }

    @Override
    public void update(DriverQualificationUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        if (request.getId() == null) {
            throw new ServiceException("缺少资格证照ID");
        }
        String fingerprint = upsertFingerprint(DriverQualificationConstants.ACTION_UPDATE, companyId,
                request.getId(), request);
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        DriverQualification current = requireQualification(companyId, request.getId());
        if (DriverQualificationConstants.STATUS_REVOKED.equals(current.getQualificationStatus())) {
            throw new ServiceException("已吊销的资格证照不可修改，当前状态：REVOKED");
        }
        if (request.getDriverId() != null && !Objects.equals(request.getDriverId(), current.getDriverId())) {
            throw new ServiceException("证照所属驾驶员不允许修改");
        }
        DriverQualification patch = new DriverQualification();
        patch.setId(current.getId());
        applyFields(patch, request, current.getDriverId());
        requireQualificationNoUnique(companyId, patch.getQualificationType(),
                patch.getQualificationNo(), current.getId());
        patch.setUpdatedAt(LocalDateTime.now());
        txService.updateNotRevoked(companyId, current, patch, operator, key, fingerprint);
    }

    private void applyFields(DriverQualification target, DriverQualificationUpsertRequest request,
                             Long fallbackDriverId) {
        Long driverId = request.getDriverId() != null ? request.getDriverId() : fallbackDriverId;
        target.setDriverId(ValueFormats.requireId(driverId, "驾驶员档案ID"));
        target.setQualificationType(normalizeQualificationType(request.getQualificationType()));
        target.setQualificationNo(ValueFormats.requireText(request.getQualificationNo(), "证照编号", 128));
        target.setQualificationLevel(ValueFormats.trimToNull(request.getQualificationLevel(), 64, "资格等级"));
        target.setIssuingAuthority(ValueFormats.trimToNull(request.getIssuingAuthority(), 128, "发证机关"));
        LocalDate issueDate = request.getIssueDate();
        LocalDate expiryDate = request.getExpiryDate();
        if (issueDate != null && expiryDate != null && issueDate.isAfter(expiryDate)) {
            throw new ServiceException("发证日期不能晚于有效期截止日期");
        }
        target.setIssueDate(issueDate);
        target.setExpiryDate(expiryDate);
        target.setFileRelationId(request.getFileRelationId());
        target.setRemark(ValueFormats.trimToNull(request.getRemark(), 1000, "备注"));
    }

    // ------------------------------------------------------------ 状态动作

    @Override
    public void changeStatus(Long companyIdRaw, Long id, String targetStatus, String reason, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(companyIdRaw);
        Long qualificationId = ValueFormats.requireId(id, "资格证照ID");
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        String target = normalizeQualificationStatus(targetStatus);
        String reasonText = ValueFormats.trimToNull(reason, 1000, "状态变更原因");
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, DriverQualificationConstants.ACTION_STATUS,
                str(companyId), str(qualificationId), target, trim(reasonText)));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        DriverQualification current = requireQualification(companyId, qualificationId);
        String fromStatus = current.getQualificationStatus();
        if (DriverQualificationConstants.STATUS_REVOKED.equals(fromStatus)) {
            throw new ServiceException("已吊销的资格证照状态不可再变更");
        }
        if (target.equals(fromStatus)) {
            throw new ServiceException("资格证照状态不能从 " + fromStatus + " 变更为 " + target);
        }
        boolean allowed = isTransitionAllowed(fromStatus, target);
        if (!allowed) {
            throw new ServiceException("资格证照状态不允许从 " + fromStatus + " 变更为 " + target);
        }
        DriverQualification patch = new DriverQualification();
        patch.setQualificationStatus(target);
        patch.setUpdatedAt(LocalDateTime.now());
        txService.transition(companyId, qualificationId, fromStatus, patch, actionForStatus(target),
                reasonText, operator, key, fingerprint);
    }

    @Override
    public void verify(Long companyIdRaw, Long id, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(companyIdRaw);
        Long qualificationId = ValueFormats.requireId(id, "资格证照ID");
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ,
                DriverQualificationConstants.ACTION_VERIFY, str(companyId), str(qualificationId)));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        DriverQualification current = requireQualification(companyId, qualificationId);
        if (DriverQualificationConstants.STATUS_REVOKED.equals(current.getQualificationStatus())) {
            throw new ServiceException("已吊销的资格证照不能核验");
        }
        if (current.getVerifiedBy() != null) {
            throw new ServiceException("证照已核验，不能重复核验");
        }
        txService.verify(companyId, current, operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 内部方法

    private DriverQualification requireQualification(Long companyId, Long id) {
        Long qualificationId = ValueFormats.requireId(id, "资格证照ID");
        DriverQualification qualification = txService.selectInCompany(companyId, qualificationId);
        if (qualification == null) {
            throw new ServiceException("资格证照不存在或无权访问");
        }
        return qualification;
    }

    private void requireDriver(Long companyId, Long driverId) {
        Long id = ValueFormats.requireId(driverId, "驾驶员档案ID");
        VehicleDriver driver = driverTxService.selectInCompany(companyId, id);
        if (driver == null) {
            throw new ServiceException("驾驶员档案不存在或无权访问");
        }
    }

    private void requireQualificationNoUnique(Long companyId, String qualificationType,
                                              String qualificationNo, Long excludeId) {
        Long count = qualificationMapper.selectCount(Wrappers.<DriverQualification>lambdaQuery()
                .eq(DriverQualification::getCompanyId, companyId)
                .eq(DriverQualification::getQualificationType, qualificationType)
                .eq(DriverQualification::getQualificationNo, qualificationNo)
                .ne(excludeId != null, DriverQualification::getId, excludeId));
        if (count != null && count > 0L) {
            throw new ServiceException("证照编号已存在");
        }
    }

    private String upsertFingerprint(String action, Long companyId, Long id,
                                     DriverQualificationUpsertRequest request) {
        return RequestFingerprint.of(Arrays.asList(BIZ, action, str(companyId), str(id),
                str(request.getDriverId()), trim(request.getQualificationType()), trim(request.getQualificationNo()),
                trim(request.getQualificationLevel()), trim(request.getIssuingAuthority()),
                str(request.getIssueDate()), str(request.getExpiryDate()),
                str(request.getFileRelationId()), trim(request.getRemark())));
    }

    private static String normalizeQualificationType(String value) {
        if (!StringUtils.hasText(value)) {
            throw new ServiceException("证照类型不能为空");
        }
        String normalized = value.trim().toUpperCase();
        if (!DriverQualificationConstants.QUALIFICATION_TYPES.contains(normalized)) {
            throw new ServiceException("证照类型不正确，仅支持 DRIVING_LICENSE/FORKLIFT_CERT/OTHER");
        }
        return normalized;
    }

    private static String normalizeQualificationStatus(String value) {
        if (!StringUtils.hasText(value)) {
            throw new ServiceException("目标状态不能为空");
        }
        String normalized = value.trim().toUpperCase();
        if (!DriverQualificationConstants.QUALIFICATION_STATUSES.contains(normalized)) {
            throw new ServiceException("资格证照状态不正确，仅支持 VALID/EXPIRED/REVOKED/SUSPENDED");
        }
        return normalized;
    }

    private static boolean isTransitionAllowed(String fromStatus, String targetStatus) {
        if (DriverQualificationConstants.STATUS_VALID.equals(fromStatus)) {
            return DriverQualificationConstants.STATUS_EXPIRED.equals(targetStatus)
                    || DriverQualificationConstants.STATUS_REVOKED.equals(targetStatus)
                    || DriverQualificationConstants.STATUS_SUSPENDED.equals(targetStatus);
        }
        if (DriverQualificationConstants.STATUS_EXPIRED.equals(fromStatus)
                || DriverQualificationConstants.STATUS_SUSPENDED.equals(fromStatus)) {
            return DriverQualificationConstants.STATUS_VALID.equals(targetStatus)
                    || DriverQualificationConstants.STATUS_REVOKED.equals(targetStatus);
        }
        return false;
    }

    private static String actionForStatus(String targetStatus) {
        if (DriverQualificationConstants.STATUS_VALID.equals(targetStatus)) {
            return DriverQualificationConstants.ACTION_VALIDATE;
        }
        if (DriverQualificationConstants.STATUS_EXPIRED.equals(targetStatus)) {
            return DriverQualificationConstants.ACTION_EXPIRE;
        }
        if (DriverQualificationConstants.STATUS_REVOKED.equals(targetStatus)) {
            return DriverQualificationConstants.ACTION_REVOKE;
        }
        return DriverQualificationConstants.ACTION_SUSPEND;
    }

    private DriverQualificationVO toVO(DriverQualification qualification) {
        DriverQualificationVO vo = new DriverQualificationVO();
        vo.setId(ValueFormats.id(qualification.getId()));
        vo.setCompanyId(ValueFormats.id(qualification.getCompanyId()));
        vo.setDriverId(ValueFormats.id(qualification.getDriverId()));
        vo.setQualificationType(qualification.getQualificationType());
        vo.setQualificationNo(qualification.getQualificationNo());
        vo.setQualificationLevel(qualification.getQualificationLevel());
        vo.setIssuingAuthority(qualification.getIssuingAuthority());
        vo.setIssueDate(qualification.getIssueDate() == null ? null : qualification.getIssueDate().toString());
        vo.setExpiryDate(qualification.getExpiryDate() == null ? null : qualification.getExpiryDate().toString());
        vo.setQualificationStatus(qualification.getQualificationStatus());
        vo.setFileRelationId(ValueFormats.id(qualification.getFileRelationId()));
        vo.setVerifiedBy(ValueFormats.id(qualification.getVerifiedBy()));
        vo.setVerifiedAt(ValueFormats.dateTime(qualification.getVerifiedAt()));
        vo.setRemark(qualification.getRemark());
        vo.setCreatedAt(ValueFormats.dateTime(qualification.getCreatedAt()));
        vo.setUpdatedAt(ValueFormats.dateTime(qualification.getUpdatedAt()));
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
