package com.bory.gad.affair.seal.service.impl;

import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.exception.ServiceException;
import com.bory.dms.domain.vo.FileRelationRecordVO;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.gad.affair.seal.constants.SealApplicationConstants;
import com.bory.gad.affair.seal.domain.SealApplication;
import com.bory.gad.affair.seal.domain.SealApplicationDetail;
import com.bory.gad.affair.seal.domain.SealUsageRecord;
import com.bory.gad.affair.seal.mapper.SealApplicationDetailMapper;
import com.bory.gad.affair.seal.mapper.SealApplicationMapper;
import com.bory.gad.affair.seal.mapper.SealUsageRecordMapper;
import com.bory.gad.affair.seal.support.SealFileSupport;
import com.bory.common.support.domain.StatusLog;
import com.bory.common.support.AuditTrail;
import com.bory.common.support.BusinessNumberGenerator;
import com.bory.common.support.IdempotencyGuard;
import com.bory.common.support.OperatorContext;
import com.bory.common.support.ValueFormats;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * 用印申请/明细/实际用印/附件关系写事务（ADM-09 V2.1）。
 *
 * <p>所有状态推进只经业务动作触发：申请 DRAFT→PENDING_USE→IN_USE→COMPLETED 或 →CANCELLED；
 * 实际用印记录独立维护 PENDING→IN_PROGRESS→COMPLETED / →CANCELLED。全部状态与到期日改期均写 gad_status_log，
 * 不写任何审批记录；CAS + 幂等键同事务落库。
 */
@Service
public class SealApplicationTxService {

    static final String BIZ_APPLICATION = SealApplicationConstants.BIZ_APPLICATION;

    static final String BIZ_USAGE = SealApplicationConstants.BIZ_USAGE;

    private static final String LABEL_APP = "用印申请";

    private static final String LABEL_DETAIL = "用印申请文件明细";

    private static final String LABEL_USAGE = "实际用印记录";

    private static final int REASON_MAX_LENGTH = 500;

    private final SealApplicationMapper applicationMapper;

    private final SealApplicationDetailMapper detailMapper;

    private final SealUsageRecordMapper usageMapper;

    private final SealFileSupport fileSupport;

    private final BusinessNumberGenerator numberGenerator;

    private final AuditTrail auditTrail;

    private final IdempotencyGuard idempotencyGuard;

    public SealApplicationTxService(SealApplicationMapper applicationMapper,
                                    SealApplicationDetailMapper detailMapper,
                                    SealUsageRecordMapper usageMapper,
                                    SealFileSupport fileSupport,
                                    BusinessNumberGenerator numberGenerator,
                                    AuditTrail auditTrail,
                                    IdempotencyGuard idempotencyGuard) {
        this.applicationMapper = applicationMapper;
        this.detailMapper = detailMapper;
        this.usageMapper = usageMapper;
        this.fileSupport = fileSupport;
        this.numberGenerator = numberGenerator;
        this.auditTrail = auditTrail;
        this.idempotencyGuard = idempotencyGuard;
    }

    // ------------------------------------------------------------ 申请主档

