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
import com.bory.gad.vehicle.archive.constants.VehicleDocumentConstants;
import com.bory.gad.vehicle.archive.domain.VehicleDocument;
import com.bory.gad.vehicle.archive.dto.VehicleDocumentQuery;
import com.bory.gad.vehicle.archive.dto.VehicleDocumentUpsertRequest;
import com.bory.gad.vehicle.archive.mapper.VehicleDocumentMapper;
import com.bory.gad.vehicle.archive.service.IVehicleDocumentService;
import com.bory.gad.vehicle.archive.vo.VehicleDocumentVO;
import com.bory.gad.vehicle.domain.Vehicle;
import com.bory.gad.vehicle.mapper.VehicleMapper;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * 车辆证照档案编排（gad_vehicle_document）。
 *
 * <p>状态流转：VALID ⇄ EXPIRED，VALID/EXPIRED → REVOKED（终态）；REVOKED 不可修改。
 */
@Service
public class VehicleDocumentServiceImpl implements IVehicleDocumentService {

    private static final String BIZ = VehicleDocumentTxService.BIZ;

    private final VehicleDocumentTxService txService;

    private final VehicleDocumentMapper documentMapper;

    private final VehicleMapper vehicleMapper;

    private final IdempotencyGuard idempotencyGuard;

    private final CompanyScopeResolver companyScopeResolver;

    public VehicleDocumentServiceImpl(VehicleDocumentTxService txService, VehicleDocumentMapper documentMapper,
                                      VehicleMapper vehicleMapper, IdempotencyGuard idempotencyGuard,
                                      CompanyScopeResolver companyScopeResolver) {
        this.txService = txService;
        this.documentMapper = documentMapper;
        this.vehicleMapper = vehicleMapper;
        this.idempotencyGuard = idempotencyGuard;
        this.companyScopeResolver = companyScopeResolver;
    }

    // ------------------------------------------------------------ 查询

    @Override
    public IPage<VehicleDocumentVO> page(VehicleDocumentQuery query) {
        if (query == null) {
            throw new ServiceException("查询条件不能为空");
        }
        Long companyId = requireCompany(query.getCompanyId());
        long pageNum = query.getPageNum() <= 0L ? 1L : query.getPageNum();
        long pageSize = query.getPageSize() <= 0L ? 10L : Math.min(query.getPageSize(), 200L);
        Page<VehicleDocument> page = new Page<>(pageNum, pageSize);
        var wrapper = Wrappers.<VehicleDocument>lambdaQuery()
                .eq(VehicleDocument::getCompanyId, companyId)
                .eq(query.getVehicleId() != null, VehicleDocument::getVehicleId, query.getVehicleId())
                .eq(StringUtils.hasText(query.getDocumentType()), VehicleDocument::getDocumentType,
                        upperOrNull(query.getDocumentType()))
                .eq(StringUtils.hasText(query.getDocumentStatus()), VehicleDocument::getDocumentStatus,
                        upperOrNull(query.getDocumentStatus()))
                .orderByDesc(VehicleDocument::getCreatedAt)
                .orderByDesc(VehicleDocument::getId);
        if (StringUtils.hasText(query.getKeyword())) {
            String kw = query.getKeyword().trim();
            wrapper.and(w -> w.like(VehicleDocument::getDocumentNo, kw).or()
                    .like(VehicleDocument::getDocumentName, kw).or()
                    .like(VehicleDocument::getIssuingAuthority, kw));
        }
        IPage<VehicleDocument> source = documentMapper.selectPage(page, wrapper);
        Page<VehicleDocumentVO> result = new Page<>(source.getCurrent(), source.getSize(), source.getTotal());
        result.setRecords(source.getRecords().stream().map(this::toVO).collect(Collectors.toList()));
        return result;
    }

    @Override
    public VehicleDocumentVO detail(Long companyId, Long id) {
        Long company = requireCompany(companyId);
        return toVO(requireDocument(company, id));
    }

