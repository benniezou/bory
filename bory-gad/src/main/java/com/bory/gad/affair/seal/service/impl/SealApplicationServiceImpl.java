package com.bory.gad.affair.seal.service.impl;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.affair.history.constants.AffairHistoryConstants;
import com.bory.gad.affair.history.service.IAffairHistoryService;
import com.bory.gad.affair.seal.constants.SealApplicationConstants;
import com.bory.gad.affair.seal.constants.SealConstants;
import com.bory.gad.affair.seal.domain.Seal;
import com.bory.gad.affair.seal.domain.SealApplication;
import com.bory.gad.affair.seal.domain.SealUsageRecord;
import com.bory.gad.affair.seal.dto.SealApplicationActionRequest;
import com.bory.gad.affair.seal.dto.SealApplicationQuery;
import com.bory.gad.affair.seal.dto.SealApplicationReviewRequest;
import com.bory.gad.affair.seal.dto.SealApplicationUpsertRequest;
import com.bory.gad.affair.seal.dto.SealApplicationUseRequest;
import com.bory.gad.affair.seal.mapper.SealApplicationMapper;
import com.bory.gad.affair.seal.mapper.SealMapper;
import com.bory.gad.affair.seal.service.ISealApplicationService;
import com.bory.gad.affair.seal.vo.SealApplicationDetailVO;
import com.bory.gad.affair.seal.vo.SealApplicationVO;
import com.bory.gad.affair.seal.vo.SealUsageRecordVO;
import com.bory.gad.common.support.BusinessNumberGenerator;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.common.support.RequestFingerprint;
import com.bory.gad.common.support.ValueFormats;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import tools.jackson.databind.ObjectMapper;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 用印申请编排（gad_seal_application / gad_seal_usage_record）。
 *
 * <p>申请：DRAFT → SUBMITTED → APPROVED/REJECTED/RETURNED；RETURNED → SUBMITTED；APPROVED → USED；
 * DRAFT/SUBMITTED/APPROVED/RETURNED → CANCELLED。提交时印章必须 ACTIVE。
 * 角色分离：审核人不得为申请人或制单人；仅申请人本人可确认；实际用印操作人不得为申请人或审核人。
 * 写操作成功后尽力追加业务历史（gad_admin_affair_history），历史失败不阻断主流程。
 */
@Service
public class SealApplicationServiceImpl implements ISealApplicationService {

    private static final Logger log = LoggerFactory.getLogger(SealApplicationServiceImpl.class);

    private static final String BIZ_APP = SealApplicationTxService.BIZ_APP;

    private final SealApplicationTxService txService;

    private final SealApplicationMapper applicationMapper;

    private final SealMapper sealMapper;

    private final IdempotencyGuard idempotencyGuard;

    private final CompanyScopeResolver companyScopeResolver;

    private final BusinessNumberGenerator numberGenerator;

    private final IAffairHistoryService historyService;

    private final ObjectMapper objectMapper;

    public SealApplicationServiceImpl(SealApplicationTxService txService, SealApplicationMapper applicationMapper,
                                      SealMapper sealMapper, IdempotencyGuard idempotencyGuard,
                                      CompanyScopeResolver companyScopeResolver,
                                      BusinessNumberGenerator numberGenerator,
                                      IAffairHistoryService historyService, ObjectMapper objectMapper) {
        this.txService = txService;
        this.applicationMapper = applicationMapper;
        this.sealMapper = sealMapper;
        this.idempotencyGuard = idempotencyGuard;
        this.companyScopeResolver = companyScopeResolver;
        this.numberGenerator = numberGenerator;
        this.historyService = historyService;
        this.objectMapper = objectMapper;
    }

    // ------------------------------------------------------------ 查询