    @Transactional(rollbackFor = Exception.class)
    public Long create(SealApplication app, List<SealApplicationDetail> details,
                       OperatorContext operator, String key, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        app.setApplicationNo(numberGenerator.next(SealApplicationConstants.NUMBER_RULE_APPLICATION, null));
        app.setApplicationStatus(SealApplicationConstants.APP_DRAFT);
        app.setCreatedBy(operator.getOperatorId());
        app.setUpdatedBy(operator.getOperatorId());
        app.setCreatedAt(now);
        app.setUpdatedAt(now);
        try {
            applicationMapper.insert(app);
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("用印申请编号生成冲突，请重试");
        }
        auditTrail.logStatus(BIZ_APPLICATION, app.getId(), StatusLog.DIM_BUSINESS,
                null, SealApplicationConstants.APP_DRAFT, SealApplicationConstants.ACTION_CREATE, operator, null);
        persistDetails(app.getId(), details, Set.of(), operator);
        idempotencyGuard.record(BIZ_APPLICATION, key, fingerprint, app.getId(), operator.getOperatorId());
        return app.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void update(SealApplication current, SealApplication patch, List<SealApplicationDetail> details,
                       Set<Long> existingDetailIds, List<SealApplicationDetail> removedDetails,
                       OperatorContext operator, String key, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = applicationMapper.update(null, Wrappers.<SealApplication>lambdaUpdate()
                .set(SealApplication::getSealId, patch.getSealId())
                .set(SealApplication::getApplicantEmployeeId, patch.getApplicantEmployeeId())
                .set(SealApplication::getDepartmentId, patch.getDepartmentId())
                .set(SealApplication::getUseTime, patch.getUseTime())
                .set(SealApplication::getReason, patch.getReason())
                .set(SealApplication::getRemark, patch.getRemark())
                .set(SealApplication::getUpdatedBy, operator.getOperatorId())
                .set(SealApplication::getUpdatedAt, now)
                .eq(SealApplication::getId, current.getId())
                .eq(SealApplication::getApplicationStatus, SealApplicationConstants.APP_DRAFT));
        OptimisticLockUtils.checkUpdated(rows, LABEL_APP);
        auditTrail.logStatus(BIZ_APPLICATION, current.getId(), StatusLog.DIM_BUSINESS,
                SealApplicationConstants.APP_DRAFT, SealApplicationConstants.APP_DRAFT,
                SealApplicationConstants.ACTION_UPDATE, operator, null);
        if (removedDetails != null) {
            for (SealApplicationDetail removed : removedDetails) {
                if (removed == null) {
                    continue;
                }
                fileSupport.unbindByAttachmentType(SealApplicationConstants.FILE_BIZ_APPLICATION_DETAIL,
                        removed.getId(), SealApplicationConstants.ATTACH_SEAL_APPLICATION_DOCUMENT, operator);
                detailMapper.deleteById(removed.getId());
                auditTrail.logStatus(BIZ_APPLICATION, current.getId(), SealApplicationConstants.DIM_FIELD_CHANGE,
                        ValueFormats.id(removed.getId()), null,
                        SealApplicationConstants.ACTION_DETAIL_DELETE, operator,
                        truncate("删除明细[" + ValueFormats.id(removed.getId()) + "]：" + detailSummary(removed)));
            }
        }
        persistDetails(current.getId(), details, existingDetailIds, operator);
        idempotencyGuard.record(BIZ_APPLICATION, key, fingerprint, current.getId(), operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void register(SealApplication current, SealUsageRecord usageDraft, String reason,
                         OperatorContext operator, String key, String fingerprint) {
        int rows = applicationMapper.update(null, Wrappers.<SealApplication>lambdaUpdate()
                .set(SealApplication::getApplicationStatus, SealApplicationConstants.APP_PENDING_USE)
                .set(SealApplication::getUpdatedBy, operator.getOperatorId())
                .set(SealApplication::getUpdatedAt, LocalDateTime.now())
                .eq(SealApplication::getId, current.getId())
                .eq(SealApplication::getApplicationStatus, SealApplicationConstants.APP_DRAFT));
        OptimisticLockUtils.checkUpdated(rows, LABEL_APP);
        auditTrail.logStatus(BIZ_APPLICATION, current.getId(), StatusLog.DIM_BUSINESS,
                SealApplicationConstants.APP_DRAFT, SealApplicationConstants.APP_PENDING_USE,
                SealApplicationConstants.ACTION_REGISTER, operator, truncate(reason));
        createUsage(current, usageDraft, SealApplicationConstants.USAGE_PENDING,
                SealApplicationConstants.ACTION_CREATE, "用印申请登记", operator);
        idempotencyGuard.record(BIZ_APPLICATION, key, fingerprint, current.getId(), operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void startUse(SealApplication current, SealUsageRecord usagePatch, String reason,
                         OperatorContext operator, String key, String fingerprint) {
        int rows = applicationMapper.update(null, Wrappers.<SealApplication>lambdaUpdate()
                .set(SealApplication::getApplicationStatus, SealApplicationConstants.APP_IN_USE)
                .set(SealApplication::getUpdatedBy, operator.getOperatorId())
                .set(SealApplication::getUpdatedAt, LocalDateTime.now())
                .eq(SealApplication::getId, current.getId())
                .eq(SealApplication::getApplicationStatus, SealApplicationConstants.APP_PENDING_USE));
        OptimisticLockUtils.checkUpdated(rows, LABEL_APP);
        auditTrail.logStatus(BIZ_APPLICATION, current.getId(), StatusLog.DIM_BUSINESS,
                SealApplicationConstants.APP_PENDING_USE, SealApplicationConstants.APP_IN_USE,
                SealApplicationConstants.ACTION_START_USE, operator, truncate(reason));
        SealUsageRecord open = latestOpenUsage(current.getId());
        if (open != null) {
            transitionUsage(current, open, SealApplicationConstants.USAGE_IN_PROGRESS,
                    usagePatch, SealApplicationConstants.ACTION_START_USE,
                    StringUtils.hasText(reason) ? reason : "开始用印", operator);
        } else {
            createUsage(current, usagePatch, SealApplicationConstants.USAGE_IN_PROGRESS,
                    SealApplicationConstants.ACTION_START_USE,
                    StringUtils.hasText(reason) ? reason : "开始用印", operator);
        }
        idempotencyGuard.record(BIZ_APPLICATION, key, fingerprint, current.getId(), operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void completeUse(SealApplication current, SealUsageRecord usagePatch, String reason,
                            OperatorContext operator, String key, String fingerprint) {
        int rows = applicationMapper.update(null, Wrappers.<SealApplication>lambdaUpdate()
                .set(SealApplication::getApplicationStatus, SealApplicationConstants.APP_COMPLETED)
                .set(SealApplication::getUpdatedBy, operator.getOperatorId())
                .set(SealApplication::getUpdatedAt, LocalDateTime.now())
                .eq(SealApplication::getId, current.getId())
                .eq(SealApplication::getApplicationStatus, SealApplicationConstants.APP_IN_USE));
        OptimisticLockUtils.checkUpdated(rows, LABEL_APP);
        auditTrail.logStatus(BIZ_APPLICATION, current.getId(), StatusLog.DIM_BUSINESS,
                SealApplicationConstants.APP_IN_USE, SealApplicationConstants.APP_COMPLETED,
                SealApplicationConstants.ACTION_COMPLETE_USE, operator, truncate(reason));
        SealUsageRecord open = latestOpenUsage(current.getId());
        if (open != null) {
            transitionUsage(current, open, SealApplicationConstants.USAGE_COMPLETED,
                    usagePatch, SealApplicationConstants.ACTION_COMPLETE_USE,
                    StringUtils.hasText(reason) ? reason : "完成用印", operator);
        } else {
            createUsage(current, usagePatch, SealApplicationConstants.USAGE_COMPLETED,
                    SealApplicationConstants.ACTION_COMPLETE_USE,
                    StringUtils.hasText(reason) ? reason : "完成用印", operator);
        }
        idempotencyGuard.record(BIZ_APPLICATION, key, fingerprint, current.getId(), operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void cancel(SealApplication current, String reason,
                       OperatorContext operator, String key, String fingerprint) {
        int rows = applicationMapper.update(null, Wrappers.<SealApplication>lambdaUpdate()
                .set(SealApplication::getApplicationStatus, SealApplicationConstants.APP_CANCELLED)
                .set(SealApplication::getUpdatedBy, operator.getOperatorId())
                .set(SealApplication::getUpdatedAt, LocalDateTime.now())
                .eq(SealApplication::getId, current.getId())
                .eq(SealApplication::getApplicationStatus, current.getApplicationStatus()));
        OptimisticLockUtils.checkUpdated(rows, LABEL_APP);
        auditTrail.logStatus(BIZ_APPLICATION, current.getId(), StatusLog.DIM_BUSINESS,
                current.getApplicationStatus(), SealApplicationConstants.APP_CANCELLED,
                SealApplicationConstants.ACTION_CANCEL, operator, truncate(reason));
        List<SealUsageRecord> openUsages = usageMapper.selectList(Wrappers.<SealUsageRecord>lambdaQuery()
                .eq(SealUsageRecord::getApplicationId, current.getId())
                .in(SealUsageRecord::getUsageStatus, SealApplicationConstants.USAGE_PENDING,
                        SealApplicationConstants.USAGE_IN_PROGRESS));
        for (SealUsageRecord usage : openUsages) {
            int usageRows = usageMapper.update(null, Wrappers.<SealUsageRecord>lambdaUpdate()
                    .set(SealUsageRecord::getUsageStatus, SealApplicationConstants.USAGE_CANCELLED)
                    .set(SealUsageRecord::getUpdatedBy, operator.getOperatorId())
                    .set(SealUsageRecord::getUpdatedAt, LocalDateTime.now())
                    .eq(SealUsageRecord::getId, usage.getId())
                    .eq(SealUsageRecord::getUsageStatus, usage.getUsageStatus()));
            OptimisticLockUtils.checkUpdated(usageRows, LABEL_USAGE);
            auditTrail.logStatus(BIZ_USAGE, usage.getId(), StatusLog.DIM_BUSINESS,
                    usage.getUsageStatus(), SealApplicationConstants.USAGE_CANCELLED,
                    SealApplicationConstants.ACTION_CANCEL, operator,
                    truncate(StringUtils.hasText(reason) ? "随申请取消：" + reason : "随申请取消"));
        }
        idempotencyGuard.record(BIZ_APPLICATION, key, fingerprint, current.getId(), operator.getOperatorId());
    }

    // ------------------------------------------------------------ 申请级附件

    @Transactional(rollbackFor = Exception.class)
    public Long addApplicationFile(SealApplication current, Long fileId,
                                   OperatorContext operator, String key, String fingerprint) {
        Long relationId = fileSupport.bindAdditional(SealApplicationConstants.FILE_BIZ_APPLICATION,
                current.getId(), SealApplicationConstants.ATTACH_SEAL_APPLICATION_ATTACHMENT, fileId, operator);
        idempotencyGuard.record(BIZ_APPLICATION, key, fingerprint, relationId, operator.getOperatorId());
        return relationId;
    }

    @Transactional(rollbackFor = Exception.class)
    public void removeApplicationFile(SealApplication current, Long relationId,
                                      OperatorContext operator, String key, String fingerprint) {
        FileRelationRecordVO relation = fileSupport.findActive(relationId);
        if (relation == null) {
            throw new ServiceException("附件关系不存在或已移除");
        }
        if (SealApplicationConstants.FILE_BIZ_APPLICATION.equals(relation.getBusinessType())
                && current.getId().equals(relation.getBusinessId())) {
            fileSupport.unbindRelation(relationId, operator);
        } else if (SealApplicationConstants.FILE_BIZ_APPLICATION_DETAIL.equals(relation.getBusinessType())) {
            SealApplicationDetail detail = detailMapper.selectById(relation.getBusinessId());
            if (detail == null || !current.getId().equals(detail.getApplicationId())) {
                throw new ServiceException("附件不属于当前用印申请");
            }
            fileSupport.unbindRelation(relationId, operator);
            detailMapper.update(null, Wrappers.<SealApplicationDetail>lambdaUpdate()
                    .set(SealApplicationDetail::getDocumentFileRelationId, null)
                    .set(SealApplicationDetail::getUpdatedAt, LocalDateTime.now())
                    .eq(SealApplicationDetail::getId, detail.getId())
                    .eq(SealApplicationDetail::getApplicationId, current.getId()));
        } else {
            throw new ServiceException("附件不属于当前用印申请");
        }
        idempotencyGuard.record(BIZ_APPLICATION, key, fingerprint, relationId, operator.getOperatorId());
    }

    // ------------------------------------------------------------ 明细持久化

    private void persistDetails(Long applicationId, List<SealApplicationDetail> details,
                                Set<Long> existingDetailIds, OperatorContext operator) {
        if (details == null || details.isEmpty()) {
            return;
        }
        Set<Long> existingIds = existingDetailIds == null ? Set.of() : existingDetailIds;
        LocalDateTime now = LocalDateTime.now();
        for (SealApplicationDetail detail : details) {
            if (detail == null) {
                continue;
            }
            if (detail.getId() == null) {
                detail.setId(IdWorker.getId());
            }
            detail.setApplicationId(applicationId);
            boolean existing = existingIds.contains(detail.getId());
            SealApplicationDetail before = existing ? detailMapper.selectById(detail.getId()) : null;
            if (existing) {
                if (detail.getDocumentFileId() != null) {
                    Long relationId = fileSupport.bindSingle(SealApplicationConstants.FILE_BIZ_APPLICATION_DETAIL,
                            detail.getId(), SealApplicationConstants.ATTACH_SEAL_APPLICATION_DOCUMENT,
                            detail.getDocumentFileId(), operator);
                    detail.setDocumentFileRelationId(relationId);
                } else if (detail.getDocumentFileRelationId() == null) {
                    fileSupport.unbindByAttachmentType(SealApplicationConstants.FILE_BIZ_APPLICATION_DETAIL,
                            detail.getId(), SealApplicationConstants.ATTACH_SEAL_APPLICATION_DOCUMENT, operator);
                }
                int rows = detailMapper.update(null, Wrappers.<SealApplicationDetail>lambdaUpdate()
                        .set(SealApplicationDetail::getCounterpartyName, detail.getCounterpartyName())
                        .set(SealApplicationDetail::getDocumentType, detail.getDocumentType())
                        .set(SealApplicationDetail::getDocumentAmount, detail.getDocumentAmount())
                        .set(SealApplicationDetail::getCurrencyCode, detail.getCurrencyCode())
                        .set(SealApplicationDetail::getStartDate, detail.getStartDate())
                        .set(SealApplicationDetail::getContractTerm, detail.getContractTerm())
                        .set(SealApplicationDetail::getContractTermUnit, detail.getContractTermUnit())
                        .set(SealApplicationDetail::getExpiryDate, detail.getExpiryDate())
                        .set(SealApplicationDetail::getExpiryManualFlag, detail.getExpiryManualFlag())
                        .set(SealApplicationDetail::getDocumentFileRelationId, detail.getDocumentFileRelationId())
                        .set(SealApplicationDetail::getRemark, detail.getRemark())
                        .set(SealApplicationDetail::getSortOrder, detail.getSortOrder())
                        .set(SealApplicationDetail::getUpdatedAt, now)
                        .eq(SealApplicationDetail::getId, detail.getId())
                        .eq(SealApplicationDetail::getApplicationId, applicationId));
                OptimisticLockUtils.checkUpdated(rows, LABEL_DETAIL);
                logDetailAudit(applicationId, detail, before, operator);
            } else {
                detail.setDocumentFileRelationId(null);
                detail.setCreatedAt(now);
                detail.setUpdatedAt(now);
                detailMapper.insert(detail);
                if (detail.getDocumentFileId() != null) {
                    Long relationId = fileSupport.bindSingle(SealApplicationConstants.FILE_BIZ_APPLICATION_DETAIL,
                            detail.getId(), SealApplicationConstants.ATTACH_SEAL_APPLICATION_DOCUMENT,
                            detail.getDocumentFileId(), operator);
                    detailMapper.update(null, Wrappers.<SealApplicationDetail>lambdaUpdate()
                            .set(SealApplicationDetail::getDocumentFileRelationId, relationId)
                            .eq(SealApplicationDetail::getId, detail.getId())
                            .eq(SealApplicationDetail::getApplicationId, applicationId));
                    detail.setDocumentFileRelationId(relationId);
                }
                auditTrail.logStatus(BIZ_APPLICATION, applicationId, SealApplicationConstants.DIM_FIELD_CHANGE,
                        null, ValueFormats.id(detail.getId()),
                        SealApplicationConstants.ACTION_DETAIL_CREATE, operator,
                        truncate("新增明细[" + ValueFormats.id(detail.getId()) + "]：" + detailSummary(detail)));
            }
            if (detail.getExpiryOverrideReason() != null) {
                auditTrail.logStatus(BIZ_APPLICATION, applicationId, SealApplicationConstants.DIM_FIELD_CHANGE,
                        detail.getExpiryChangeFrom(), detail.getExpiryDate().toString(),
                        SealApplicationConstants.ACTION_EXPIRY_OVERRIDE, operator,
                        truncate(detail.getExpiryOverrideReason()));
            }
        }
    }

    private void logDetailAudit(Long applicationId, SealApplicationDetail detail,
                                SealApplicationDetail before, OperatorContext operator) {
        String detailId = ValueFormats.id(detail.getId());
        if (before == null) {
            auditTrail.logStatus(BIZ_APPLICATION, applicationId, SealApplicationConstants.DIM_FIELD_CHANGE,
                    detailId, detailId, SealApplicationConstants.ACTION_DETAIL_UPDATE, operator,
                    truncate("修改明细[" + detailId + "]：" + detailSummary(detail)));
            return;
        }
        String changes = detailChangeSummary(before, detail);
        if (!StringUtils.hasText(changes)) {
            return;
        }
        auditTrail.logStatus(BIZ_APPLICATION, applicationId, SealApplicationConstants.DIM_FIELD_CHANGE,
                detailId, detailId, SealApplicationConstants.ACTION_DETAIL_UPDATE, operator,
                truncate("修改明细[" + detailId + "]：" + changes));
    }

    private static String detailSummary(SealApplicationDetail detail) {
        if (detail == null) {
            return "";
        }
        return "对方=" + dash(detail.getCounterpartyName())
                + "，类型=" + dash(detail.getDocumentType())
                + "，金额=" + dash(decimalText(detail.getDocumentAmount()))
                + " " + dash(detail.getCurrencyCode())
                + "，起始日=" + dash(dateText(detail.getStartDate()))
                + "，期限=" + dash(detail.getContractTerm()) + dash(detail.getContractTermUnit())
                + "，到期日=" + dash(dateText(detail.getExpiryDate()))
                + "，手工改期=" + dash(detail.getExpiryManualFlag())
                + "，附件关系=" + dash(detail.getDocumentFileRelationId())
                + "，备注=" + dash(detail.getRemark());
    }

    private static String detailChangeSummary(SealApplicationDetail before, SealApplicationDetail after) {
        List<String> changes = new ArrayList<>();
        addChange(changes, "counterpartyName", before.getCounterpartyName(), after.getCounterpartyName());
        addChange(changes, "documentType", before.getDocumentType(), after.getDocumentType());
        addChange(changes, "documentAmount",
                decimalText(before.getDocumentAmount()), decimalText(after.getDocumentAmount()));
        addChange(changes, "currencyCode", before.getCurrencyCode(), after.getCurrencyCode());
        addChange(changes, "startDate",
                dateText(before.getStartDate()), dateText(after.getStartDate()));
        addChange(changes, "contractTerm",
                text(before.getContractTerm()), text(after.getContractTerm()));
        addChange(changes, "contractTermUnit", before.getContractTermUnit(), after.getContractTermUnit());
        addChange(changes, "expiryDate",
                dateText(before.getExpiryDate()), dateText(after.getExpiryDate()));
        addChange(changes, "expiryManualFlag",
                text(before.getExpiryManualFlag()), text(after.getExpiryManualFlag()));
        addChange(changes, "documentFileRelationId",
                text(before.getDocumentFileRelationId()), text(after.getDocumentFileRelationId()));
        addChange(changes, "remark", before.getRemark(), after.getRemark());
        addChange(changes, "sortOrder", text(before.getSortOrder()), text(after.getSortOrder()));
        return String.join("; ", changes);
    }

    private static void addChange(List<String> changes, String field, String before, String after) {
        if (Objects.equals(before, after)) {
            return;
        }
        changes.add(field + ": " + dash(before) + " -> " + dash(after));
    }

    private static String decimalText(BigDecimal value) {
        return value == null ? null : value.toPlainString();
    }

    private static String dateText(LocalDate value) {
        return value == null ? null : value.toString();
    }

    private static String text(Object value) {
        return value == null ? null : String.valueOf(value);
    }

    private static String dash(Object value) {
        return value == null ? "—" : String.valueOf(value);
    }

    // ------------------------------------------------------------ 实际用印内部

    private SealUsageRecord latestOpenUsage(Long applicationId) {
        return usageMapper.selectOne(Wrappers.<SealUsageRecord>lambdaQuery()
                .eq(SealUsageRecord::getApplicationId, applicationId)
                .in(SealUsageRecord::getUsageStatus, SealApplicationConstants.USAGE_PENDING,
                        SealApplicationConstants.USAGE_IN_PROGRESS)
                .orderByDesc(SealUsageRecord::getId)
                .last("LIMIT 1"));
    }

    private int detailCount(Long applicationId) {
        Long count = detailMapper.selectCount(Wrappers.<SealApplicationDetail>lambdaQuery()
                .eq(SealApplicationDetail::getApplicationId, applicationId));
        return count == null || count <= 0L ? 1 : count.intValue();
    }

    private void createUsage(SealApplication app, SealUsageRecord draft, String targetStatus,
                             String actionCode, String reason, OperatorContext operator) {
        LocalDateTime now = LocalDateTime.now();
        SealUsageRecord usage = new SealUsageRecord();
        usage.setId(IdWorker.getId());
        usage.setUsageNo(numberGenerator.next(SealApplicationConstants.NUMBER_RULE_USAGE, null));
        usage.setApplicationId(app.getId());
        usage.setSealId(app.getSealId());
        usage.setUsageTime(draft.getUsageTime() != null ? draft.getUsageTime()
                : (SealApplicationConstants.USAGE_PENDING.equals(targetStatus) ? null : now));
        usage.setOperatorEmployeeId(draft.getOperatorEmployeeId() != null ? draft.getOperatorEmployeeId()
                : app.getApplicantEmployeeId());
        usage.setWitnessEmployeeId(draft.getWitnessEmployeeId());
        usage.setActualDocumentCount(draft.getActualDocumentCount() != null ? draft.getActualDocumentCount()
                : detailCount(app.getId()));
        usage.setUsageResult(StringUtils.hasText(draft.getUsageResult()) ? draft.getUsageResult()
                : SealApplicationConstants.RESULT_SUCCESS);
        usage.setUsageStatus(targetStatus);
        usage.setRemark(draft.getRemark());
        usage.setCreatedBy(operator.getOperatorId());
        usage.setUpdatedBy(operator.getOperatorId());
        usage.setCreatedAt(now);
        usage.setUpdatedAt(now);
        usage.setUsageFileRelationId(null);
        try {
            usageMapper.insert(usage);
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("实际用印记录编号生成冲突，请重试");
        }
        if (draft.getUsageFileId() != null) {
            Long relationId = fileSupport.bindSingle(SealApplicationConstants.FILE_BIZ_USAGE,
                    usage.getId(), SealApplicationConstants.ATTACH_SEAL_USAGE_FILE,
                    draft.getUsageFileId(), operator);
            usageMapper.update(null, Wrappers.<SealUsageRecord>lambdaUpdate()
                    .set(SealUsageRecord::getUsageFileRelationId, relationId)
                    .eq(SealUsageRecord::getId, usage.getId()));
            usage.setUsageFileRelationId(relationId);
        }
        auditTrail.logStatus(BIZ_USAGE, usage.getId(), StatusLog.DIM_BUSINESS,
                null, targetStatus, actionCode, operator, truncate(reason));
    }

    private void transitionUsage(SealApplication app, SealUsageRecord existing, String targetStatus,
                                 SealUsageRecord patch, String actionCode, String reason,
                                 OperatorContext operator) {
        LocalDateTime now = LocalDateTime.now();
        Long finalRelationId;
        if (patch.getUsageFileId() != null) {
            finalRelationId = fileSupport.bindSingle(SealApplicationConstants.FILE_BIZ_USAGE,
                    existing.getId(), SealApplicationConstants.ATTACH_SEAL_USAGE_FILE,
                    patch.getUsageFileId(), operator);
        } else if (Boolean.TRUE.equals(patch.getRemoveUsageFile())) {
            fileSupport.unbindByAttachmentType(SealApplicationConstants.FILE_BIZ_USAGE, existing.getId(),
                    SealApplicationConstants.ATTACH_SEAL_USAGE_FILE, operator);
            finalRelationId = null;
        } else {
            finalRelationId = existing.getUsageFileRelationId();
        }
        LocalDateTime usageTime = patch.getUsageTime() != null ? patch.getUsageTime()
                : (existing.getUsageTime() != null ? existing.getUsageTime()
                : (SealApplicationConstants.USAGE_PENDING.equals(targetStatus) ? null : now));
        Long operatorEmployeeId = patch.getOperatorEmployeeId() != null ? patch.getOperatorEmployeeId()
                : (existing.getOperatorEmployeeId() != null ? existing.getOperatorEmployeeId()
                : app.getApplicantEmployeeId());
        Long witnessEmployeeId = patch.getWitnessEmployeeId() != null ? patch.getWitnessEmployeeId()
                : existing.getWitnessEmployeeId();
        Integer actualCount = patch.getActualDocumentCount() != null ? patch.getActualDocumentCount()
                : (existing.getActualDocumentCount() != null ? existing.getActualDocumentCount()
                : detailCount(app.getId()));
        String usageResult = StringUtils.hasText(patch.getUsageResult()) ? patch.getUsageResult()
                : (StringUtils.hasText(existing.getUsageResult()) ? existing.getUsageResult()
                : SealApplicationConstants.RESULT_SUCCESS);
        String remark = patch.getRemark() != null ? patch.getRemark() : existing.getRemark();
        int rows = usageMapper.update(null, Wrappers.<SealUsageRecord>lambdaUpdate()
                .set(SealUsageRecord::getUsageTime, usageTime)
                .set(SealUsageRecord::getOperatorEmployeeId, operatorEmployeeId)
                .set(SealUsageRecord::getWitnessEmployeeId, witnessEmployeeId)
                .set(SealUsageRecord::getActualDocumentCount, actualCount)
                .set(SealUsageRecord::getUsageResult, usageResult)
                .set(SealUsageRecord::getUsageStatus, targetStatus)
                .set(SealUsageRecord::getUsageFileRelationId, finalRelationId)
                .set(SealUsageRecord::getRemark, remark)
                .set(SealUsageRecord::getUpdatedBy, operator.getOperatorId())
                .set(SealUsageRecord::getUpdatedAt, now)
                .eq(SealUsageRecord::getId, existing.getId())
                .eq(SealUsageRecord::getUsageStatus, existing.getUsageStatus()));
        OptimisticLockUtils.checkUpdated(rows, LABEL_USAGE);
        auditTrail.logStatus(BIZ_USAGE, existing.getId(), StatusLog.DIM_BUSINESS,
                existing.getUsageStatus(), targetStatus, actionCode, operator, truncate(reason));
    }

    private static String truncate(String value) {
        if (value == null || value.length() <= REASON_MAX_LENGTH) {
            return value;
        }
        return value.substring(0, REASON_MAX_LENGTH);
    }
}
