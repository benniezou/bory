package com.bory.gad.affair.seal.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.dms.domain.enums.RelationStatus;
import com.bory.dms.domain.vo.FileRelationRecordVO;
import com.bory.gad.affair.history.constants.AffairHistoryConstants;
import com.bory.gad.affair.history.service.IAffairHistoryService;
import com.bory.gad.affair.seal.constants.SealApplicationConstants;
import com.bory.gad.affair.seal.constants.SealConstants;
import com.bory.gad.affair.seal.domain.Seal;
import com.bory.gad.affair.seal.domain.SealApplication;
import com.bory.gad.affair.seal.domain.SealApplicationDetail;
import com.bory.gad.affair.seal.domain.SealUsageRecord;
import com.bory.gad.affair.seal.dto.SealApplicationActionRequest;
import com.bory.gad.affair.seal.dto.SealApplicationDetailInput;
import com.bory.gad.affair.seal.dto.SealApplicationFileRequest;
import com.bory.gad.affair.seal.dto.SealApplicationQuery;
import com.bory.gad.affair.seal.dto.SealApplicationUpsertRequest;
import com.bory.gad.affair.seal.mapper.SealApplicationDetailMapper;
import com.bory.gad.affair.seal.mapper.SealApplicationMapper;
import com.bory.gad.affair.seal.mapper.SealHistoryQueryMapper;
import com.bory.gad.affair.seal.mapper.SealMapper;
import com.bory.gad.affair.seal.mapper.SealReferenceQueryMapper;
import com.bory.gad.affair.seal.mapper.SealUsageRecordMapper;
import com.bory.gad.affair.seal.service.ISealApplicationService;
import com.bory.gad.affair.seal.support.SealConvertSupport;
import com.bory.gad.affair.seal.support.SealFileSupport;
import com.bory.gad.affair.seal.support.SealHistorySupport;
import com.bory.gad.affair.seal.vo.SealApplicationDetailVO;
import com.bory.gad.affair.seal.vo.SealApplicationVO;
import com.bory.gad.affair.seal.vo.SealFileVO;
import com.bory.gad.affair.seal.vo.SealHistoryVO;
import com.bory.gad.affair.seal.vo.SealUsageRecordVO;
import com.bory.common.support.IdempotencyGuard;
import com.bory.common.support.OperatorContext;
import com.bory.common.support.RequestFingerprint;
import com.bory.common.support.ValueFormats;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 用印申请编排（ADM-09 V2.1）。
 *
 * <p>一申请一印章多文件明细；部门由申请人任职派生；明细独立币种与期限单位（YEAR/MONTH/DAY）；
 * 到期日自动计算并允许留痕改期；禁止审批动作与审批留痕。
 */
@Service
public class SealApplicationServiceImpl implements ISealApplicationService {

    private static final String BIZ_APP = SealApplicationConstants.BIZ_APPLICATION;

    private static final Logger log = LoggerFactory.getLogger(SealApplicationServiceImpl.class);

    private static final BigDecimal MAX_AMOUNT = new BigDecimal("9999999999999999.99");

    private static final String ACTION_ADD_FILE = "ADD_FILE";

    private static final String ACTION_REMOVE_FILE = "REMOVE_FILE";

    private final SealApplicationTxService txService;

    private final SealApplicationMapper applicationMapper;

    private final SealApplicationDetailMapper detailMapper;

    private final SealMapper sealMapper;

    private final SealUsageRecordMapper usageMapper;

    private final SealReferenceQueryMapper referenceMapper;

    private final SealHistoryQueryMapper historyQueryMapper;

    private final SealFileSupport fileSupport;

    private final IdempotencyGuard idempotencyGuard;

    private final IAffairHistoryService historyService;

    private final ObjectMapper objectMapper;

    public SealApplicationServiceImpl(SealApplicationTxService txService,
                                      SealApplicationMapper applicationMapper,
                                      SealApplicationDetailMapper detailMapper,
                                      SealMapper sealMapper,
                                      SealUsageRecordMapper usageMapper,
                                      SealReferenceQueryMapper referenceMapper,
                                      SealHistoryQueryMapper historyQueryMapper,
                                      SealFileSupport fileSupport,
                                      IdempotencyGuard idempotencyGuard,
                                      IAffairHistoryService historyService,
                                      ObjectMapper objectMapper) {
        this.txService = txService;
        this.applicationMapper = applicationMapper;
        this.detailMapper = detailMapper;
        this.sealMapper = sealMapper;
        this.usageMapper = usageMapper;
        this.referenceMapper = referenceMapper;
        this.historyQueryMapper = historyQueryMapper;
        this.fileSupport = fileSupport;
        this.idempotencyGuard = idempotencyGuard;
        this.historyService = historyService;
        this.objectMapper = objectMapper;
    }

    @Override
    public IPage<SealApplicationVO> page(SealApplicationQuery query) {
        SealApplicationQuery q = query == null ? new SealApplicationQuery() : query;
        long pageNum = q.getPageNum() <= 0L ? 1L : q.getPageNum();
        long pageSize = q.getPageSize() <= 0L ? 10L : Math.min(q.getPageSize(), 200L);
        Page<SealApplication> page = new Page<>(pageNum, pageSize);
        var wrapper = Wrappers.<SealApplication>lambdaQuery()
                .eq(StringUtils.hasText(q.getApplicationStatus()), SealApplication::getApplicationStatus,
                        upperOrNull(q.getApplicationStatus()))
                .eq(q.getSealId() != null, SealApplication::getSealId, q.getSealId())
                .eq(q.getApplicantEmployeeId() != null, SealApplication::getApplicantEmployeeId,
                        q.getApplicantEmployeeId())
                .eq(q.getDepartmentId() != null, SealApplication::getDepartmentId, q.getDepartmentId())
                .ge(q.getUseTimeFrom() != null, SealApplication::getUseTime, q.getUseTimeFrom())
                .le(q.getUseTimeTo() != null, SealApplication::getUseTime, q.getUseTimeTo())
                .orderByDesc(SealApplication::getCreatedAt)
                .orderByDesc(SealApplication::getId);
        if (StringUtils.hasText(q.getKeyword())) {
            String kw = q.getKeyword().trim();
            wrapper.and(w -> w.like(SealApplication::getApplicationNo, kw)
                    .or().like(SealApplication::getReason, kw));
        }
        IPage<SealApplication> source = applicationMapper.selectPage(page, wrapper);
        List<SealApplication> records = source.getRecords();
        Map<Long, Seal> sealMap = loadSealMap(records.stream().map(SealApplication::getSealId)
                .collect(Collectors.toList()));
        Map<Long, Integer> countMap = loadDetailCounts(records.stream().map(SealApplication::getId)
                .collect(Collectors.toList()));
        Page<SealApplicationVO> result = new Page<>(source.getCurrent(), source.getSize(), source.getTotal());
        result.setRecords(records.stream()
                .map(app -> SealConvertSupport.toApplicationVO(app, sealMap.get(app.getSealId()),
                        countMap.getOrDefault(app.getId(), 0)))
                .collect(Collectors.toList()));
        return result;
    }