    @Override
    public IPage<SealApplicationVO> page(SealApplicationQuery query) {
        if (query == null) {
            throw new ServiceException("查询条件不能为空");
        }
        Long companyId = requireCompany(query.getCompanyId());
        long pageNum = query.getPageNum() <= 0L ? 1L : query.getPageNum();
        long pageSize = query.getPageSize() <= 0L ? 10L : Math.min(query.getPageSize(), 200L);
        Page<SealApplication> page = new Page<>(pageNum, pageSize);
        var wrapper = Wrappers.<SealApplication>lambdaQuery()
                .eq(SealApplication::getCompanyId, companyId)
                .eq(StringUtils.hasText(query.getApplicationStatus()), SealApplication::getApplicationStatus,
                        upperOrNull(query.getApplicationStatus()))
                .eq(query.getSealId() != null, SealApplication::getSealId, query.getSealId())
                .eq(query.getApplicantId() != null, SealApplication::getApplicantId, query.getApplicantId())
                .ge(query.getExpectedUseAtFrom() != null, SealApplication::getExpectedUseAt,
                        query.getExpectedUseAtFrom())
                .le(query.getExpectedUseAtTo() != null, SealApplication::getExpectedUseAt,
                        query.getExpectedUseAtTo())
                .orderByDesc(SealApplication::getCreatedAt)
                .orderByDesc(SealApplication::getId);
        if (StringUtils.hasText(query.getKeyword())) {
            String kw = query.getKeyword().trim();
            wrapper.and(w -> w.like(SealApplication::getSealApplicationNo, kw).or()
                    .like(SealApplication::getDocumentTitle, kw));
        }
        IPage<SealApplication> source = applicationMapper.selectPage(page, wrapper);
        Page<SealApplicationVO> result = new Page<>(source.getCurrent(), source.getSize(), source.getTotal());
        result.setRecords(source.getRecords().stream().map(this::toVO).collect(Collectors.toList()));
        return result;
    }

    @Override
    public SealApplicationDetailVO detail(Long companyId, Long id) {
        Long company = requireCompany(companyId);
        SealApplication application = requireApplication(company, id);
        SealApplicationDetailVO vo = new SealApplicationDetailVO();
        fillVO(vo, application);
        List<SealUsageRecord> usages = txService.listUsages(application.getId());
        vo.setUsages(usages == null ? new ArrayList<>()
                : usages.stream().map(this::toUsageVO).collect(Collectors.toList()));
        return vo;
    }

    @Override
    public List<SealUsageRecordVO> usages(Long companyId, Long id) {
        Long company = requireCompany(companyId);
        SealApplication application = requireApplication(company, id);
        List<SealUsageRecord> usages = txService.listUsages(application.getId());
        if (usages == null) {
            return new ArrayList<>();
        }
        return usages.stream().map(this::toUsageVO).collect(Collectors.toList());
    }

    // ------------------------------------------------------------ 申请维护

