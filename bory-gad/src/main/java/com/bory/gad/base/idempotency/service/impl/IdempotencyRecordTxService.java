package com.bory.gad.base.idempotency.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.gad.base.idempotency.constants.IdempotencyRecordConstants;
import com.bory.gad.base.idempotency.domain.GadIdempotencyRecord;
import com.bory.gad.base.idempotency.mapper.GadIdempotencyRecordMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Objects;

/**
 * GAD 公共业务幂等控制写事务。
 *
 * <p>所有状态判定必须在 {@code SELECT ... FOR UPDATE} 行锁内完成，状态变更配合条件 CAS：
 * <ul>
 *   <li>占用：新键插入 PROCESSING；已存在同摘要 SUCCESS 重放、PROCESSING 拒绝重复执行、
 *       FAILED 复位为 PROCESSING 允许重试；同键不同摘要或不同业务动作拒绝；</li>
 *   <li>完成：仅 PROCESSING 可置 SUCCESS，写 businessId / responseSnapshot / completedAt；</li>
 *   <li>失败：仅 PROCESSING 可置 FAILED，清空快照并记录 errorCode / errorMessage / completedAt。</li>
 * </ul>
 */
@Service
public class IdempotencyRecordTxService {

    private static final String LABEL = "幂等记录";

    private static final String DIGEST_CONFLICT = "同一幂等键已用于不同的请求内容，请刷新页面后重试";

    private static final String ACTION_CONFLICT = "同一幂等键已用于不同的业务动作";

    private final GadIdempotencyRecordMapper recordMapper;

    public IdempotencyRecordTxService(GadIdempotencyRecordMapper recordMapper) {
        this.recordMapper = recordMapper;
    }

    // ------------------------------------------------------------ 占用

    /**
     * 占用幂等键：锁行判定后新建或按已有记录返回占用/重放/处理中结果。
     *
     * @return 占用结果（record 为当前记录，acquired 表示调用方应继续处理业务，replayed 表示直接返回原结果）
     */
    @Transactional(rollbackFor = Exception.class)
    public AcquireResult acquire(Long companyId, String idempotencyKey, String businessDomain,
                                 String businessType, String actionCode, String requestDigest,
                                 LocalDateTime expiresAt) {
        GadIdempotencyRecord existing = recordMapper.selectByCompanyKeyForUpdate(companyId,
                idempotencyKey);
        if (existing != null) {
            return handleExisting(existing, businessDomain, businessType, actionCode, requestDigest,
                    expiresAt);
        }
        LocalDateTime now = LocalDateTime.now();
        GadIdempotencyRecord row = new GadIdempotencyRecord();
        row.setCompanyId(companyId);
        row.setIdempotencyKey(idempotencyKey);
        row.setBusinessDomain(businessDomain);
        row.setBusinessType(businessType);
        row.setActionCode(actionCode);
        row.setRequestDigest(requestDigest);
        row.setProcessStatus(IdempotencyRecordConstants.STATUS_PROCESSING);
        row.setCreatedAt(now);
        row.setExpiresAt(expiresAt);
        recordMapper.insert(row);
        return new AcquireResult(row, true, false);
    }

    private AcquireResult handleExisting(GadIdempotencyRecord existing, String businessDomain,
                                         String businessType, String actionCode,
                                         String requestDigest, LocalDateTime expiresAt) {
        if (!digestMatches(existing.getRequestDigest(), requestDigest)) {
            throw new ServiceException(DIGEST_CONFLICT);
        }
        if (!Objects.equals(existing.getBusinessDomain(), businessDomain)
                || !Objects.equals(existing.getBusinessType(), businessType)
                || !Objects.equals(existing.getActionCode(), actionCode)) {
            throw new ServiceException(ACTION_CONFLICT);
        }
        String status = existing.getProcessStatus();
        if (IdempotencyRecordConstants.STATUS_SUCCESS.equals(status)) {
            return new AcquireResult(existing, false, true);
        }
        if (IdempotencyRecordConstants.STATUS_PROCESSING.equals(status)) {
            return new AcquireResult(existing, false, false);
        }
        if (IdempotencyRecordConstants.STATUS_FAILED.equals(status)) {
            int rows = recordMapper.update(null, Wrappers.<GadIdempotencyRecord>lambdaUpdate()
                    .set(GadIdempotencyRecord::getProcessStatus,
                            IdempotencyRecordConstants.STATUS_PROCESSING)
                    .set(GadIdempotencyRecord::getBusinessId, null)
                    .set(GadIdempotencyRecord::getResponseSnapshot, null)
                    .set(GadIdempotencyRecord::getErrorCode, null)
                    .set(GadIdempotencyRecord::getErrorMessage, null)
                    .set(GadIdempotencyRecord::getCompletedAt, null)
                    .set(GadIdempotencyRecord::getExpiresAt, expiresAt)
                    .eq(GadIdempotencyRecord::getId, existing.getId())
                    .eq(GadIdempotencyRecord::getProcessStatus,
                            IdempotencyRecordConstants.STATUS_FAILED));
            OptimisticLockUtils.checkUpdated(rows, LABEL);
            existing.setProcessStatus(IdempotencyRecordConstants.STATUS_PROCESSING);
            existing.setBusinessId(null);
            existing.setResponseSnapshot(null);
            existing.setErrorCode(null);
            existing.setErrorMessage(null);
            existing.setCompletedAt(null);
            existing.setExpiresAt(expiresAt);
            return new AcquireResult(existing, true, false);
        }
        throw new ServiceException("幂等记录状态异常：" + status);
    }