    @Override
    public SealApplicationDetailVO detail(Long id) {
        SealApplication app = requireApplication(id);
        Seal seal = app.getSealId() == null ? null : sealMapper.selectById(app.getSealId());
        List<SealApplicationDetail> details = detailMapper.selectList(Wrappers.<SealApplicationDetail>lambdaQuery()
                .eq(SealApplicationDetail::getApplicationId, app.getId())
                .orderByAsc(SealApplicationDetail::getSortOrder)
                .orderByAsc(SealApplicationDetail::getId));
        List<SealUsageRecord> usages = usageMapper.selectList(Wrappers.<SealUsageRecord>lambdaQuery()
                .eq(SealUsageRecord::getApplicationId, app.getId())
                .orderByAsc(SealUsageRecord::getCreatedAt)
                .orderByAsc(SealUsageRecord::getId));
        List<FileRelationRecordVO> appFiles = fileSupport.listActive(
                SealApplicationConstants.FILE_BIZ_APPLICATION, app.getId());
        Set<Long> relationIds = new LinkedHashSet<>();
        for (SealApplicationDetail d : details) {
            if (d.getDocumentFileRelationId() != null) {
                relationIds.add(d.getDocumentFileRelationId());
            }
        }
        for (FileRelationRecordVO r : appFiles) {
            relationIds.add(r.getRelationId());
        }
        for (SealUsageRecord u : usages) {
            if (u.getUsageFileRelationId() != null) {
                relationIds.add(u.getUsageFileRelationId());
            }
        }
        Map<Long, SealFileVO> fileMap = fileSupport.toVOMapByIds(relationIds);
        SealApplicationDetailVO vo = new SealApplicationDetailVO();
        SealConvertSupport.fillApplicationVO(vo, app, seal, details.size());
        vo.setDetails(details.stream()
                .map(d -> SealConvertSupport.toDetailVO(d, fileMap.get(d.getDocumentFileRelationId())))
                .collect(Collectors.toList()));
        List<SealFileVO> appFileVOs = new ArrayList<>();
        for (FileRelationRecordVO r : appFiles) {
            SealFileVO fileVO = fileMap.get(r.getRelationId());
            if (fileVO != null) {
                appFileVOs.add(fileVO);
            }
        }
        vo.setApplicationFiles(appFileVOs);
        vo.setUsages(usages.stream()
                .map(u -> SealConvertSupport.toUsageVO(u, app, seal, fileMap.get(u.getUsageFileRelationId())))
                .collect(Collectors.toList()));
        return vo;
    }

