package com.bory.gad.vendor.service;

import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.bory.gad.vendor.constants.VendorCategoryConstants;
import com.bory.gad.vendor.domain.VendorCategoryHistory;
import com.bory.gad.vendor.mapper.VendorCategoryHistoryMapper;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

/**
 * 分类操作历史写入。
 *
 * <p>**不开事务**：历史必须和业务数据在同一个事务里提交或回滚，
 * 由调用方（`VendorCategoryTxService`）统一控制事务边界。
 * 这里自己加 `@Transactional` 会变成 REQUIRED 加入外层事务，看似无害，
 * 但只要有人从别处单独调用，就会写出一条「业务没成功但历史成功」的假记录。
 */
@Service
public class VendorCategoryAuditService {

    private final VendorCategoryHistoryMapper historyMapper;

    public VendorCategoryAuditService(
            VendorCategoryHistoryMapper historyMapper) {
        this.historyMapper = historyMapper;
    }

    public void record(Long categoryId,
                       String operationCode,
                       String description,
                       String beforeSnapshot,
                       String afterSnapshot,
                       String reason,
                       VendorCategoryOperator operator) {
        VendorCategoryHistory history = new VendorCategoryHistory();
        history.setId(IdWorker.getId());
        history.setCategoryId(categoryId);
        history.setOperationCode(operationCode);
        history.setOperationDescription(description);
        history.setBeforeSnapshot(beforeSnapshot);
        history.setAfterSnapshot(afterSnapshot);
        history.setReason(trimReason(reason));
        history.setOperatorId(operator.getOperatorId());
        history.setOperatorNameSnapshot(operator.getOperatorName());
        history.setOperatedAt(LocalDateTime.now());
        historyMapper.insertRecord(history);
    }

    /** 原因超长直接截断：审计不该因为一句备注比列还长而让整个业务操作失败。 */
    private String trimReason(String reason) {
        if (reason == null) {
            return null;
        }
        String trimmed = reason.trim();
        if (trimmed.isEmpty()) {
            return null;
        }
        return trimmed.length() > VendorCategoryConstants.REASON_MAX_LENGTH
                ? trimmed.substring(0, VendorCategoryConstants.REASON_MAX_LENGTH)
                : trimmed;
    }
}