    @Override
    public String create(SealApplicationUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = upsertFingerprint(SealApplicationConstants.ACTION_CREATE, companyId, null, request);
        Long replayed = idempotencyGuard.findReplayResult(BIZ_APP, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        SealApplication application = new SealApplication();
        application.setCompanyId(companyId);
        applyApplicationFields(companyId, application, request);
        application.setApplicantId(operator.getOperatorId());
        application.setApplicantName(operator.getOperatorName());
        application.setApplicationStatus(SealApplicationConstants.STATUS_DRAFT);
        application.setSealApplicationNo(numberGenerator.next(SealApplicationConstants.NUMBER_APPLICATION, companyId));
        application.setCreatedBy(operator.getOperatorId());
        Long id = txService.create(application, operator, key, fingerprint);
        recordHistory(companyId, id, AffairHistoryConstants.CHANGE_CREATE, null, application, null, operator);
        return String.valueOf(id);
    }

    @Override
    public void update(SealApplicationUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        if (request.getId() == null) {
            throw new ServiceException("缺少用印申请ID");
        }
        String fingerprint = upsertFingerprint(SealApplicationConstants.ACTION_UPDATE, companyId,
                request.getId(), request);
        if (idempotencyGuard.findReplayResult(BIZ_APP, key, fingerprint) != null) {
            return;
        }
        SealApplication current = requireApplication(companyId, request.getId());
        if (!SealApplicationConstants.EDITABLE_STATUSES.contains(current.getApplicationStatus())) {
            throw new ServiceException("仅草稿或已退回的用印申请可修改，当前状态：" + current.getApplicationStatus());
        }
        SealApplication patch = new SealApplication();
        patch.setId(current.getId());
        applyApplicationFields(companyId, patch, request);
        patch.setUpdatedAt(LocalDateTime.now());
        txService.update(companyId, current, patch, operator, key, fingerprint);
        patch.setSealApplicationNo(current.getSealApplicationNo());
        patch.setApplicantId(current.getApplicantId());
        patch.setApplicationStatus(current.getApplicationStatus());
        patch.setReviewResult(current.getReviewResult());
        recordHistory(companyId, current.getId(), AffairHistoryConstants.CHANGE_UPDATE, current, patch, null, operator);
    }

    private void applyApplicationFields(Long companyId, SealApplication target, SealApplicationUpsertRequest request) {
        Long sealId = ValueFormats.requireId(request.getSealId(), "印章ID");
        requireSeal(companyId, sealId);
        target.setSealId(sealId);
        target.setDepartmentId(request.getDepartmentId());
        target.setDocumentTitle(ValueFormats.requireText(request.getDocumentTitle(), "用印文件名称", 255));
        target.setDocumentType(normalizeDocumentType(request.getDocumentType()));
        target.setDocumentCount(normalizeCount(request.getDocumentCount(), "用印份数"));
        target.setSealCount(normalizeCount(request.getSealCount(), "盖章次数"));
        target.setUsagePurpose(ValueFormats.requireText(request.getUsagePurpose(), "用印用途", 2000));
        target.setExternalParty(ValueFormats.trimToNull(request.getExternalParty(), 255, "外部单位/对象"));
        target.setExpectedUseAt(request.getExpectedUseAt());
        target.setRemark(ValueFormats.trimToNull(request.getRemark(), 1000, "备注"));
    }

    private static int normalizeCount(Integer value, String fieldName) {
        int count = value == null ? 1 : value;
        if (count < 1) {
            throw new ServiceException(fieldName + "必须大于等于 1");
        }
        return count;
    }

    // ------------------------------------------------------------ 流程动作

    @Override
    public void submit(Long companyIdRaw, Long id, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(companyIdRaw);
        Long applicationId = ValueFormats.requireId(id, "用印申请ID");
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ_APP, SealApplicationConstants.ACTION_SUBMIT,
                str(companyId), str(applicationId)));
        if (idempotencyGuard.findReplayResult(BIZ_APP, key, fingerprint) != null) {
            return;
        }
        SealApplication current = requireApplication(companyId, applicationId);
        if (!SealApplicationConstants.SUBMITTABLE_STATUSES.contains(current.getApplicationStatus())) {
            throw new ServiceException("仅草稿或已退回的用印申请可提交，当前状态：" + current.getApplicationStatus());
        }
        Seal seal = requireSeal(companyId, current.getSealId());
        if (!SealConstants.STATUS_ACTIVE.equals(seal.getSealStatus())) {
            throw new ServiceException("印章未启用，不能提交用印申请");
        }
        String fromStatus = current.getApplicationStatus();
        SealApplication patch = new SealApplication();
        patch.setApplicationStatus(SealApplicationConstants.STATUS_SUBMITTED);
        patch.setUpdatedAt(LocalDateTime.now());
        txService.transition(companyId, applicationId, fromStatus, patch,
                SealApplicationConstants.ACTION_SUBMIT, null, operator, key, fingerprint);
        patch.setSealApplicationNo(current.getSealApplicationNo());
        patch.setApplicantId(current.getApplicantId());
        patch.setReviewResult(current.getReviewResult());
        recordHistory(companyId, applicationId, AffairHistoryConstants.CHANGE_SUBMIT, current, patch, null, operator);
    }

    @Override
    public void review(Long companyIdRaw, Long id, SealApplicationReviewRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(companyIdRaw);
        Long applicationId = ValueFormats.requireId(id, "用印申请ID");
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        String decision = normalizeDecision(request.getDecision());
        String comment;
        if (SealApplicationConstants.DECISION_REJECTED.equals(decision)) {
            comment = ValueFormats.requireText(request.getComment(), "驳回意见", 1000);
        } else if (SealApplicationConstants.DECISION_RETURNED.equals(decision)) {
            comment = ValueFormats.requireText(request.getComment(), "退回意见", 1000);
        } else {
            comment = ValueFormats.trimToNull(request.getComment(), 1000, "审核意见");
        }
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ_APP, SealApplicationConstants.ACTION_REVIEW,
                str(companyId), str(applicationId), decision, str(comment)));
        if (idempotencyGuard.findReplayResult(BIZ_APP, key, fingerprint) != null) {
            return;
        }
        SealApplication current = requireApplication(companyId, applicationId);
        if (!SealApplicationConstants.STATUS_SUBMITTED.equals(current.getApplicationStatus())) {
            throw new ServiceException("仅已提交的用印申请可审核，当前状态：" + current.getApplicationStatus());
        }
        Long operatorId = operator.getOperatorId();
        if (operatorId.equals(current.getApplicantId()) || operatorId.equals(current.getCreatedBy())) {
            throw new ServiceException("审核人不能是申请人或制单人本人，请交由他人处理");
        }
        String reviewFrom = current.getReviewResult();
        LocalDateTime now = LocalDateTime.now();
        SealApplication patch = new SealApplication();
        patch.setApplicationStatus(decision);
        patch.setReviewResult(decision);
        patch.setReviewComment(comment);
        patch.setReviewedBy(operatorId);
        patch.setReviewedAt(now);
        patch.setUpdatedAt(now);
        txService.review(companyId, applicationId, current.getSealApplicationNo(),
                SealApplicationConstants.STATUS_SUBMITTED, patch, reviewFrom, decision, comment,
                SealApplicationConstants.ACTION_REVIEW, operator, key, fingerprint);
        patch.setSealApplicationNo(current.getSealApplicationNo());
        patch.setApplicantId(current.getApplicantId());
        recordHistory(companyId, applicationId, AffairHistoryConstants.CHANGE_REVIEW, current, patch, comment, operator);
    }

    @Override
    public void confirm(Long companyIdRaw, Long id, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(companyIdRaw);
        Long applicationId = ValueFormats.requireId(id, "用印申请ID");
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ_APP, SealApplicationConstants.ACTION_CONFIRM,
                str(companyId), str(applicationId)));
        if (idempotencyGuard.findReplayResult(BIZ_APP, key, fingerprint) != null) {
            return;
        }
        SealApplication current = requireApplication(companyId, applicationId);
        if (!SealApplicationConstants.STATUS_APPROVED.equals(current.getApplicationStatus())) {
            throw new ServiceException("仅审核通过的用印申请可确认，当前状态：" + current.getApplicationStatus());
        }
        if (!operator.getOperatorId().equals(current.getApplicantId())) {
            throw new ServiceException("仅申请人本人可确认用印申请");
        }
        if (current.getApplicantConfirmedAt() != null) {
            return;
        }
        LocalDateTime now = LocalDateTime.now();
        SealApplication patch = new SealApplication();
        patch.setApplicationStatus(SealApplicationConstants.STATUS_APPROVED);
        patch.setApplicantConfirmedAt(now);
        patch.setUpdatedAt(now);
        txService.transition(companyId, applicationId, SealApplicationConstants.STATUS_APPROVED, patch,
                SealApplicationConstants.ACTION_CONFIRM, null, operator, key, fingerprint);
        patch.setSealApplicationNo(current.getSealApplicationNo());
        patch.setApplicantId(current.getApplicantId());
        patch.setApplicationStatus(current.getApplicationStatus());
        patch.setReviewResult(current.getReviewResult());
        recordHistory(companyId, applicationId, AffairHistoryConstants.CHANGE_CONFIRM, current, patch, null, operator);
    }

    @Override
    public void cancel(Long companyIdRaw, Long id, SealApplicationActionRequest request, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(companyIdRaw);
        Long applicationId = ValueFormats.requireId(id, "用印申请ID");
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        String reason = ValueFormats.requireText(actionReason(request), "取消原因", 1000);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ_APP, SealApplicationConstants.ACTION_CANCEL,
                str(companyId), str(applicationId), reason));
        if (idempotencyGuard.findReplayResult(BIZ_APP, key, fingerprint) != null) {
            return;
        }
        SealApplication current = requireApplication(companyId, applicationId);
        if (!SealApplicationConstants.CANCELLABLE_STATUSES.contains(current.getApplicationStatus())) {
            throw new ServiceException("当前状态不可取消，当前状态：" + current.getApplicationStatus());
        }
        String fromStatus = current.getApplicationStatus();
        SealApplication patch = new SealApplication();
        patch.setApplicationStatus(SealApplicationConstants.STATUS_CANCELLED);
        patch.setUpdatedAt(LocalDateTime.now());
        txService.transition(companyId, applicationId, fromStatus, patch,
                SealApplicationConstants.ACTION_CANCEL, reason, operator, key, fingerprint);
        patch.setSealApplicationNo(current.getSealApplicationNo());
        patch.setApplicantId(current.getApplicantId());
        patch.setReviewResult(current.getReviewResult());
        recordHistory(companyId, applicationId, AffairHistoryConstants.CHANGE_CANCEL, current, patch, reason, operator);
    }

    @Override
    public String use(Long companyIdRaw, Long id, SealApplicationUseRequest request, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(companyIdRaw);
        Long applicationId = ValueFormats.requireId(id, "用印申请ID");
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        SealApplicationUseRequest action = request == null ? new SealApplicationUseRequest() : request;
        String usageResult = normalizeUsageResult(action.getUsageResult());
        String usageRemark = ValueFormats.trimToNull(action.getUsageRemark(), 1000, "用印说明");
        LocalDateTime usedAt = action.getUsedAt() == null ? LocalDateTime.now() : action.getUsedAt();
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ_APP, SealApplicationConstants.ACTION_USE,
                str(companyId), str(applicationId), str(action.getActualDocumentCount()),
                str(action.getActualSealCount()), str(usedAt), usageResult, str(usageRemark),
                str(action.getUsageLocationId()), str(action.getWitnessedBy()),
                str(action.getDocumentFileRelationId())));
        Long replayed = idempotencyGuard.findReplayResult(BIZ_APP, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        SealApplication current = requireApplication(companyId, applicationId);
        if (!SealApplicationConstants.STATUS_APPROVED.equals(current.getApplicationStatus())) {
            throw new ServiceException("仅审核通过的用印申请可实际用印，当前状态：" + current.getApplicationStatus());
        }
        Long operatorId = operator.getOperatorId();
        if (operatorId.equals(current.getReviewedBy())) {
            throw new ServiceException("用印操作人不能是审核人本人，请交由他人执行");
        }
        if (operatorId.equals(current.getApplicantId())) {
            throw new ServiceException("用印操作人不能是申请人本人，请交由他人执行");
        }
        SealUsageRecord usage = new SealUsageRecord();
        usage.setUsageNo(numberGenerator.next(SealApplicationConstants.NUMBER_USAGE, companyId));
        usage.setApplicationId(current.getId());
        usage.setSealId(current.getSealId());
        usage.setDocumentTitle(current.getDocumentTitle());
        usage.setActualDocumentCount(action.getActualDocumentCount() == null
                ? current.getDocumentCount() : normalizeActual(action.getActualDocumentCount(), "实际用印份数"));
        usage.setActualSealCount(action.getActualSealCount() == null
                ? current.getSealCount() : normalizeActual(action.getActualSealCount(), "实际盖章次数"));
        usage.setUsedBy(operatorId);
        usage.setWitnessedBy(action.getWitnessedBy());
        usage.setUsedAt(usedAt);
        usage.setUsageLocationId(action.getUsageLocationId());
        usage.setDocumentFileRelationId(action.getDocumentFileRelationId());
        usage.setUsageResult(usageResult);
        usage.setUsageRemark(usageRemark);
        SealApplication patch = new SealApplication();
        patch.setApplicationStatus(SealApplicationConstants.STATUS_USED);
        patch.setUpdatedAt(LocalDateTime.now());
        Long usageId = txService.use(companyId, current, patch, usage, operator, key, fingerprint);
        patch.setSealApplicationNo(current.getSealApplicationNo());
        patch.setApplicantId(current.getApplicantId());
        patch.setReviewResult(current.getReviewResult());
        recordHistory(companyId, applicationId, AffairHistoryConstants.CHANGE_CONFIRM, current, patch,
                "实际用印：" + usage.getUsageNo(), operator);
        return String.valueOf(usageId);
    }

    private static int normalizeActual(Integer value, String fieldName) {
        if (value == null || value < 1) {
            throw new ServiceException(fieldName + "必须大于等于 1");
        }
        return value;
    }

    // ------------------------------------------------------------ 内部方法

    private SealApplication requireApplication(Long companyId, Long id) {
        Long applicationId = ValueFormats.requireId(id, "用印申请ID");
        SealApplication application = txService.selectInCompany(companyId, applicationId);
        if (application == null) {
            throw new ServiceException("用印申请不存在或无权访问");
        }
        return application;
    }

    private Seal requireSeal(Long companyId, Long sealId) {
        Long id = ValueFormats.requireId(sealId, "印章ID");
        Seal seal = sealMapper.selectOne(Wrappers.<Seal>lambdaQuery()
                .eq(Seal::getId, id)
                .eq(Seal::getCompanyId, companyId)
                .last("LIMIT 1"));
        if (seal == null) {
            throw new ServiceException("印章不存在或无权访问");
        }
        return seal;
    }

    private void recordHistory(Long companyId, Long applicationId, String changeType,
                               SealApplication before, SealApplication after, String reason,
                               OperatorContext operator) {
        if (historyService == null) {
            return;
        }
        try {
            String beforeJson = before == null ? null : objectMapper.writeValueAsString(snapshot(before));
            String afterJson = objectMapper.writeValueAsString(snapshot(after));
            historyService.record(companyId, AffairHistoryConstants.BUSINESS_SEAL, applicationId, changeType,
                    beforeJson, afterJson, reason, operator.getOperatorId());
        } catch (Exception ex) {
            log.warn("用印申请业务历史记录失败，不阻断主流程: companyId={}, applicationId={}, changeType={}",
                    companyId, applicationId, changeType, ex);
        }
    }

    private static Map<String, Object> snapshot(SealApplication application) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", ValueFormats.id(application.getId()));
        map.put("sealApplicationNo", application.getSealApplicationNo());
        map.put("sealId", ValueFormats.id(application.getSealId()));
        map.put("applicantId", ValueFormats.id(application.getApplicantId()));
        map.put("documentTitle", application.getDocumentTitle());
        map.put("documentCount", application.getDocumentCount());
        map.put("sealCount", application.getSealCount());
        map.put("applicationStatus", application.getApplicationStatus());
        map.put("reviewResult", application.getReviewResult());
        map.put("reviewedBy", ValueFormats.id(application.getReviewedBy()));
        map.put("applicantConfirmedAt", ValueFormats.dateTime(application.getApplicantConfirmedAt()));
        return map;
    }

    private String upsertFingerprint(String action, Long companyId, Long id, SealApplicationUpsertRequest request) {
        return RequestFingerprint.of(Arrays.asList(BIZ_APP, action, str(companyId), str(id),
                str(request.getSealId()), str(request.getDepartmentId()), trim(request.getDocumentTitle()),
                trim(request.getDocumentType()), str(request.getDocumentCount()), str(request.getSealCount()),
                trim(request.getUsagePurpose()), str(request.getExternalParty()),
                str(request.getExpectedUseAt()), str(request.getRemark())));
    }

    private static String actionReason(SealApplicationActionRequest request) {
        if (request == null) {
            return null;
        }
        return firstNonBlank(request.getReason(), request.getComment(), request.getRemark());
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

    private static String normalizeDocumentType(String value) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        String normalized = value.trim().toUpperCase();
        if (!SealApplicationConstants.DOCUMENT_TYPES.contains(normalized)) {
            throw new ServiceException("文件类型不正确，仅支持 CONTRACT/AGREEMENT/LETTER/CERTIFICATE/OTHER");
        }
        return normalized;
    }

    private static String normalizeDecision(String value) {
        if (!StringUtils.hasText(value)) {
            throw new ServiceException("审核决定不能为空");
        }
        String normalized = value.trim().toUpperCase();
        if (!SealApplicationConstants.REVIEW_DECISIONS.contains(normalized)) {
            throw new ServiceException("审核决定不正确，仅支持 APPROVED/REJECTED/RETURNED");
        }
        return normalized;
    }

    private static String normalizeUsageResult(String value) {
        if (!StringUtils.hasText(value)) {
            return SealApplicationConstants.USAGE_RESULT_COMPLETED;
        }
        String normalized = value.trim().toUpperCase();
        if (!SealApplicationConstants.USAGE_RESULTS.contains(normalized)) {
            throw new ServiceException("用印结果不正确，仅支持 COMPLETED/VOID/ABNORMAL");
        }
        return normalized;
    }

    private SealApplicationVO toVO(SealApplication application) {
        SealApplicationVO vo = new SealApplicationVO();
        fillVO(vo, application);
        return vo;
    }

    private void fillVO(SealApplicationVO vo, SealApplication application) {
        vo.setId(ValueFormats.id(application.getId()));
        vo.setCompanyId(ValueFormats.id(application.getCompanyId()));
        vo.setSealApplicationNo(application.getSealApplicationNo());
        vo.setSealId(ValueFormats.id(application.getSealId()));
        vo.setApplicantId(ValueFormats.id(application.getApplicantId()));
        vo.setApplicantName(application.getApplicantName());
        vo.setDepartmentId(ValueFormats.id(application.getDepartmentId()));
        vo.setDocumentTitle(application.getDocumentTitle());
        vo.setDocumentType(application.getDocumentType());
        vo.setDocumentCount(application.getDocumentCount());
        vo.setSealCount(application.getSealCount());
        vo.setUsagePurpose(application.getUsagePurpose());
        vo.setExternalParty(application.getExternalParty());
        vo.setExpectedUseAt(ValueFormats.dateTime(application.getExpectedUseAt()));
        vo.setApplicationStatus(application.getApplicationStatus());
        vo.setReviewResult(application.getReviewResult());
        vo.setReviewComment(application.getReviewComment());
        vo.setReviewedBy(ValueFormats.id(application.getReviewedBy()));
        vo.setReviewedAt(ValueFormats.dateTime(application.getReviewedAt()));
        vo.setApplicantConfirmedAt(ValueFormats.dateTime(application.getApplicantConfirmedAt()));
        vo.setRemark(application.getRemark());
        vo.setCreatedBy(ValueFormats.id(application.getCreatedBy()));
        vo.setCreatedAt(ValueFormats.dateTime(application.getCreatedAt()));
        vo.setUpdatedAt(ValueFormats.dateTime(application.getUpdatedAt()));
    }

    private SealUsageRecordVO toUsageVO(SealUsageRecord usage) {
        SealUsageRecordVO vo = new SealUsageRecordVO();
        vo.setId(ValueFormats.id(usage.getId()));
        vo.setCompanyId(ValueFormats.id(usage.getCompanyId()));
        vo.setUsageNo(usage.getUsageNo());
        vo.setApplicationId(ValueFormats.id(usage.getApplicationId()));
        vo.setSealId(ValueFormats.id(usage.getSealId()));
        vo.setDocumentTitle(usage.getDocumentTitle());
        vo.setActualDocumentCount(usage.getActualDocumentCount());
        vo.setActualSealCount(usage.getActualSealCount());
        vo.setUsedBy(ValueFormats.id(usage.getUsedBy()));
        vo.setWitnessedBy(ValueFormats.id(usage.getWitnessedBy()));
        vo.setUsedAt(ValueFormats.dateTime(usage.getUsedAt()));
        vo.setUsageLocationId(ValueFormats.id(usage.getUsageLocationId()));
        vo.setDocumentFileRelationId(ValueFormats.id(usage.getDocumentFileRelationId()));
        vo.setUsageResult(usage.getUsageResult());
        vo.setUsageRemark(usage.getUsageRemark());
        vo.setCreatedAt(ValueFormats.dateTime(usage.getCreatedAt()));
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