    @Override
    public String create(SealApplicationUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = upsertFingerprint(SealApplicationConstants.ACTION_CREATE, null, request);
        Long replayed = idempotencyGuard.findReplayResult(BIZ_APP, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        Seal seal = requireActiveSeal(request.getSealId());
        Long applicantId = validateEmployee(request.getApplicantEmployeeId(), "申请人");
        Long departmentId = referenceMapper.selectEmployeeOrgId(applicantId);
        if (request.getUseTime() == null) {
            throw new ServiceException("用印时间不能为空");
        }
        String reason = ValueFormats.requireText(request.getReason(), "用印事由", 2000);
        String remark = ValueFormats.trimToNull(request.getRemark(), 1000, "备注");
        List<SealApplicationDetail> details = buildDetails(request.getDetails(), Collections.emptyMap(), true);

        SealApplication app = new SealApplication();
        app.setSealId(seal.getId());
        app.setApplicantEmployeeId(applicantId);
        app.setDepartmentId(departmentId);
        app.setUseTime(request.getUseTime());
        app.setReason(reason);
        app.setRemark(remark);
        Long appId = txService.create(app, details, operator, key, fingerprint);
        recordHistory(appId, AffairHistoryConstants.CHANGE_CREATE, null,
                snapshot(app, details, Collections.emptyList()), null, operator);
        return String.valueOf(appId);
    }

    @Override
    public void update(SealApplicationUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        String key = idempotencyGuard.requireKey(rawKey);
        if (request.getId() == null) {
            throw new ServiceException("缺少用印申请ID");
        }
        String fingerprint = upsertFingerprint(SealApplicationConstants.ACTION_UPDATE, request.getId(), request);
        if (idempotencyGuard.findReplayResult(BIZ_APP, key, fingerprint) != null) {
            return;
        }
        SealApplication current = requireApplication(request.getId());
        requireEditableDraft(current);
        Seal seal = requireActiveSeal(request.getSealId());
        Long applicantId = validateEmployee(request.getApplicantEmployeeId(), "申请人");
        Long departmentId = referenceMapper.selectEmployeeOrgId(applicantId);
        if (request.getUseTime() == null) {
            throw new ServiceException("用印时间不能为空");
        }
        String reason = ValueFormats.requireText(request.getReason(), "用印事由", 2000);
        String remark = ValueFormats.trimToNull(request.getRemark(), 1000, "备注");
        List<SealApplicationDetail> existingDetails = detailMapper.selectList(
                Wrappers.<SealApplicationDetail>lambdaQuery()
                        .eq(SealApplicationDetail::getApplicationId, current.getId())
                        .orderByAsc(SealApplicationDetail::getSortOrder)
                        .orderByAsc(SealApplicationDetail::getId));
        if (existingDetails == null) {
            existingDetails = Collections.emptyList();
        }
        Map<Long, SealApplicationDetail> existingMap = new LinkedHashMap<>();
        for (SealApplicationDetail d : existingDetails) {
            existingMap.put(d.getId(), d);
        }
        List<SealApplicationDetail> prepared = buildDetails(request.getDetails(), existingMap, false);
        Set<Long> keptIds = prepared.stream().map(SealApplicationDetail::getId).collect(Collectors.toSet());
        List<SealApplicationDetail> removed = existingDetails.stream()
                .filter(d -> !keptIds.contains(d.getId()))
                .collect(Collectors.toList());

        List<FileRelationRecordVO> applicationFiles = safeListActiveFiles(current.getId());
        SealApplication patch = new SealApplication();
        patch.setId(current.getId());
        patch.setSealId(seal.getId());
        patch.setApplicantEmployeeId(applicantId);
        patch.setDepartmentId(departmentId);
        patch.setUseTime(request.getUseTime());
        patch.setReason(reason);
        patch.setRemark(remark);
        txService.update(current, patch, prepared, new HashSet<>(existingMap.keySet()), removed,
                operator, key, fingerprint);
        Map<String, Object> before = snapshot(current, existingDetails, applicationFiles);
        Map<String, Object> after = new LinkedHashMap<>(before);
        after.put("sealId", ValueFormats.id(patch.getSealId()));
        after.put("applicantEmployeeId", ValueFormats.id(patch.getApplicantEmployeeId()));
        after.put("departmentId", ValueFormats.id(patch.getDepartmentId()));
        after.put("useTime", ValueFormats.dateTime(patch.getUseTime()));
        after.put("reason", patch.getReason());
        after.put("remark", patch.getRemark());
        after.put("details", detailSnapshots(prepared, null));
        recordHistory(current.getId(), AffairHistoryConstants.CHANGE_UPDATE, before, after, null, operator);
    }

    @Override
    public void register(Long id, SealApplicationActionRequest request, String rawKey) {
        SealApplicationActionRequest req = request == null ? new SealApplicationActionRequest() : request;
        OperatorContext operator = OperatorContext.current();
        String key = idempotencyGuard.requireKey(rawKey);
        Long appId = ValueFormats.requireId(id, "用印申请ID");
        String fingerprint = actionFingerprint(SealApplicationConstants.ACTION_REGISTER, appId, req);
        if (idempotencyGuard.findReplayResult(BIZ_APP, key, fingerprint) != null) {
            return;
        }
        SealApplication current = requireApplication(appId);
        requireStatus(current, SealApplicationConstants.APP_DRAFT, "登记");
        requireActiveSeal(current.getSealId());
        Long detailCount = detailMapper.selectCount(Wrappers.<SealApplicationDetail>lambdaQuery()
                .eq(SealApplicationDetail::getApplicationId, current.getId()));
        if (detailCount == null || detailCount <= 0L) {
            throw new ServiceException("用印申请至少需要一条文件明细才能登记");
        }
        SealUsageRecord usagePatch = buildUsagePatch(req);
        String reason = ValueFormats.trimToNull(req.getReason(), 500, "登记说明");
        txService.register(current, usagePatch, reason, operator, key, fingerprint);
        recordStatusHistory(current, SealApplicationConstants.APP_PENDING_USE,
                AffairHistoryConstants.CHANGE_SUBMIT, reason, operator);
    }

    @Override
    public void startUse(Long id, SealApplicationActionRequest request, String rawKey) {
        SealApplicationActionRequest req = request == null ? new SealApplicationActionRequest() : request;
        OperatorContext operator = OperatorContext.current();
        String key = idempotencyGuard.requireKey(rawKey);
        Long appId = ValueFormats.requireId(id, "用印申请ID");
        String fingerprint = actionFingerprint(SealApplicationConstants.ACTION_START_USE, appId, req);
        if (idempotencyGuard.findReplayResult(BIZ_APP, key, fingerprint) != null) {
            return;
        }
        SealApplication current = requireApplication(appId);
        requireStatus(current, SealApplicationConstants.APP_PENDING_USE, "开始用印");
        requireActiveSeal(current.getSealId());
        SealUsageRecord usagePatch = buildUsagePatch(req);
        String reason = ValueFormats.trimToNull(req.getReason(), 500, "开始用印说明");
        txService.startUse(current, usagePatch, reason, operator, key, fingerprint);
        recordStatusHistory(current, SealApplicationConstants.APP_IN_USE,
                AffairHistoryConstants.CHANGE_TRANSFER, reason, operator);
    }

    @Override
    public void completeUse(Long id, SealApplicationActionRequest request, String rawKey) {
        SealApplicationActionRequest req = request == null ? new SealApplicationActionRequest() : request;
        OperatorContext operator = OperatorContext.current();
        String key = idempotencyGuard.requireKey(rawKey);
        Long appId = ValueFormats.requireId(id, "用印申请ID");
        String fingerprint = actionFingerprint(SealApplicationConstants.ACTION_COMPLETE_USE, appId, req);
        if (idempotencyGuard.findReplayResult(BIZ_APP, key, fingerprint) != null) {
            return;
        }
        SealApplication current = requireApplication(appId);
        requireStatus(current, SealApplicationConstants.APP_IN_USE, "完成用印");
        SealUsageRecord usagePatch = buildUsagePatch(req);
        String reason = ValueFormats.trimToNull(req.getReason(), 500, "完成用印说明");
        txService.completeUse(current, usagePatch, reason, operator, key, fingerprint);
        recordStatusHistory(current, SealApplicationConstants.APP_COMPLETED,
                AffairHistoryConstants.CHANGE_CLOSE, reason, operator);
    }

    @Override
    public void cancel(Long id, SealApplicationActionRequest request, String rawKey) {
        SealApplicationActionRequest req = request == null ? new SealApplicationActionRequest() : request;
        OperatorContext operator = OperatorContext.current();
        String key = idempotencyGuard.requireKey(rawKey);
        Long appId = ValueFormats.requireId(id, "用印申请ID");
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ_APP, SealApplicationConstants.ACTION_CANCEL,
                str(appId), trim(req.getReason())));
        if (idempotencyGuard.findReplayResult(BIZ_APP, key, fingerprint) != null) {
            return;
        }
        SealApplication current = requireApplication(appId);
        if (!SealApplicationConstants.APP_CANCELLABLE_STATUSES.contains(current.getApplicationStatus())) {
            throw new ServiceException("当前状态不可取消用印申请："
                    + current.getApplicationStatus());
        }
        String reason = ValueFormats.trimToNull(req.getReason(), 500, "取消原因");
        txService.cancel(current, reason, operator, key, fingerprint);
        recordStatusHistory(current, SealApplicationConstants.APP_CANCELLED,
                AffairHistoryConstants.CHANGE_CANCEL, reason, operator);
    }

    @Override
    public List<SealUsageRecordVO> usages(Long id) {
        SealApplication app = requireApplication(id);
        Seal seal = app.getSealId() == null ? null : sealMapper.selectById(app.getSealId());
        List<SealUsageRecord> usages = usageMapper.selectList(Wrappers.<SealUsageRecord>lambdaQuery()
                .eq(SealUsageRecord::getApplicationId, app.getId())
                .orderByAsc(SealUsageRecord::getCreatedAt)
                .orderByAsc(SealUsageRecord::getId));
        Set<Long> relationIds = usages.stream().map(SealUsageRecord::getUsageFileRelationId)
                .filter(Objects::nonNull).collect(Collectors.toCollection(LinkedHashSet::new));
        Map<Long, SealFileVO> fileMap = fileSupport.toVOMapByIds(relationIds);
        return usages.stream()
                .map(u -> SealConvertSupport.toUsageVO(u, app, seal, fileMap.get(u.getUsageFileRelationId())))
                .collect(Collectors.toList());
    }

    @Override
    public List<SealHistoryVO> history(Long id) {
        SealApplication app = requireApplication(id);
        return SealHistorySupport.toVOList(historyQueryMapper.selectByBusiness(BIZ_APP, app.getId()));
    }

    @Override
    public String addFile(Long id, SealApplicationFileRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        String key = idempotencyGuard.requireKey(rawKey);
        Long appId = ValueFormats.requireId(id, "用印申请ID");
        Long fileId = ValueFormats.requireId(request.getFileId(), "文件ID");
        String category = StringUtils.hasText(request.getFileCategory())
                ? ValueFormats.requireText(request.getFileCategory(), "附件分类", 40).toUpperCase()
                : SealApplicationConstants.FILE_CATEGORY_DOCUMENT;
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ_APP, ACTION_ADD_FILE, str(appId),
                str(fileId), category));
        Long replayed = idempotencyGuard.findReplayResult(BIZ_APP, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        SealApplication current = requireApplication(appId);
        requireEditableDraft(current);
        fileSupport.requireUploadFile(fileId);
        List<SealApplicationDetail> detailsBefore = safeLoadDetails(current.getId());
        List<FileRelationRecordVO> filesBefore = safeListActiveFiles(current.getId());
        Map<String, Object> before = snapshot(current, detailsBefore, filesBefore);
        Long relationId = txService.addApplicationFile(current, fileId, operator, key, fingerprint);
        List<FileRelationRecordVO> filesAfter = safeListActiveFiles(current.getId());
        List<FileRelationRecordVO> mergedAfter = (filesAfter == null || filesAfter.isEmpty())
                ? filesBefore : filesAfter;
        List<FileRelationRecordVO> applicationFilesAfter = ensureAddedRelation(
                mergedAfter, current.getId(), relationId, fileId, category);
        Map<String, Object> after = snapshot(current, detailsBefore, applicationFilesAfter);
        recordHistory(appId, AffairHistoryConstants.CHANGE_UPDATE, before, after,
                "新增附件关系：relationId=" + relationId + "，fileId=" + fileId, operator);
        return String.valueOf(relationId);
    }

    @Override
    public void removeFile(Long id, SealApplicationFileRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        String key = idempotencyGuard.requireKey(rawKey);
        Long appId = ValueFormats.requireId(id, "用印申请ID");
        Long relationId = ValueFormats.requireId(request.getRelationId(), "附件关系ID");
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ_APP, ACTION_REMOVE_FILE, str(appId),
                str(relationId)));
        if (idempotencyGuard.findReplayResult(BIZ_APP, key, fingerprint) != null) {
            return;
        }
        SealApplication current = requireApplication(appId);
        requireEditableDraft(current);
        List<SealApplicationDetail> detailsBefore = safeLoadDetails(current.getId());
        FileRelationRecordVO activeRelation = safeFindActiveRelation(relationId);
        List<FileRelationRecordVO> filesBefore = ensureActiveAppRelation(
                safeListActiveFiles(current.getId()), activeRelation);
        Long fileId = findFileId(filesBefore, relationId);
        if (fileId == null && activeRelation != null) {
            fileId = activeRelation.getFileId();
        }
        Map<String, Object> before = snapshot(current, detailsBefore, filesBefore);
        txService.removeApplicationFile(current, relationId, operator, key, fingerprint);
        List<FileRelationRecordVO> filesAfter = safeListActiveFiles(current.getId());
        List<FileRelationRecordVO> baseAfter = (filesAfter == null || filesAfter.isEmpty())
                ? filesBefore : filesAfter;
        Map<String, Object> after = snapshot(current, detailsBefore, baseAfter, relationId);
        StringBuilder changeReason = new StringBuilder("移除附件关系：relationId=").append(relationId);
        if (fileId != null) {
            changeReason.append("，fileId=").append(fileId);
        }
        recordHistory(appId, AffairHistoryConstants.CHANGE_UPDATE, before, after,
                changeReason.toString(), operator);
    }

    // ------------------------------------------------------------ 业务历史留痕

    /** 状态推进类动作的历史：变更前取当前档案，变更后只覆盖状态字段（与 gad_status_log 的 from/to 同形）。 */
    private void recordStatusHistory(SealApplication current, String toStatus, String changeType,
                                     String reason, OperatorContext operator) {
        List<SealApplicationDetail> details = safeLoadDetails(current.getId());
        List<FileRelationRecordVO> files = safeListActiveFiles(current.getId());
        Map<String, Object> before = snapshot(current, details, files);
        Map<String, Object> after = new LinkedHashMap<>(before);
        after.put("applicationStatus", toStatus);
        recordHistory(current.getId(), changeType, before, after, reason, operator);
    }

    private void recordHistory(Long appId, String changeType, Map<String, Object> before,
                               Map<String, Object> after, String reason, OperatorContext operator) {
        if (historyService == null || appId == null || after == null) {
            return;
        }
        try {
            historyService.record(AffairHistoryConstants.BUSINESS_SEAL, appId, changeType,
                    before == null ? null : objectMapper.writeValueAsString(before),
                    objectMapper.writeValueAsString(after), reason,
                    operator == null ? null : operator.getOperatorId());
        } catch (Exception ex) {
            log.warn("用印申请业务历史记录失败，不阻断主流程: appId={}, changeType={}", appId, changeType, ex);
        }
    }

    private Map<String, Object> snapshot(SealApplication app, List<SealApplicationDetail> details,
                                         List<FileRelationRecordVO> applicationFiles) {
        return snapshot(app, details, applicationFiles, null);
    }

    /**
     * 用印申请历史快照：主表字段保持原有顺序与格式，补充明细与申请级附件关系摘要。
     * excludedRelationId 用于移除附件后的 after 快照：应用级附件与明细附件关系均视为已解绑。
     */
    private Map<String, Object> snapshot(SealApplication app, List<SealApplicationDetail> details,
                                         List<FileRelationRecordVO> applicationFiles,
                                         Long excludedRelationId) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("applicationNo", app.getApplicationNo());
        map.put("sealId", ValueFormats.id(app.getSealId()));
        map.put("applicantEmployeeId", ValueFormats.id(app.getApplicantEmployeeId()));
        map.put("departmentId", ValueFormats.id(app.getDepartmentId()));
        map.put("useTime", ValueFormats.dateTime(app.getUseTime()));
        map.put("reason", app.getReason());
        map.put("remark", app.getRemark());
        map.put("applicationStatus", app.getApplicationStatus());
        map.put("details", detailSnapshots(details, excludedRelationId));
        map.put("applicationFiles", fileSnapshots(applicationFiles, excludedRelationId));
        map.put("applicationFileRelationIds", fileRelationIds(applicationFiles, excludedRelationId));
        return map;
    }

    private List<Map<String, Object>> detailSnapshots(List<SealApplicationDetail> details,
                                                       Long excludedRelationId) {
        List<Map<String, Object>> result = new ArrayList<>();
        if (details == null || details.isEmpty()) {
            return result;
        }
        for (SealApplicationDetail detail : details) {
            if (detail == null) {
                continue;
            }
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", ValueFormats.id(detail.getId()));
            item.put("counterpartyName", detail.getCounterpartyName());
            item.put("documentType", detail.getDocumentType());
            item.put("documentAmount", ValueFormats.decimal(detail.getDocumentAmount()));
            item.put("currencyCode", detail.getCurrencyCode());
            item.put("startDate", dateText(detail.getStartDate()));
            item.put("contractTerm", detail.getContractTerm());
            item.put("contractTermUnit", detail.getContractTermUnit());
            item.put("expiryDate", dateText(detail.getExpiryDate()));
            item.put("expiryManualFlag", detail.getExpiryManualFlag());
            item.put("expiryOverrideReason", detail.getExpiryOverrideReason());
            item.put("expiryChangeFrom", detail.getExpiryChangeFrom());
            Long relationId = detail.getDocumentFileRelationId();
            item.put("documentFileRelationId", excludedRelationId != null && excludedRelationId.equals(relationId)
                    ? null : ValueFormats.id(relationId));
            item.put("remark", detail.getRemark());
            item.put("sortOrder", detail.getSortOrder());
            result.add(item);
        }
        return result;
    }

    private List<Map<String, Object>> fileSnapshots(List<FileRelationRecordVO> applicationFiles,
                                                     Long excludedRelationId) {
        List<Map<String, Object>> result = new ArrayList<>();
        for (FileRelationRecordVO file : sortedFiles(applicationFiles, excludedRelationId)) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("relationId", ValueFormats.id(file.getRelationId()));
            item.put("fileId", ValueFormats.id(file.getFileId()));
            item.put("attachmentType", file.getAttachmentType());
            item.put("fileCategory", file.getFileCategory());
            item.put("originalName", StringUtils.hasText(file.getOriginalName())
                    ? file.getOriginalName() : file.getAttachmentName());
            item.put("relationStatus", file.getRelationStatus());
            result.add(item);
        }
        return result;
    }

    private List<String> fileRelationIds(List<FileRelationRecordVO> applicationFiles,
                                         Long excludedRelationId) {
        List<String> result = new ArrayList<>();
        for (FileRelationRecordVO file : sortedFiles(applicationFiles, excludedRelationId)) {
            String relationId = ValueFormats.id(file.getRelationId());
            if (relationId != null && !result.contains(relationId)) {
                result.add(relationId);
            }
        }
        return result;
    }

    private List<FileRelationRecordVO> sortedFiles(List<FileRelationRecordVO> applicationFiles,
                                                    Long excludedRelationId) {
        List<FileRelationRecordVO> result = new ArrayList<>();
        if (applicationFiles != null) {
            for (FileRelationRecordVO file : applicationFiles) {
                if (file == null) {
                    continue;
                }
                if (excludedRelationId != null && excludedRelationId.equals(file.getRelationId())) {
                    continue;
                }
                result.add(file);
            }
        }
        result.sort(Comparator.comparing(FileRelationRecordVO::getRelationId,
                Comparator.nullsLast(Comparator.naturalOrder())));
        return result;
    }

    private List<FileRelationRecordVO> ensureAddedRelation(List<FileRelationRecordVO> files, Long appId,
                                                           Long relationId, Long fileId, String category) {
        List<FileRelationRecordVO> result = new ArrayList<>();
        boolean found = false;
        if (files != null) {
            for (FileRelationRecordVO file : files) {
                if (file == null) {
                    continue;
                }
                if (relationId != null && relationId.equals(file.getRelationId())) {
                    found = true;
                }
                result.add(file);
            }
        }
        if (relationId != null && !found) {
            FileRelationRecordVO added = new FileRelationRecordVO();
            added.setRelationId(relationId);
            added.setFileId(fileId);
            added.setBusinessType(SealApplicationConstants.FILE_BIZ_APPLICATION);
            added.setBusinessId(appId);
            added.setAttachmentType(SealApplicationConstants.ATTACH_SEAL_APPLICATION_ATTACHMENT);
            added.setFileCategory(category);
            added.setRelationStatus(RelationStatus.ACTIVE.name());
            result.add(added);
        }
        return result;
    }

    private List<FileRelationRecordVO> ensureActiveAppRelation(List<FileRelationRecordVO> files,
                                                               FileRelationRecordVO relation) {
        if (relation == null) {
            return files == null ? Collections.emptyList() : files;
        }
        if (StringUtils.hasText(relation.getBusinessType())
                && !SealApplicationConstants.FILE_BIZ_APPLICATION.equals(relation.getBusinessType())) {
            return files == null ? Collections.emptyList() : files;
        }
        List<FileRelationRecordVO> result = new ArrayList<>();
        boolean found = false;
        if (files != null) {
            for (FileRelationRecordVO file : files) {
                if (file == null) {
                    continue;
                }
                if (relation.getRelationId() != null
                        && relation.getRelationId().equals(file.getRelationId())) {
                    found = true;
                }
                result.add(file);
            }
        }
        if (!found) {
            result.add(relation);
        }
        return result;
    }

    private List<SealApplicationDetail> safeLoadDetails(Long appId) {
        if (detailMapper == null || appId == null) {
            return Collections.emptyList();
        }
        try {
            List<SealApplicationDetail> details = detailMapper.selectList(
                    Wrappers.<SealApplicationDetail>lambdaQuery()
                            .eq(SealApplicationDetail::getApplicationId, appId)
                            .orderByAsc(SealApplicationDetail::getSortOrder)
                            .orderByAsc(SealApplicationDetail::getId));
            return details == null ? Collections.emptyList() : details;
        } catch (Exception ex) {
            log.warn("用印申请明细快照查询失败，忽略明细: appId={}", appId, ex);
            return Collections.emptyList();
        }
    }

    private List<FileRelationRecordVO> safeListActiveFiles(Long appId) {
        if (fileSupport == null || appId == null) {
            return Collections.emptyList();
        }
        try {
            List<FileRelationRecordVO> files = fileSupport.listActive(
                    SealApplicationConstants.FILE_BIZ_APPLICATION, appId);
            return files == null ? Collections.emptyList() : files;
        } catch (Exception ex) {
            log.warn("用印申请附件关系快照查询失败，忽略附件: appId={}", appId, ex);
            return Collections.emptyList();
        }
    }

    private FileRelationRecordVO safeFindActiveRelation(Long relationId) {
        if (fileSupport == null || relationId == null) {
            return null;
        }
        try {
            return fileSupport.findActive(relationId);
        } catch (Exception ex) {
            log.warn("用印申请附件关系查询失败，忽略文件ID: relationId={}", relationId, ex);
            return null;
        }
    }

    private Long findFileId(List<FileRelationRecordVO> files, Long relationId) {
        if (files == null || relationId == null) {
            return null;
        }
        for (FileRelationRecordVO file : files) {
            if (file != null && relationId.equals(file.getRelationId())) {
                return file.getFileId();
            }
        }
        return null;
    }

    private static String dateText(LocalDate value) {
        return value == null ? null : value.toString();
    }

    // ------------------------------------------------------------ 校验与构建

    private List<SealApplicationDetail> buildDetails(List<SealApplicationDetailInput> inputs,
                                                     Map<Long, SealApplicationDetail> existingMap,
                                                     boolean creating) {
        if (inputs == null || inputs.isEmpty()) {
            throw new ServiceException("请至少填写一条文件明细");
        }
        List<SealApplicationDetail> result = new ArrayList<>();
        Set<Long> seenInputIds = new HashSet<>();
        for (int i = 0; i < inputs.size(); i++) {
            SealApplicationDetailInput input = inputs.get(i);
            String rowPrefix = "第" + (i + 1) + "条文件明细";
            if (input == null) {
                throw new ServiceException(rowPrefix + "不能为空");
            }
            SealApplicationDetail existing = null;
            Long detailId;
            if (creating) {
                if (input.getId() != null) {
                    throw new ServiceException(rowPrefix + "不允许手工指定明细ID");
                }
                if (input.getDocumentFileRelationId() != null) {
                    throw new ServiceException(rowPrefix + "请通过上传文件绑定附件");
                }
                detailId = IdWorker.getId();
            } else {
                if (input.getId() == null) {
                    if (input.getDocumentFileRelationId() != null) {
                        throw new ServiceException(rowPrefix + "请通过上传文件绑定附件");
                    }
                    detailId = IdWorker.getId();
                } else {
                    detailId = input.getId();
                    if (!seenInputIds.add(detailId)) {
                        throw new ServiceException("文件明细ID重复：" + detailId);
                    }
                    existing = existingMap.get(detailId);
                    if (existing == null) {
                        throw new ServiceException(rowPrefix + "不存在或不属于当前用印申请");
                    }
                }
            }
            SealApplicationDetail detail = buildDetail(input, existing, detailId, i, rowPrefix);
            if (creating) {
                if (input.getDocumentFileId() != null) {
                    fileSupport.requireUploadFile(input.getDocumentFileId());
                    detail.setDocumentFileId(input.getDocumentFileId());
                }
                detail.setDocumentFileRelationId(null);
            } else if (input.getDocumentFileId() != null) {
                fileSupport.requireUploadFile(input.getDocumentFileId());
                detail.setDocumentFileId(input.getDocumentFileId());
            } else if (existing != null) {
                if (input.getDocumentFileRelationId() != null) {
                    if (!input.getDocumentFileRelationId().equals(existing.getDocumentFileRelationId())) {
                        throw new ServiceException(rowPrefix + "附件关系已变化，请刷新后重试");
                    }
                    detail.setDocumentFileRelationId(existing.getDocumentFileRelationId());
                } else {
                    detail.setDocumentFileRelationId(null);
                }
                detail.setDocumentFileId(null);
            } else {
                detail.setDocumentFileRelationId(null);
                detail.setDocumentFileId(null);
            }
            result.add(detail);
        }
        return result;
    }

    private SealApplicationDetail buildDetail(SealApplicationDetailInput input, SealApplicationDetail existing,
                                               Long detailId, int index, String rowPrefix) {
        String counterpartyName = ValueFormats.requireText(input.getCounterpartyName(),
                rowPrefix + "对方名称", 255);
        String documentType = ValueFormats.requireText(input.getDocumentType(),
                rowPrefix + "文件类型", 64);
        BigDecimal amount = input.getDocumentAmount();
        if (amount == null) {
            throw new ServiceException(rowPrefix + "文件金额不能为空");
        }
        if (amount.compareTo(BigDecimal.ZERO) < 0) {
            throw new ServiceException(rowPrefix + "文件金额不能为负数");
        }
        if (amount.stripTrailingZeros().scale() > 2) {
            throw new ServiceException(rowPrefix + "文件金额最多保留 2 位小数");
        }
        if (amount.compareTo(MAX_AMOUNT) > 0) {
            throw new ServiceException(rowPrefix + "文件金额超出允许范围");
        }
        String currencyCode = ValueFormats.requireText(input.getCurrencyCode(),
                rowPrefix + "币种", 16).toUpperCase();
        if (referenceMapper.countEnabledCurrency(currencyCode) <= 0) {
            throw new ServiceException(rowPrefix + "币种不存在或未启用：" + currencyCode);
        }
        if (input.getStartDate() == null) {
            throw new ServiceException(rowPrefix + "起始日期不能为空");
        }
        Integer term = input.getContractTerm();
        if (term == null || term <= 0) {
            throw new ServiceException(rowPrefix + "合同期限必须大于 0");
        }
        if (term > 10000) {
            throw new ServiceException(rowPrefix + "合同期限超出允许范围");
        }
        String unit = ValueFormats.requireText(input.getContractTermUnit(),
                rowPrefix + "期限单位", 16).toUpperCase();
        if (!SealApplicationConstants.TERM_UNITS.contains(unit)) {
            throw new ServiceException(rowPrefix + "期限单位仅支持 YEAR/MONTH/DAY");
        }
        LocalDate autoExpiry;
        try {
            autoExpiry = SealConvertSupport.computeAutoExpiry(input.getStartDate(), term, unit);
        } catch (DateTimeException | IllegalArgumentException ex) {
            throw new ServiceException(rowPrefix + "按合同期限计算的到期日超出允许范围");
        }
        boolean manual = input.getExpiryDate() != null && !input.getExpiryDate().equals(autoExpiry);
        String overrideReason = ValueFormats.trimToNull(input.getExpiryOverrideReason(), 300, "到期日调整原因");
        if (manual && overrideReason == null) {
            throw new ServiceException(rowPrefix + "手工调整到期日必须填写调整原因");
        }
        LocalDate expiryDate = manual ? input.getExpiryDate() : autoExpiry;
        int manualFlag = manual ? 1 : 0;

        SealApplicationDetail detail = new SealApplicationDetail();
        detail.setId(detailId);
        detail.setCounterpartyName(counterpartyName);
        detail.setDocumentType(documentType);
        detail.setDocumentAmount(amount);
        detail.setCurrencyCode(currencyCode);
        detail.setStartDate(input.getStartDate());
        detail.setContractTerm(term);
        detail.setContractTermUnit(unit);
        detail.setExpiryDate(expiryDate);
        detail.setExpiryManualFlag(manualFlag);
        detail.setRemark(ValueFormats.trimToNull(input.getRemark(), 1000, "明细备注"));
        detail.setSortOrder(input.getSortOrder() == null ? index : input.getSortOrder());
        detail.setExpiryOverrideReason(null);
        detail.setExpiryChangeFrom(null);

        String logReason = null;
        String changeFrom = null;
        if (existing == null) {
            if (manualFlag == 1) {
                changeFrom = autoExpiry.toString();
                logReason = "手工调整到期日：" + overrideReason;
            }
        } else {
            boolean expiryChanged = !Objects.equals(existing.getExpiryDate(), expiryDate);
            boolean flagChanged = !Objects.equals(
                    existing.getExpiryManualFlag() == null ? 0 : existing.getExpiryManualFlag(), manualFlag);
            if (expiryChanged || flagChanged) {
                changeFrom = existing.getExpiryDate() == null ? null : existing.getExpiryDate().toString();
                if (manualFlag == 1) {
                    logReason = "手工调整到期日：" + overrideReason;
                } else if (overrideReason != null) {
                    logReason = overrideReason;
                } else if (flagChanged) {
                    logReason = "恢复按合同期限自动计算";
                } else {
                    logReason = "合同期限变更自动重算";
                }
            }
        }
        if (logReason != null) {
            detail.setExpiryChangeFrom(changeFrom);
            detail.setExpiryOverrideReason("明细[" + detailId + "] " + logReason);
        }
        return detail;
    }

    private Seal requireActiveSeal(Long sealId) {
        Long id = ValueFormats.requireId(sealId, "印章档案ID");
        Seal seal = sealMapper.selectById(id);
        if (seal == null) {
            throw new ServiceException("印章档案不存在");
        }
        if (!SealConstants.STATUS_ACTIVE.equals(seal.getSealStatus())) {
            throw new ServiceException("印章档案当前状态为 " + seal.getSealStatus()
                    + "，仅 ACTIVE 状态印章可用于用印申请");
        }
        return seal;
    }

    private Long validateEmployee(Long employeeId, String label) {
        Long id = ValueFormats.requireId(employeeId, label + "员工ID");
        if (referenceMapper.countEmployee(id) <= 0) {
            throw new ServiceException(label + "不存在");
        }
        return id;
    }

    private SealUsageRecord buildUsagePatch(SealApplicationActionRequest req) {
        if (req.getOperatorEmployeeId() != null) {
            validateEmployee(req.getOperatorEmployeeId(), "用印经办人");
        }
        if (req.getWitnessEmployeeId() != null) {
            validateEmployee(req.getWitnessEmployeeId(), "见证人");
        }
        if (req.getActualDocumentCount() != null && req.getActualDocumentCount() < 1) {
            throw new ServiceException("实际用印份数必须大于 0");
        }
        String result = null;
        if (StringUtils.hasText(req.getUsageResult())) {
            result = req.getUsageResult().trim().toUpperCase();
            if (!SealApplicationConstants.USAGE_RESULTS.contains(result)) {
                throw new ServiceException("用印结果不合法：" + result);
            }
        }
        if (req.getUsageFileId() != null) {
            fileSupport.requireUploadFile(req.getUsageFileId());
        }
        SealUsageRecord patch = new SealUsageRecord();
        patch.setUsageTime(req.getUsageTime());
        patch.setOperatorEmployeeId(req.getOperatorEmployeeId());
        patch.setWitnessEmployeeId(req.getWitnessEmployeeId());
        patch.setActualDocumentCount(req.getActualDocumentCount());
        patch.setUsageResult(result);
        patch.setUsageFileId(req.getUsageFileId());
        patch.setRemoveUsageFile(Boolean.TRUE.equals(req.getRemoveUsageFile()));
        patch.setRemark(ValueFormats.trimToNull(req.getRemark(), 1000, "用印备注"));
        return patch;
    }

    private SealApplication requireApplication(Long id) {
        Long appId = ValueFormats.requireId(id, "用印申请ID");
        SealApplication app = applicationMapper.selectOne(Wrappers.<SealApplication>lambdaQuery()
                .eq(SealApplication::getId, appId)
                .last("LIMIT 1"));
        if (app == null) {
            throw new ServiceException("用印申请不存在");
        }
        return app;
    }

    private void requireEditableDraft(SealApplication current) {
        if (!SealApplicationConstants.APP_EDITABLE_STATUSES.contains(current.getApplicationStatus())) {
            throw new ServiceException("仅草稿状态的用印申请可修改，当前状态：" + current.getApplicationStatus());
        }
    }

    private void requireStatus(SealApplication current, String expected, String actionLabel) {
        if (!expected.equals(current.getApplicationStatus())) {
            throw new ServiceException("仅 " + expected + " 状态的用印申请可" + actionLabel
                    + "，当前状态：" + current.getApplicationStatus());
        }
    }

    private Map<Long, Seal> loadSealMap(Collection<Long> sealIds) {
        List<Long> ids = sealIds == null ? Collections.emptyList()
                : sealIds.stream().filter(Objects::nonNull).distinct().collect(Collectors.toList());
        if (ids.isEmpty()) {
            return Collections.emptyMap();
        }
        List<Seal> seals = sealMapper.selectBatchIds(ids);
        Map<Long, Seal> map = new HashMap<>();
        for (Seal seal : seals) {
            map.put(seal.getId(), seal);
        }
        return map;
    }

    private Map<Long, Integer> loadDetailCounts(Collection<Long> appIds) {
        List<Long> ids = appIds == null ? Collections.emptyList()
                : appIds.stream().filter(Objects::nonNull).distinct().collect(Collectors.toList());
        if (ids.isEmpty()) {
            return Collections.emptyMap();
        }
        List<SealApplicationDetail> details = detailMapper.selectList(Wrappers.<SealApplicationDetail>lambdaQuery()
                .select(SealApplicationDetail::getApplicationId)
                .in(SealApplicationDetail::getApplicationId, ids));
        Map<Long, Integer> counts = new HashMap<>();
        for (SealApplicationDetail d : details) {
            counts.merge(d.getApplicationId(), 1, Integer::sum);
        }
        return counts;
    }

    private String upsertFingerprint(String action, Long id, SealApplicationUpsertRequest request) {
        List<String> parts = new ArrayList<>(Arrays.asList(BIZ_APP, action, str(id),
                str(request.getSealId()), str(request.getApplicantEmployeeId()),
                str(request.getUseTime()), trim(request.getReason()), trim(request.getRemark())));
        if (request.getDetails() != null) {
            for (SealApplicationDetailInput d : request.getDetails()) {
                if (d == null) {
                    parts.add("");
                    continue;
                }
                parts.addAll(Arrays.asList(str(d.getId()), trim(d.getCounterpartyName()),
                        trim(d.getDocumentType()), d.getDocumentAmount() == null ? "" : d.getDocumentAmount().toPlainString(),
                        trim(d.getCurrencyCode()), str(d.getStartDate()), str(d.getContractTerm()),
                        trim(d.getContractTermUnit()), str(d.getExpiryDate()),
                        trim(d.getExpiryOverrideReason()), str(d.getDocumentFileId()),
                        str(d.getDocumentFileRelationId()), trim(d.getRemark()), str(d.getSortOrder())));
            }
        }
        return RequestFingerprint.of(parts);
    }

    private String actionFingerprint(String action, Long appId, SealApplicationActionRequest req) {
        return RequestFingerprint.of(Arrays.asList(BIZ_APP, action, str(appId),
                trim(req.getReason()), trim(req.getRemark()), str(req.getUsageTime()),
                str(req.getOperatorEmployeeId()), str(req.getWitnessEmployeeId()),
                str(req.getActualDocumentCount()), trim(req.getUsageResult()),
                str(req.getUsageFileId()), String.valueOf(Boolean.TRUE.equals(req.getRemoveUsageFile()))));
    }

    private static String upperOrNull(String value) {
        return value == null ? null : value.trim().toUpperCase();
    }

    private static String str(Long value) {
        return value == null ? "" : String.valueOf(value);
    }

    private static String str(Integer value) {
        return value == null ? "" : String.valueOf(value);
    }

    private static String str(Object value) {
        return value == null ? "" : String.valueOf(value);
    }

    private static String trim(String value) {
        return value == null ? "" : value.trim();
    }
}
