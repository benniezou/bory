package com.bory.gad.affair.lostfound.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.affair.lostfound.constants.LostFoundConstants;
import com.bory.gad.affair.lostfound.domain.LostFoundClaim;
import com.bory.gad.affair.lostfound.domain.LostFoundRecord;
import com.bory.gad.affair.lostfound.dto.LostFoundActionRequest;
import com.bory.gad.affair.lostfound.dto.LostFoundClaimQuery;
import com.bory.gad.affair.lostfound.dto.LostFoundClaimRequest;
import com.bory.gad.affair.lostfound.dto.LostFoundRecordQuery;
import com.bory.gad.affair.lostfound.dto.LostFoundRecordUpsertRequest;
import com.bory.gad.affair.lostfound.mapper.LostFoundClaimMapper;
import com.bory.gad.affair.lostfound.mapper.LostFoundRecordMapper;
import com.bory.gad.affair.lostfound.service.ILostFoundService;
import com.bory.gad.affair.lostfound.vo.LostFoundClaimVO;
import com.bory.gad.affair.lostfound.vo.LostFoundRecordVO;
import com.bory.gad.common.support.BusinessNumberGenerator;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.common.support.RequestFingerprint;
import com.bory.gad.common.support.ValueFormats;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * 失物招领编排（GAD-09.18 / 09.19）。
 *
 * <p>失物记录：REGISTERED → STORED → CLAIM_PENDING → CLAIMED/RETURNED（按 record_type=FOUND/其他）；
 * STORED → TRANSFERRED/DESTROYED；CLAIMED/RETURNED/TRANSFERRED/DESTROYED → CLOSED。
 * 认领申请：SUBMITTED → VERIFIED → APPROVED/REJECTED；APPROVED → DELIVERED →（认领人确认）；
 * SUBMITTED/VERIFIED → CANCELLED（回退失物记录为 STORED）。
 *
 * <p>角色分离：身份核验人不能是认领人本人；审核人不能是认领人本人或身份核验人；
 * 仅认领人本人可确认领取与取消自己的认领申请；同一失物同时仅允许一条进行中的认领申请。
 */
@Service
public class LostFoundServiceImpl implements ILostFoundService {

    private static final String BIZ_RECORD = LostFoundTxService.BIZ_RECORD;

    private static final String BIZ_CLAIM = LostFoundTxService.BIZ_CLAIM;

    private final LostFoundTxService txService;

    private final LostFoundRecordMapper recordMapper;

    private final LostFoundClaimMapper claimMapper;

    private final IdempotencyGuard idempotencyGuard;

    private final CompanyScopeResolver companyScopeResolver;

    private final BusinessNumberGenerator numberGenerator;

    public LostFoundServiceImpl(LostFoundTxService txService, LostFoundRecordMapper recordMapper,
                                LostFoundClaimMapper claimMapper, IdempotencyGuard idempotencyGuard,
                                CompanyScopeResolver companyScopeResolver,
                                BusinessNumberGenerator numberGenerator) {
        this.txService = txService;
        this.recordMapper = recordMapper;
        this.claimMapper = claimMapper;
        this.idempotencyGuard = idempotencyGuard;
        this.companyScopeResolver = companyScopeResolver;
        this.numberGenerator = numberGenerator;
    }

    // ------------------------------------------------------------ 失物记录查询

    @Override
    public IPage<LostFoundRecordVO> pageRecords(LostFoundRecordQuery query) {
        if (query == null) {
            throw new ServiceException("查询条件不能为空");
        }
        Long companyId = requireCompany(query.getCompanyId());
        long pageNum = query.getPageNum() <= 0L ? 1L : query.getPageNum();
        long pageSize = query.getPageSize() <= 0L ? 10L : Math.min(query.getPageSize(), 200L);
        Page<LostFoundRecord> page = new Page<>(pageNum, pageSize);
        var wrapper = Wrappers.<LostFoundRecord>lambdaQuery()
                .eq(LostFoundRecord::getCompanyId, companyId)
                .eq(StringUtils.hasText(query.getRecordType()), LostFoundRecord::getRecordType,
                        trim(query.getRecordType()))
                .eq(StringUtils.hasText(query.getItemStatus()), LostFoundRecord::getItemStatus,
                        trim(query.getItemStatus()))
                .eq(StringUtils.hasText(query.getItemCategory()), LostFoundRecord::getItemCategory,
                        trim(query.getItemCategory()))
                .orderByDesc(LostFoundRecord::getCreatedAt)
                .orderByDesc(LostFoundRecord::getId);
        if (StringUtils.hasText(query.getKeyword())) {
            String kw = query.getKeyword().trim();
            wrapper.and(w -> w.like(LostFoundRecord::getRecordNo, kw).or()
                    .like(LostFoundRecord::getItemName, kw));
        }
        IPage<LostFoundRecord> source = recordMapper.selectPage(page, wrapper);
        Page<LostFoundRecordVO> result = new Page<>(source.getCurrent(), source.getSize(), source.getTotal());
        result.setRecords(source.getRecords().stream().map(this::toRecordVO).collect(Collectors.toList()));
        return result;
    }