    // ------------------------------------------------------------ 维护

    @Override
    public String create(VehicleDocumentUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = upsertFingerprint(VehicleDocumentConstants.ACTION_CREATE, companyId, null, request);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        VehicleDocument document = new VehicleDocument();
        document.setCompanyId(companyId);
        applyFields(document, request, null);
        requireVehicle(companyId, document.getVehicleId());
        document.setDocumentStatus(VehicleDocumentConstants.STATUS_VALID);
        return String.valueOf(txService.create(document, operator, key, fingerprint));
    }

    @Override
    public void update(VehicleDocumentUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        if (request.getId() == null) {
            throw new ServiceException("缺少车辆证照ID");
        }
        String fingerprint = upsertFingerprint(VehicleDocumentConstants.ACTION_UPDATE, companyId,
                request.getId(), request);
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        VehicleDocument current = requireDocument(companyId, request.getId());
        if (VehicleDocumentConstants.STATUS_REVOKED.equals(current.getDocumentStatus())) {
            throw new ServiceException("已吊销的车辆证照不可修改，当前状态：REVOKED");
        }
        if (request.getVehicleId() != null && !Objects.equals(request.getVehicleId(), current.getVehicleId())) {
            throw new ServiceException("证照所属车辆不允许修改");
        }
        VehicleDocument patch = new VehicleDocument();
        patch.setId(current.getId());
        applyFields(patch, request, current.getVehicleId());
        patch.setUpdatedAt(LocalDateTime.now());
        txService.updateNotRevoked(companyId, current, patch, operator, key, fingerprint);
    }

