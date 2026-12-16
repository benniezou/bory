package com.bory.gad.vendor.service.impl;

import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.bory.common.exception.ServiceException;
import com.bory.gad.vendor.constants.VendorConstants;
import com.bory.gad.vendor.domain.Vendor;
import com.bory.gad.vendor.domain.VendorHistory;
import com.bory.gad.vendor.domain.VendorIdempotency;
import com.bory.gad.vendor.domain.VendorStatusHistory;
import com.bory.gad.vendor.mapper.VendorHistoryMapper;
import com.bory.gad.vendor.mapper.VendorIdempotencyMapper;
import com.bory.gad.vendor.mapper.VendorMapper;
import com.bory.gad.vendor.mapper.VendorStatusHistoryMapper;
import com.bory.gad.vendor.service.VendorDataScope;
import com.bory.gad.vendor.service.VendorWriteMeta;
import com.bory.gad.vendor.vo.VendorActionResultVO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * 状态变更的纯本地事务：幂等记录 → 主档条件更新 → 状态历史 → 操作历史。
 *
 * <p>两处历史都要写，不是冗余：
 * <ul>
 *   <li>{@code status_history} 是状态机视角的账（from → to、前后版本、幂等键），
 *       受唯一键保护，是「这次状态变更只发生一次」的证据；</li>
 *   <li>{@code history} 是业务操作视角的账，和其他编辑行为排在同一条时间线上，
 *       前端「操作记录」页签只读它。</li>
 * </ul>
 *
 * <p>四条语句同事务：状态历史写失败 → 主档状态回滚；操作历史写失败 → 前两者一起回滚。
 */
@Service
public class VendorStatusTxService {

    private final VendorMapper providerMapper;

    private final VendorStatusHistoryMapper statusHistoryMapper;

    private final VendorHistoryMapper historyMapper;

    private final VendorIdempotencyMapper idempotencyMapper;

    public VendorStatusTxService(VendorMapper providerMapper,
                                             VendorStatusHistoryMapper statusHistoryMapper,
                                             VendorHistoryMapper historyMapper,
                                             VendorIdempotencyMapper idempotencyMapper) {
        this.providerMapper = providerMapper;
        this.statusHistoryMapper = statusHistoryMapper;
        this.historyMapper = historyMapper;
        this.idempotencyMapper = idempotencyMapper;
    }

    @Transactional(rollbackFor = Exception.class)
    public VendorActionResultVO changeStatus(Vendor current,
                                                      String targetStatus,
                                                      String actionCode,
                                                      String reason,
                                                      VendorDataScope scope,
                                                      VendorWriteMeta meta) {
        LocalDateTime now = LocalDateTime.now();
        String fromStatus = current.getStatus();
        int beforeVersion = current.getVersionNo() == null ? 0 : current.getVersionNo();

        insertIdempotencyRecord(meta, current.getId());

        int affected = providerMapper.updateStatusWithVersion(
                current.getId(),
                current.getVersionNo(),
                fromStatus,
                targetStatus,
                reason,
                meta.getOperatorId(),
                now,
                scope);
        if (affected != 1) {
            throw new ServiceException("服务商状态已被变更或档案已被修改，请刷新后重试");
        }

        VendorStatusHistory statusHistory = new VendorStatusHistory();
        statusHistory.setId(IdWorker.getId());
        statusHistory.setVendorId(current.getId());
        statusHistory.setFromStatus(fromStatus);
        statusHistory.setToStatus(targetStatus);
        statusHistory.setActionCode(actionCode);
        statusHistory.setReason(reason);
        statusHistory.setBeforeVersion(beforeVersion);
        statusHistory.setAfterVersion(beforeVersion + 1);
        statusHistory.setIdempotencyKey(meta.getIdempotencyKey());
        statusHistory.setOperatorId(meta.getOperatorId());
        statusHistory.setOperatedAt(now);
        statusHistoryMapper.insertRecord(statusHistory);

        VendorHistory history = new VendorHistory();
        history.setId(IdWorker.getId());
        history.setVendorId(current.getId());
        history.setOperationType(operationCodeOf(actionCode));
        history.setOperationCode(operationCodeOf(actionCode));
        history.setOperationDescription("状态变更：" + VendorConstants.statusDescription(fromStatus)
                + " → " + VendorConstants.statusDescription(targetStatus));
        history.setBeforeSnapshot("{\"status\":\"" + fromStatus
                + "\",\"versionNo\":" + beforeVersion + "}");
        history.setAfterSnapshot("{\"status\":\"" + targetStatus
                + "\",\"versionNo\":" + (beforeVersion + 1) + "}");
        history.setIdempotencyKey(meta.getIdempotencyKey());
        history.setOperatorId(meta.getOperatorId());
        history.setOperatedAt(now);
        historyMapper.insertRecord(history);

        VendorActionResultVO result = new VendorActionResultVO();
        result.setProviderId(String.valueOf(current.getId()));
        result.setPreviousStatus(fromStatus);
        result.setPreviousStatusDescription(VendorConstants.statusDescription(fromStatus));
        result.setCurrentStatus(targetStatus);
        result.setCurrentStatusDescription(VendorConstants.statusDescription(targetStatus));
        result.setTargetStatus(targetStatus);
        result.setTargetStatusDescription(VendorConstants.statusDescription(targetStatus));
        result.setVersion(beforeVersion + 1);
        return result;
    }

    private void insertIdempotencyRecord(VendorWriteMeta meta, Long providerId) {
        VendorIdempotency record = new VendorIdempotency();
        record.setId(IdWorker.getId());
        record.setBusinessType(meta.getBusinessType());
        record.setIdempotencyKey(meta.getIdempotencyKey());
        record.setRequestFingerprint(meta.getRequestFingerprint());
        record.setResultId(providerId);
        record.setCreatedAt(LocalDateTime.now());
        idempotencyMapper.insert(record);
    }

    /** 动作码 → 操作历史编码。两者词表不同：动作是「做什么」，操作是「发生了什么」。 */
    private String operationCodeOf(String actionCode) {
        if (VendorConstants.ACTION_ACTIVATE.equals(actionCode)) {
            return VendorConstants.OPERATION_ACTIVATED;
        }
        if (VendorConstants.ACTION_SUSPEND.equals(actionCode)) {
            return VendorConstants.OPERATION_SUSPENDED;
        }
        if (VendorConstants.ACTION_CLOSE.equals(actionCode)) {
            return VendorConstants.OPERATION_CLOSED;
        }
        return actionCode;
    }
}