    @Override
    public LostFoundRecordVO recordDetail(Long companyId, Long id) {
        Long company = requireCompany(companyId);
        return toRecordVO(requireRecord(company, id));
    }

    // ------------------------------------------------------------ 失物记录维护

    @Override
    public String createRecord(LostFoundRecordUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = recordFingerprint(LostFoundConstants.ACTION_CREATE, companyId, null, request);
        Long replayed = idempotencyGuard.findReplayResult(BIZ_RECORD, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        LostFoundRecord record = new LostFoundRecord();
        record.setCompanyId(companyId);
        applyRecordFields(record, request);
        record.setReportedBy(operator.getOperatorId());
        record.setItemStatus(LostFoundConstants.ITEM_STATUS_REGISTERED);
        record.setRecordNo(numberGenerator.next(LostFoundConstants.NUMBER_RECORD, companyId));
        return String.valueOf(txService.createRecord(record, operator, key, fingerprint));
    }

    @Override
    public void updateRecord(LostFoundRecordUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        if (request.getId() == null) {
            throw new ServiceException("缺少失物记录ID");
        }
        String fingerprint = recordFingerprint(LostFoundConstants.ACTION_UPDATE, companyId, request.getId(), request);
        if (idempotencyGuard.findReplayResult(BIZ_RECORD, key, fingerprint) != null) {
            return;
        }
        LostFoundRecord current = requireRecord(companyId, request.getId());
        if (!LostFoundConstants.ITEM_STATUS_REGISTERED.equals(current.getItemStatus())) {
            throw new ServiceException("仅已登记未入库的失物记录可修改，当前状态：" + current.getItemStatus());
        }
        LostFoundRecord patch = new LostFoundRecord();
        patch.setId(current.getId());
        applyRecordFields(patch, request);
        patch.setUpdatedAt(LocalDateTime.now());
        txService.updateRecord(companyId, current, patch, operator, key, fingerprint);
    }

    private void applyRecordFields(LostFoundRecord target, LostFoundRecordUpsertRequest request) {
        target.setSiteId(request.getSiteId());
        target.setRecordType(normalizeRecordType(request.getRecordType()));
        target.setItemCategory(normalizeItemCategory(request.getItemCategory()));
        target.setItemName(ValueFormats.requireText(request.getItemName(), "物品名称", 128));
        target.setItemDescription(ValueFormats.trimToNull(request.getItemDescription(), 2000, "物品描述"));
        target.setFoundLocationId(request.getFoundLocationId());
        target.setFoundLocationSnapshot(ValueFormats.trimToNull(request.getFoundLocationSnapshot(), 500,
                "拾获地点快照"));
        target.setFoundAt(request.getFoundAt());
        target.setOwnerEmployeeId(request.getOwnerEmployeeId());
        target.setOwnerName(ValueFormats.trimToNull(request.getOwnerName(), 128, "失主姓名"));
        if (request.getRetentionUntil() != null) {
            assertRetentionFuture(request.getRetentionUntil());
        }
        target.setRetentionUntil(request.getRetentionUntil());
        target.setFileRelationId(request.getFileRelationId());
        target.setRemark(ValueFormats.trimToNull(request.getRemark(), 1000, "备注"));
    }

    // ------------------------------------------------------------ 失物记录动作

    @Override
    public void storeRecord(Long companyIdRaw, Long id, LostFoundActionRequest request, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(companyIdRaw);
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        LostFoundActionRequest action = request == null ? new LostFoundActionRequest() : request;
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ_RECORD, LostFoundConstants.ACTION_STORE,
                str(companyId), str(id), str(action.getStorageLocationId()), str(action.getCustodianId()),
                str(action.getRetentionUntil())));
        if (idempotencyGuard.findReplayResult(BIZ_RECORD, key, fingerprint) != null) {
            return;
        }
        LostFoundRecord current = requireRecord(companyId, id);
        if (!LostFoundConstants.ITEM_STATUS_REGISTERED.equals(current.getItemStatus())) {
            throw new ServiceException("仅已登记的失物记录可入库保管，当前状态：" + current.getItemStatus());
        }
        Long storageLocationId = action.getStorageLocationId() != null
                ? action.getStorageLocationId() : current.getStorageLocationId();
        Long custodianId = action.getCustodianId() != null ? action.getCustodianId() : current.getCustodianId();
        if (storageLocationId == null && custodianId == null) {
            throw new ServiceException("保管地点和保管人至少填写一项");
        }
        LocalDate retentionUntil = action.getRetentionUntil() != null
                ? action.getRetentionUntil() : current.getRetentionUntil();
        if (retentionUntil != null) {
            assertRetentionFuture(retentionUntil);
        }
        String reason = firstNonBlank(action.getReason(), action.getRemark(), action.getComment());
        LocalDateTime now = LocalDateTime.now();
        LostFoundRecord patch = new LostFoundRecord();
        patch.setItemStatus(LostFoundConstants.ITEM_STATUS_STORED);
        patch.setStorageLocationId(storageLocationId);
        patch.setCustodianId(custodianId);
        patch.setStorageAt(now);
        patch.setRetentionUntil(retentionUntil);
        patch.setUpdatedAt(now);
        txService.transitionRecord(companyId, current.getId(), LostFoundConstants.ITEM_STATUS_REGISTERED,
                patch, LostFoundConstants.ACTION_STORE, reason, operator, key, fingerprint);
    }

    @Override
    public void transferRecord(Long companyIdRaw, Long id, LostFoundActionRequest request, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(companyIdRaw);
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        LostFoundActionRequest action = request == null ? new LostFoundActionRequest() : request;
        String reason = ValueFormats.requireText(firstNonBlank(action.getReason(), action.getComment(),
                action.getRemark()), "移交原因", 1000);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ_RECORD, LostFoundConstants.ACTION_TRANSFER,
                str(companyId), str(id), trim(reason)));
        if (idempotencyGuard.findReplayResult(BIZ_RECORD, key, fingerprint) != null) {
            return;
        }
        LostFoundRecord current = requireRecord(companyId, id);
        if (LostFoundConstants.ITEM_STATUS_CLAIM_PENDING.equals(current.getItemStatus())) {
            throw new ServiceException("该失物存在进行中的认领申请，不能移交");
        }
        if (!LostFoundConstants.ITEM_STATUS_STORED.equals(current.getItemStatus())) {
            throw new ServiceException("仅已入库保管的失物记录可移交，当前状态：" + current.getItemStatus());
        }
        LostFoundRecord patch = new LostFoundRecord();
        patch.setItemStatus(LostFoundConstants.ITEM_STATUS_TRANSFERRED);
        patch.setUpdatedAt(LocalDateTime.now());
        txService.transitionRecord(companyId, current.getId(), LostFoundConstants.ITEM_STATUS_STORED, patch,
                LostFoundConstants.ACTION_TRANSFER, reason, operator, key, fingerprint);
    }

    @Override
    public void destroyRecord(Long companyIdRaw, Long id, LostFoundActionRequest request, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(companyIdRaw);
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        LostFoundActionRequest action = request == null ? new LostFoundActionRequest() : request;
        String reason = ValueFormats.requireText(firstNonBlank(action.getReason(), action.getComment(),
                action.getRemark()), "销毁原因", 1000);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ_RECORD, LostFoundConstants.ACTION_DESTROY,
                str(companyId), str(id), trim(reason)));
        if (idempotencyGuard.findReplayResult(BIZ_RECORD, key, fingerprint) != null) {
            return;
        }
        LostFoundRecord current = requireRecord(companyId, id);
        if (!LostFoundConstants.ITEM_STATUS_STORED.equals(current.getItemStatus())) {
            throw new ServiceException("仅已入库保管的失物记录可销毁，当前状态：" + current.getItemStatus());
        }
        if (current.getRetentionUntil() != null && current.getRetentionUntil().isAfter(LocalDate.now())) {
            throw new ServiceException("保管期限未到，不能销毁");
        }
        LostFoundRecord patch = new LostFoundRecord();
        patch.setItemStatus(LostFoundConstants.ITEM_STATUS_DESTROYED);
        patch.setUpdatedAt(LocalDateTime.now());
        txService.transitionRecord(companyId, current.getId(), LostFoundConstants.ITEM_STATUS_STORED, patch,
                LostFoundConstants.ACTION_DESTROY, reason, operator, key, fingerprint);
    }

    @Override
    public void closeRecord(Long companyIdRaw, Long id, LostFoundActionRequest request, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(companyIdRaw);
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        LostFoundActionRequest action = request == null ? new LostFoundActionRequest() : request;
        String reason = ValueFormats.trimToNull(firstNonBlank(action.getReason(), action.getComment(),
                action.getRemark()), 1000, "关闭说明");
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ_RECORD, LostFoundConstants.ACTION_CLOSE,
                str(companyId), str(id), trim(reason)));
        if (idempotencyGuard.findReplayResult(BIZ_RECORD, key, fingerprint) != null) {
            return;
        }
        LostFoundRecord current = requireRecord(companyId, id);
        String status = current.getItemStatus();
        if (!LostFoundConstants.CLOSABLE_ITEM_STATUSES.contains(status)) {
            throw new ServiceException("仅已认领、已归还、已移交或已销毁的失物记录可关闭，当前状态：" + status);
        }
        LostFoundRecord patch = new LostFoundRecord();
        patch.setItemStatus(LostFoundConstants.ITEM_STATUS_CLOSED);
        patch.setUpdatedAt(LocalDateTime.now());
        txService.transitionRecord(companyId, current.getId(), status, patch,
                LostFoundConstants.ACTION_CLOSE, reason, operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 认领申请查询

    @Override
    public IPage<LostFoundClaimVO> pageClaims(LostFoundClaimQuery query) {
        if (query == null) {
            throw new ServiceException("查询条件不能为空");
        }
        Long companyId = requireCompany(query.getCompanyId());
        long pageNum = query.getPageNum() <= 0L ? 1L : query.getPageNum();
        long pageSize = query.getPageSize() <= 0L ? 10L : Math.min(query.getPageSize(), 200L);
        Page<LostFoundClaim> page = new Page<>(pageNum, pageSize);
        var wrapper = Wrappers.<LostFoundClaim>lambdaQuery()
                .eq(LostFoundClaim::getCompanyId, companyId)
                .eq(StringUtils.hasText(query.getClaimStatus()), LostFoundClaim::getClaimStatus,
                        trim(query.getClaimStatus()))
                .eq(query.getLostFoundId() != null, LostFoundClaim::getLostFoundId, query.getLostFoundId())
                .eq(query.getClaimantEmployeeId() != null, LostFoundClaim::getClaimantEmployeeId,
                        query.getClaimantEmployeeId())
                .orderByDesc(LostFoundClaim::getCreatedAt)
                .orderByDesc(LostFoundClaim::getId);
        if (StringUtils.hasText(query.getKeyword())) {
            String kw = query.getKeyword().trim();
            wrapper.and(w -> w.like(LostFoundClaim::getClaimNo, kw).or()
                    .like(LostFoundClaim::getClaimantName, kw));
        }
        IPage<LostFoundClaim> source = claimMapper.selectPage(page, wrapper);
        Page<LostFoundClaimVO> result = new Page<>(source.getCurrent(), source.getSize(), source.getTotal());
        result.setRecords(source.getRecords().stream().map(this::toClaimVO).collect(Collectors.toList()));
        return result;
    }

    @Override
    public LostFoundClaimVO claimDetail(Long companyId, Long claimId) {
        Long company = requireCompany(companyId);
        return toClaimVO(requireClaim(company, claimId));
    }

    @Override
    public List<LostFoundClaimVO> claimsByRecord(Long companyIdRaw, Long lostFoundId) {
        Long companyId = requireCompany(companyIdRaw);
        LostFoundRecord record = requireRecord(companyId, lostFoundId);
        List<LostFoundClaim> claims = claimMapper.selectList(Wrappers.<LostFoundClaim>lambdaQuery()
                .eq(LostFoundClaim::getCompanyId, companyId)
                .eq(LostFoundClaim::getLostFoundId, record.getId())
                .orderByDesc(LostFoundClaim::getCreatedAt)
                .orderByDesc(LostFoundClaim::getId));
        if (claims == null) {
            return new ArrayList<>();
        }
        return claims.stream().map(this::toClaimVO).collect(Collectors.toList());
    }

    // ------------------------------------------------------------ 认领申请动作

    @Override
    public String submitClaim(LostFoundClaimRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ_CLAIM, LostFoundConstants.ACTION_SUBMIT,
                str(companyId), str(request.getLostFoundId()), str(request.getClaimantEmployeeId()),
                trim(request.getClaimantName()), str(request.getClaimantDepartmentId()),
                trim(request.getClaimDescription()), trim(request.getRemark())));
        Long replayed = idempotencyGuard.findReplayResult(BIZ_CLAIM, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        Long lostFoundId = ValueFormats.requireId(request.getLostFoundId(), "失物记录");
        Long claimantEmployeeId = ValueFormats.requireId(request.getClaimantEmployeeId(), "认领人");
        String claimantName = ValueFormats.requireText(request.getClaimantName(), "认领人姓名", 128);
        String claimDescription = ValueFormats.requireText(request.getClaimDescription(), "认领依据", 2000);
        String remark = ValueFormats.trimToNull(request.getRemark(), 1000, "备注");
        LostFoundRecord record = requireRecord(companyId, lostFoundId);
        if (LostFoundConstants.ITEM_STATUS_CLAIM_PENDING.equals(record.getItemStatus())) {
            throw new ServiceException("该失物已有进行中的认领申请");
        }
        if (!LostFoundConstants.ITEM_STATUS_STORED.equals(record.getItemStatus())) {
            throw new ServiceException("仅已入库保管的失物记录可提交认领，当前状态：" + record.getItemStatus());
        }
        Long active = claimMapper.selectCount(Wrappers.<LostFoundClaim>lambdaQuery()
                .eq(LostFoundClaim::getCompanyId, companyId)
                .eq(LostFoundClaim::getLostFoundId, lostFoundId)
                .in(LostFoundClaim::getClaimStatus, LostFoundConstants.ACTIVE_CLAIM_STATUSES));
        if (active != null && active > 0L) {
            throw new ServiceException("该失物已有进行中的认领申请");
        }
        LocalDateTime now = LocalDateTime.now();
        LostFoundRecord recordPatch = new LostFoundRecord();
        recordPatch.setId(record.getId());
        recordPatch.setItemStatus(LostFoundConstants.ITEM_STATUS_CLAIM_PENDING);
        recordPatch.setUpdatedAt(now);
        LostFoundClaim claim = new LostFoundClaim();
        claim.setCompanyId(companyId);
        claim.setClaimNo(numberGenerator.next(LostFoundConstants.NUMBER_CLAIM, companyId));
        claim.setLostFoundId(lostFoundId);
        claim.setClaimantEmployeeId(claimantEmployeeId);
        claim.setClaimantName(claimantName);
        claim.setClaimantDepartmentId(request.getClaimantDepartmentId());
        claim.setClaimDescription(claimDescription);
        claim.setIdentityVerified(0);
        claim.setClaimStatus(LostFoundConstants.CLAIM_STATUS_SUBMITTED);
        claim.setReviewResult(LostFoundConstants.REVIEW_PENDING);
        claim.setClaimantConfirmed(0);
        claim.setRemark(remark);
        return String.valueOf(txService.submitClaim(companyId, recordPatch, claim, operator, key, fingerprint));
    }

    @Override
    public void verifyClaim(Long companyIdRaw, Long claimId, String remark, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(companyIdRaw);
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        String text = ValueFormats.trimToNull(remark, 1000, "核验说明");
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ_CLAIM, LostFoundConstants.ACTION_VERIFY,
                str(companyId), str(claimId), trim(text)));
        if (idempotencyGuard.findReplayResult(BIZ_CLAIM, key, fingerprint) != null) {
            return;
        }
        LostFoundClaim claim = requireClaim(companyId, claimId);
        if (!LostFoundConstants.CLAIM_STATUS_SUBMITTED.equals(claim.getClaimStatus())) {
            throw new ServiceException("仅待核验的认领申请可核验，当前状态：" + claim.getClaimStatus());
        }
        if (Objects.equals(claim.getClaimantEmployeeId(), operator.getOperatorId())) {
            throw new ServiceException("核验人不能是认领人本人");
        }
        LocalDateTime now = LocalDateTime.now();
        LostFoundClaim patch = new LostFoundClaim();
        patch.setClaimStatus(LostFoundConstants.CLAIM_STATUS_VERIFIED);
        patch.setIdentityVerified(1);
        patch.setVerificationBy(operator.getOperatorId());
        patch.setVerificationAt(now);
        patch.setUpdatedAt(now);
        txService.transitionClaim(companyId, claim.getId(), LostFoundConstants.CLAIM_STATUS_SUBMITTED,
                patch, LostFoundConstants.ACTION_VERIFY, text, operator, key, fingerprint);
    }

    @Override
    public void approveClaim(Long companyIdRaw, Long claimId, String comment, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(companyIdRaw);
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        String text = ValueFormats.trimToNull(comment, 1000, "审核意见");
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ_CLAIM, LostFoundConstants.ACTION_APPROVE,
                str(companyId), str(claimId), trim(text)));
        if (idempotencyGuard.findReplayResult(BIZ_CLAIM, key, fingerprint) != null) {
            return;
        }
        LostFoundClaim claim = requireClaim(companyId, claimId);
        if (!LostFoundConstants.CLAIM_STATUS_VERIFIED.equals(claim.getClaimStatus())) {
            throw new ServiceException("仅已核验的认领申请可审批，当前状态：" + claim.getClaimStatus());
        }
        assertReviewerSeparation(claim, operator);
        LocalDateTime now = LocalDateTime.now();
        LostFoundClaim patch = new LostFoundClaim();
        patch.setClaimStatus(LostFoundConstants.CLAIM_STATUS_APPROVED);
        patch.setReviewResult(LostFoundConstants.REVIEW_APPROVED);
        patch.setReviewedBy(operator.getOperatorId());
        patch.setReviewedAt(now);
        patch.setUpdatedAt(now);
        txService.reviewClaim(companyId, claim.getId(), claim.getClaimNo(),
                LostFoundConstants.CLAIM_STATUS_VERIFIED, patch, claim.getReviewResult(),
                LostFoundConstants.REVIEW_APPROVED, text, LostFoundConstants.ACTION_APPROVE,
                null, null, operator, key, fingerprint);
    }

    @Override
    public void rejectClaim(Long companyIdRaw, Long claimId, String reason, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(companyIdRaw);
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        String text = ValueFormats.requireText(reason, "驳回原因", 1000);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ_CLAIM, LostFoundConstants.ACTION_REJECT,
                str(companyId), str(claimId), trim(text)));
        if (idempotencyGuard.findReplayResult(BIZ_CLAIM, key, fingerprint) != null) {
            return;
        }
        LostFoundClaim claim = requireClaim(companyId, claimId);
        if (!LostFoundConstants.CLAIM_STATUS_VERIFIED.equals(claim.getClaimStatus())) {
            throw new ServiceException("仅已核验的认领申请可审批，当前状态：" + claim.getClaimStatus());
        }
        assertReviewerSeparation(claim, operator);
        LostFoundRecord record = requireRecord(companyId, claim.getLostFoundId());
        if (!LostFoundConstants.ITEM_STATUS_CLAIM_PENDING.equals(record.getItemStatus())) {
            throw new ServiceException("失物记录状态异常，无法驳回认领");
        }
        LocalDateTime now = LocalDateTime.now();
        LostFoundClaim patch = new LostFoundClaim();
        patch.setClaimStatus(LostFoundConstants.CLAIM_STATUS_REJECTED);
        patch.setReviewResult(LostFoundConstants.REVIEW_REJECTED);
        patch.setReviewedBy(operator.getOperatorId());
        patch.setReviewedAt(now);
        patch.setUpdatedAt(now);
        LostFoundRecord recordPatch = new LostFoundRecord();
        recordPatch.setId(record.getId());
        recordPatch.setItemStatus(LostFoundConstants.ITEM_STATUS_STORED);
        recordPatch.setUpdatedAt(now);
        txService.reviewClaim(companyId, claim.getId(), claim.getClaimNo(),
                LostFoundConstants.CLAIM_STATUS_VERIFIED, patch, claim.getReviewResult(),
                LostFoundConstants.REVIEW_REJECTED, text, LostFoundConstants.ACTION_REJECT,
                record.getId(), recordPatch, operator, key, fingerprint);
    }

    @Override
    public void deliverClaim(Long companyIdRaw, Long claimId, String remark, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(companyIdRaw);
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        String text = ValueFormats.trimToNull(remark, 1000, "交付说明");
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ_CLAIM, LostFoundConstants.ACTION_DELIVER,
                str(companyId), str(claimId), trim(text)));
        if (idempotencyGuard.findReplayResult(BIZ_CLAIM, key, fingerprint) != null) {
            return;
        }
        LostFoundClaim claim = requireClaim(companyId, claimId);
        if (!LostFoundConstants.CLAIM_STATUS_APPROVED.equals(claim.getClaimStatus())) {
            throw new ServiceException("仅审批通过的认领申请可交付，当前状态：" + claim.getClaimStatus());
        }
        if (claim.getIdentityVerified() == null || claim.getIdentityVerified() != 1) {
            throw new ServiceException("认领申请尚未完成身份核验");
        }
        LostFoundRecord record = requireRecord(companyId, claim.getLostFoundId());
        if (!LostFoundConstants.ITEM_STATUS_CLAIM_PENDING.equals(record.getItemStatus())) {
            throw new ServiceException("失物记录状态异常，无法交付");
        }
        LocalDateTime now = LocalDateTime.now();
        LostFoundClaim patch = new LostFoundClaim();
        patch.setClaimStatus(LostFoundConstants.CLAIM_STATUS_DELIVERED);
        patch.setDeliveredBy(operator.getOperatorId());
        patch.setDeliveredAt(now);
        patch.setUpdatedAt(now);
        String targetStatus = LostFoundConstants.RECORD_TYPE_FOUND.equals(record.getRecordType())
                ? LostFoundConstants.ITEM_STATUS_CLAIMED : LostFoundConstants.ITEM_STATUS_RETURNED;
        LostFoundRecord recordPatch = new LostFoundRecord();
        recordPatch.setId(record.getId());
        recordPatch.setItemStatus(targetStatus);
        recordPatch.setUpdatedAt(now);
        txService.deliverClaim(companyId, claim.getId(), patch, record.getId(), recordPatch,
                LostFoundConstants.ACTION_DELIVER, text, operator, key, fingerprint);
    }

    @Override
    public void confirmClaim(Long companyIdRaw, Long claimId, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(companyIdRaw);
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ_CLAIM, LostFoundConstants.ACTION_CONFIRM,
                str(companyId), str(claimId)));
        if (idempotencyGuard.findReplayResult(BIZ_CLAIM, key, fingerprint) != null) {
            return;
        }
        LostFoundClaim claim = requireClaim(companyId, claimId);
        if (!LostFoundConstants.CLAIM_STATUS_DELIVERED.equals(claim.getClaimStatus())) {
            throw new ServiceException("仅已交付的认领申请可确认领取，当前状态：" + claim.getClaimStatus());
        }
        if (!Objects.equals(claim.getClaimantEmployeeId(), operator.getOperatorId())) {
            throw new ServiceException("仅认领人本人可确认领取");
        }
        if (claim.getClaimantConfirmed() != null && claim.getClaimantConfirmed() == 1) {
            throw new ServiceException("认领人已确认领取，请勿重复确认");
        }
        LostFoundClaim patch = new LostFoundClaim();
        patch.setClaimStatus(LostFoundConstants.CLAIM_STATUS_DELIVERED);
        patch.setClaimantConfirmed(1);
        patch.setUpdatedAt(LocalDateTime.now());
        txService.transitionClaim(companyId, claim.getId(), LostFoundConstants.CLAIM_STATUS_DELIVERED,
                patch, LostFoundConstants.ACTION_CONFIRM, null, operator, key, fingerprint);
    }

    @Override
    public void cancelClaim(Long companyIdRaw, Long claimId, String reason, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(companyIdRaw);
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        String text = ValueFormats.trimToNull(reason, 1000, "取消原因");
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ_CLAIM, LostFoundConstants.ACTION_CANCEL,
                str(companyId), str(claimId), trim(text)));
        if (idempotencyGuard.findReplayResult(BIZ_CLAIM, key, fingerprint) != null) {
            return;
        }
        LostFoundClaim claim = requireClaim(companyId, claimId);
        String status = claim.getClaimStatus();
        if (!LostFoundConstants.CLAIM_STATUS_SUBMITTED.equals(status)
                && !LostFoundConstants.CLAIM_STATUS_VERIFIED.equals(status)) {
            throw new ServiceException("仅待核验或已核验的认领申请可取消，当前状态：" + status);
        }
        if (!Objects.equals(claim.getClaimantEmployeeId(), operator.getOperatorId())) {
            throw new ServiceException("仅认领人本人可取消认领申请");
        }
        LostFoundRecord record = requireRecord(companyId, claim.getLostFoundId());
        if (!LostFoundConstants.ITEM_STATUS_CLAIM_PENDING.equals(record.getItemStatus())) {
            throw new ServiceException("失物记录状态异常，无法取消认领");
        }
        LocalDateTime now = LocalDateTime.now();
        LostFoundClaim patch = new LostFoundClaim();
        patch.setClaimStatus(LostFoundConstants.CLAIM_STATUS_CANCELLED);
        patch.setUpdatedAt(now);
        LostFoundRecord recordPatch = new LostFoundRecord();
        recordPatch.setId(record.getId());
        recordPatch.setItemStatus(LostFoundConstants.ITEM_STATUS_STORED);
        recordPatch.setUpdatedAt(now);
        txService.cancelClaim(companyId, claim.getId(), status, patch, record.getId(), recordPatch,
                text, operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 私有辅助

    private void assertReviewerSeparation(LostFoundClaim claim, OperatorContext operator) {
        Long operatorId = operator.getOperatorId();
        if (Objects.equals(claim.getClaimantEmployeeId(), operatorId)) {
            throw new ServiceException("审核人不能是认领人本人");
        }
        if (Objects.equals(claim.getVerificationBy(), operatorId)) {
            throw new ServiceException("审核人不能是身份核验人");
        }
    }

    private LostFoundRecord requireRecord(Long companyId, Long id) {
        if (id == null) {
            throw new ServiceException("缺少失物记录ID");
        }
        LostFoundRecord current = txService.selectRecordInCompany(companyId, id);
        if (current == null) {
            throw new ServiceException("失物招领记录不存在或无权访问");
        }
        return current;
    }

    private LostFoundClaim requireClaim(Long companyId, Long claimId) {
        if (claimId == null) {
            throw new ServiceException("缺少认领申请ID");
        }
        LostFoundClaim current = txService.selectClaimInCompany(companyId, claimId);
        if (current == null) {
            throw new ServiceException("失物认领申请不存在或无权访问");
        }
        return current;
    }

    private String recordFingerprint(String action, Long companyId, Long id,
                                     LostFoundRecordUpsertRequest request) {
        List<String> parts = new ArrayList<>(Arrays.asList(BIZ_RECORD, action, str(companyId), str(id)));
        if (request != null) {
            parts.addAll(Arrays.asList(str(request.getSiteId()), trim(request.getRecordType()),
                    trim(request.getItemCategory()), trim(request.getItemName()),
                    trim(request.getItemDescription()), str(request.getFoundLocationId()),
                    trim(request.getFoundLocationSnapshot()), str(request.getFoundAt()),
                    str(request.getOwnerEmployeeId()), trim(request.getOwnerName()),
                    str(request.getRetentionUntil()), str(request.getFileRelationId()),
                    trim(request.getRemark())));
        }
        return RequestFingerprint.of(parts);
    }

    private static String normalizeRecordType(String raw) {
        String type = ValueFormats.requireText(raw, "失物类型", 20).toUpperCase();
        if (!LostFoundConstants.RECORD_TYPES.contains(type)) {
            throw new ServiceException("失物类型不正确，仅支持 FOUND/LOST");
        }
        return type;
    }

    private static String normalizeItemCategory(String raw) {
        String category = ValueFormats.requireText(raw, "物品分类", 32).toUpperCase();
        if (!LostFoundConstants.ITEM_CATEGORIES.contains(category)) {
            throw new ServiceException("物品分类不正确，仅支持 DOCUMENT/ELECTRONIC/PERSONAL_ITEM/KEY/OTHER");
        }
        return category;
    }

    private static void assertRetentionFuture(LocalDate retentionUntil) {
        if (!retentionUntil.isAfter(LocalDate.now())) {
            throw new ServiceException("保管期限截止日期必须晚于今天");
        }
    }

    private LostFoundRecordVO toRecordVO(LostFoundRecord record) {
        LostFoundRecordVO vo = new LostFoundRecordVO();
        vo.setId(ValueFormats.id(record.getId()));
        vo.setCompanyId(ValueFormats.id(record.getCompanyId()));
        vo.setSiteId(ValueFormats.id(record.getSiteId()));
        vo.setRecordNo(record.getRecordNo());
        vo.setRecordType(record.getRecordType());
        vo.setItemCategory(record.getItemCategory());
        vo.setItemName(record.getItemName());
        vo.setItemDescription(record.getItemDescription());
        vo.setFoundLocationId(ValueFormats.id(record.getFoundLocationId()));
        vo.setFoundLocationSnapshot(record.getFoundLocationSnapshot());
        vo.setFoundAt(ValueFormats.dateTime(record.getFoundAt()));
        vo.setReportedBy(ValueFormats.id(record.getReportedBy()));
        vo.setOwnerEmployeeId(ValueFormats.id(record.getOwnerEmployeeId()));
        vo.setOwnerName(record.getOwnerName());
        vo.setStorageLocationId(ValueFormats.id(record.getStorageLocationId()));
        vo.setCustodianId(ValueFormats.id(record.getCustodianId()));
        vo.setItemStatus(record.getItemStatus());
        vo.setStorageAt(ValueFormats.dateTime(record.getStorageAt()));
        vo.setRetentionUntil(record.getRetentionUntil() == null ? null : record.getRetentionUntil().toString());
        vo.setFileRelationId(ValueFormats.id(record.getFileRelationId()));
        vo.setRemark(record.getRemark());
        vo.setCreatedAt(ValueFormats.dateTime(record.getCreatedAt()));
        vo.setUpdatedAt(ValueFormats.dateTime(record.getUpdatedAt()));
        return vo;
    }

    private LostFoundClaimVO toClaimVO(LostFoundClaim claim) {
        LostFoundClaimVO vo = new LostFoundClaimVO();
        vo.setId(ValueFormats.id(claim.getId()));
        vo.setCompanyId(ValueFormats.id(claim.getCompanyId()));
        vo.setClaimNo(claim.getClaimNo());
        vo.setLostFoundId(ValueFormats.id(claim.getLostFoundId()));
        vo.setClaimantEmployeeId(ValueFormats.id(claim.getClaimantEmployeeId()));
        vo.setClaimantName(claim.getClaimantName());
        vo.setClaimantDepartmentId(ValueFormats.id(claim.getClaimantDepartmentId()));
        vo.setClaimDescription(claim.getClaimDescription());
        vo.setIdentityVerified(claim.getIdentityVerified());
        vo.setVerificationBy(ValueFormats.id(claim.getVerificationBy()));
        vo.setVerificationAt(ValueFormats.dateTime(claim.getVerificationAt()));
        vo.setClaimStatus(claim.getClaimStatus());
        vo.setReviewResult(claim.getReviewResult());
        vo.setReviewedBy(ValueFormats.id(claim.getReviewedBy()));
        vo.setReviewedAt(ValueFormats.dateTime(claim.getReviewedAt()));
        vo.setDeliveredBy(ValueFormats.id(claim.getDeliveredBy()));
        vo.setDeliveredAt(ValueFormats.dateTime(claim.getDeliveredAt()));
        vo.setClaimantConfirmed(claim.getClaimantConfirmed());
        vo.setRemark(claim.getRemark());
        vo.setCreatedAt(ValueFormats.dateTime(claim.getCreatedAt()));
        vo.setUpdatedAt(ValueFormats.dateTime(claim.getUpdatedAt()));
        return vo;
    }

    private static Long requireCompany(Long companyId) {
        if (companyId == null) {
            throw new ServiceException("缺少公司ID");
        }
        return companyId;
    }

    private static String firstNonBlank(String... values) {
        if (values == null) {
            return null;
        }
        for (String value : values) {
            if (value != null && !value.trim().isEmpty()) {
                return value.trim();
            }
        }
        return null;
    }

    private static String str(Long value) {
        return value == null ? "" : String.valueOf(value);
    }

    private static String str(Object value) {
        return value == null ? "" : String.valueOf(value);
    }

    private static String trim(String value) {
        return value == null ? "" : value.trim();
    }
}