    private void applyFields(VehicleDocument target, VehicleDocumentUpsertRequest request, Long fallbackVehicleId) {
        Long vehicleId = request.getVehicleId() != null ? request.getVehicleId() : fallbackVehicleId;
        target.setVehicleId(ValueFormats.requireId(vehicleId, "车辆ID"));
        target.setDocumentType(normalizeDocumentType(request.getDocumentType()));
        target.setDocumentNo(ValueFormats.trimToNull(request.getDocumentNo(), 128, "证照编号"));
        target.setDocumentName(ValueFormats.requireText(request.getDocumentName(), "证照名称", 128));
        target.setIssuingAuthority(ValueFormats.trimToNull(request.getIssuingAuthority(), 128, "发证机关"));
        LocalDate issueDate = request.getIssueDate();
        LocalDate expiryDate = request.getExpiryDate();
        if (issueDate != null && expiryDate != null && issueDate.isAfter(expiryDate)) {
            throw new ServiceException("签发日期不能晚于有效期截止日期");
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
        Long documentId = ValueFormats.requireId(id, "车辆证照ID");
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        String target = normalizeDocumentStatus(targetStatus);
        String reasonText = ValueFormats.trimToNull(reason, 1000, "状态变更原因");
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, VehicleDocumentConstants.ACTION_STATUS,
                str(companyId), str(documentId), target, trim(reasonText)));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        VehicleDocument current = requireDocument(companyId, documentId);
        String fromStatus = current.getDocumentStatus();
        if (VehicleDocumentConstants.STATUS_REVOKED.equals(fromStatus)) {
            throw new ServiceException("已吊销的车辆证照状态不可再变更");
        }
        if (target.equals(fromStatus)) {
            throw new ServiceException("车辆证照状态不能从 " + fromStatus + " 变更为 " + target);
        }
        boolean allowed = (VehicleDocumentConstants.STATUS_VALID.equals(fromStatus)
                && (VehicleDocumentConstants.STATUS_EXPIRED.equals(target)
                || VehicleDocumentConstants.STATUS_REVOKED.equals(target)))
                || (VehicleDocumentConstants.STATUS_EXPIRED.equals(fromStatus)
                && (VehicleDocumentConstants.STATUS_VALID.equals(target)
                || VehicleDocumentConstants.STATUS_REVOKED.equals(target)));
        if (!allowed) {
            throw new ServiceException("车辆证照状态不允许从 " + fromStatus + " 变更为 " + target);
        }
        VehicleDocument patch = new VehicleDocument();
        patch.setDocumentStatus(target);
        patch.setUpdatedAt(LocalDateTime.now());
        txService.transition(companyId, documentId, fromStatus, patch, actionForStatus(target),
                reasonText, operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 内部方法

    private VehicleDocument requireDocument(Long companyId, Long id) {
        Long documentId = ValueFormats.requireId(id, "车辆证照ID");
        VehicleDocument document = txService.selectInCompany(companyId, documentId);
        if (document == null) {
            throw new ServiceException("车辆证照不存在或无权访问");
        }
        return document;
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

    private String upsertFingerprint(String action, Long companyId, Long id, VehicleDocumentUpsertRequest request) {
        return RequestFingerprint.of(Arrays.asList(BIZ, action, str(companyId), str(id),
                str(request.getVehicleId()), trim(request.getDocumentType()), trim(request.getDocumentNo()),
                trim(request.getDocumentName()), trim(request.getIssuingAuthority()),
                str(request.getIssueDate()), str(request.getExpiryDate()),
                str(request.getFileRelationId()), trim(request.getRemark())));
    }

    private static String normalizeDocumentType(String value) {
        if (!StringUtils.hasText(value)) {
            throw new ServiceException("证照类型不能为空");
        }
        String normalized = value.trim().toUpperCase();
        if (!VehicleDocumentConstants.DOCUMENT_TYPES.contains(normalized)) {
            throw new ServiceException("证照类型不正确，仅支持 REGISTRATION/PERMIT/OPERATION_CERT/OTHER");
        }
        return normalized;
    }

    private static String normalizeDocumentStatus(String value) {
        if (!StringUtils.hasText(value)) {
            throw new ServiceException("目标状态不能为空");
        }
        String normalized = value.trim().toUpperCase();
        if (!VehicleDocumentConstants.DOCUMENT_STATUSES.contains(normalized)) {
            throw new ServiceException("车辆证照状态不正确，仅支持 VALID/EXPIRED/REVOKED");
        }
        return normalized;
    }

    private static String actionForStatus(String targetStatus) {
        if (VehicleDocumentConstants.STATUS_VALID.equals(targetStatus)) {
            return VehicleDocumentConstants.ACTION_VALIDATE;
        }
        if (VehicleDocumentConstants.STATUS_EXPIRED.equals(targetStatus)) {
            return VehicleDocumentConstants.ACTION_EXPIRE;
        }
        return VehicleDocumentConstants.ACTION_REVOKE;
    }

    private VehicleDocumentVO toVO(VehicleDocument document) {
        VehicleDocumentVO vo = new VehicleDocumentVO();
        vo.setId(ValueFormats.id(document.getId()));
        vo.setCompanyId(ValueFormats.id(document.getCompanyId()));
        vo.setVehicleId(ValueFormats.id(document.getVehicleId()));
        vo.setDocumentType(document.getDocumentType());
        vo.setDocumentNo(document.getDocumentNo());
        vo.setDocumentName(document.getDocumentName());
        vo.setIssuingAuthority(document.getIssuingAuthority());
        vo.setIssueDate(document.getIssueDate() == null ? null : document.getIssueDate().toString());
        vo.setExpiryDate(document.getExpiryDate() == null ? null : document.getExpiryDate().toString());
        vo.setDocumentStatus(document.getDocumentStatus());
        vo.setFileRelationId(ValueFormats.id(document.getFileRelationId()));
        vo.setRemark(document.getRemark());
        vo.setCreatedAt(ValueFormats.dateTime(document.getCreatedAt()));
        vo.setUpdatedAt(ValueFormats.dateTime(document.getUpdatedAt()));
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