    // ------------------------------------------------------------ 完成 / 失败

    /** 标记处理成功：仅 PROCESSING 可完成，expiresAt 为空时保留原值。 */
    @Transactional(rollbackFor = Exception.class)
    public GadIdempotencyRecord complete(Long companyId, String idempotencyKey, String requestDigest,
                                         Long businessId, String responseSnapshot,
                                         LocalDateTime expiresAt) {
        GadIdempotencyRecord current = requireLocked(companyId, idempotencyKey, requestDigest);
        if (!IdempotencyRecordConstants.STATUS_PROCESSING.equals(current.getProcessStatus())) {
            throw new ServiceException("仅处理中的幂等记录可标记成功");
        }
        LocalDateTime now = LocalDateTime.now();
        int rows = recordMapper.update(null, Wrappers.<GadIdempotencyRecord>lambdaUpdate()
                .set(GadIdempotencyRecord::getProcessStatus,
                        IdempotencyRecordConstants.STATUS_SUCCESS)
                .set(GadIdempotencyRecord::getBusinessId, businessId)
                .set(GadIdempotencyRecord::getResponseSnapshot, responseSnapshot)
                .set(GadIdempotencyRecord::getErrorCode, null)
                .set(GadIdempotencyRecord::getErrorMessage, null)
                .set(GadIdempotencyRecord::getCompletedAt, now)
                .set(expiresAt != null, GadIdempotencyRecord::getExpiresAt, expiresAt)
                .eq(GadIdempotencyRecord::getId, current.getId())
                .eq(GadIdempotencyRecord::getProcessStatus,
                        IdempotencyRecordConstants.STATUS_PROCESSING));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        current.setProcessStatus(IdempotencyRecordConstants.STATUS_SUCCESS);
        current.setBusinessId(businessId);
        current.setResponseSnapshot(responseSnapshot);
        current.setErrorCode(null);
        current.setErrorMessage(null);
        current.setCompletedAt(now);
        if (expiresAt != null) {
            current.setExpiresAt(expiresAt);
        }
        return current;
    }

    /** 标记处理失败：仅 PROCESSING 可失败，清空结果快照并记录错误信息。 */
    @Transactional(rollbackFor = Exception.class)
    public GadIdempotencyRecord fail(Long companyId, String idempotencyKey, String requestDigest,
                                     String errorCode, String errorMessage) {
        GadIdempotencyRecord current = requireLocked(companyId, idempotencyKey, requestDigest);
        if (!IdempotencyRecordConstants.STATUS_PROCESSING.equals(current.getProcessStatus())) {
            throw new ServiceException("仅处理中的幂等记录可标记失败");
        }
        LocalDateTime now = LocalDateTime.now();
        int rows = recordMapper.update(null, Wrappers.<GadIdempotencyRecord>lambdaUpdate()
                .set(GadIdempotencyRecord::getProcessStatus,
                        IdempotencyRecordConstants.STATUS_FAILED)
                .set(GadIdempotencyRecord::getResponseSnapshot, null)
                .set(GadIdempotencyRecord::getErrorCode, errorCode)
                .set(GadIdempotencyRecord::getErrorMessage, errorMessage)
                .set(GadIdempotencyRecord::getCompletedAt, now)
                .eq(GadIdempotencyRecord::getId, current.getId())
                .eq(GadIdempotencyRecord::getProcessStatus,
                        IdempotencyRecordConstants.STATUS_PROCESSING));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        current.setProcessStatus(IdempotencyRecordConstants.STATUS_FAILED);
        current.setResponseSnapshot(null);
        current.setErrorCode(errorCode);
        current.setErrorMessage(errorMessage);
        current.setCompletedAt(now);
        return current;
    }

    // ------------------------------------------------------------ 内部

    private GadIdempotencyRecord requireLocked(Long companyId, String idempotencyKey,
                                               String requestDigest) {
        GadIdempotencyRecord current = recordMapper.selectByCompanyKeyForUpdate(companyId,
                idempotencyKey);
        if (current == null) {
            throw new ServiceException("幂等记录不存在");
        }
        if (!digestMatches(current.getRequestDigest(), requestDigest)) {
            throw new ServiceException(DIGEST_CONFLICT);
        }
        return current;
    }

    private static boolean digestMatches(String existingDigest, String requestDigest) {
        if (existingDigest == null || requestDigest == null) {
            return Objects.equals(existingDigest, requestDigest);
        }
        return existingDigest.equalsIgnoreCase(requestDigest);
    }

    /** 幂等占用结果：record + 是否本次占用 + 是否命中成功记录重放。 */
    public static final class AcquireResult {

        private final GadIdempotencyRecord record;

        private final boolean acquired;

        private final boolean replayed;

        public AcquireResult(GadIdempotencyRecord record, boolean acquired, boolean replayed) {
            this.record = record;
            this.acquired = acquired;
            this.replayed = replayed;
        }

        public GadIdempotencyRecord getRecord() {
            return record;
        }

        public boolean isAcquired() {
            return acquired;
        }

        public boolean isReplayed() {
            return replayed;
        }
    }
}
