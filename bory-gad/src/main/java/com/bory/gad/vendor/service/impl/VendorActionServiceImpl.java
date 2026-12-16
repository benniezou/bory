package com.bory.gad.vendor.service.impl;

import com.bory.common.exception.ServiceException;
import com.bory.common.utils.SecurityUtils;
import com.bory.gad.vendor.constants.VendorConstants;
import com.bory.gad.vendor.domain.Vendor;
import com.bory.gad.vendor.domain.VendorIdempotency;
import com.bory.gad.vendor.domain.VendorStatusHistory;
import com.bory.gad.vendor.dto.VendorActionRequest;
import com.bory.gad.vendor.gateway.DataPermissionGateway;
import com.bory.gad.vendor.mapper.VendorIdempotencyMapper;
import com.bory.gad.vendor.mapper.VendorMapper;
import com.bory.gad.vendor.mapper.VendorStatusHistoryMapper;
import com.bory.gad.vendor.service.IVendorActionService;
import com.bory.gad.vendor.service.VendorActionContext;
import com.bory.gad.vendor.service.VendorDataScope;
import com.bory.gad.vendor.service.VendorRequestFingerprint;
import com.bory.gad.vendor.service.VendorStatusMachine;
import com.bory.gad.vendor.service.VendorWriteMeta;
import com.bory.gad.vendor.vo.VendorActionBlockerVO;
import com.bory.gad.vendor.vo.VendorActionResultVO;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.Arrays;
import java.util.List;

/**
 * 状态动作应用服务：读档 → 状态机判定 → 业务检查 → 事务写入。
 *
 * <p>分层与本模块写服务一致：远程检查全部在事务外，事务里只有本地 SQL
 * （见 {@link VendorStatusTxService}）。
 *
 * <p>顺序不可调换：先状态机再检查器。状态机拒绝时不必去问合同模块，
 * 「已关闭的服务商不能再启用」不需要任何业务判断。
 */
@Service
public class VendorActionServiceImpl implements IVendorActionService {

    private static final int REASON_MAX_LENGTH = 500;

    private static final int IDEMPOTENCY_KEY_MAX_LENGTH = 100;

    private static final String BUSINESS_TYPE_PREFIX = VendorWriteMeta.BUSINESS_STATUS_PREFIX;

    private final VendorMapper providerMapper;

    private final VendorStatusHistoryMapper statusHistoryMapper;

    private final VendorIdempotencyMapper idempotencyMapper;

    private final VendorStatusTxService txService;

    private final VendorActionCheckService checkService;

    private final ObjectProvider<DataPermissionGateway> dataPermissionProvider;

    public VendorActionServiceImpl(VendorMapper providerMapper,
                                               VendorStatusHistoryMapper statusHistoryMapper,
                                               VendorIdempotencyMapper idempotencyMapper,
                                               VendorStatusTxService txService,
                                               VendorActionCheckService checkService,
                                               ObjectProvider<DataPermissionGateway> dataPermissionProvider) {
        this.providerMapper = providerMapper;
        this.statusHistoryMapper = statusHistoryMapper;
        this.idempotencyMapper = idempotencyMapper;
        this.txService = txService;
        this.checkService = checkService;
        this.dataPermissionProvider = dataPermissionProvider;
    }

    @Override
    public VendorActionResultVO preview(VendorActionRequest request) {
        Long providerId = requireId(request == null ? null : request.getId());
        String actionCode = requireAction(request.getActionCode());
        Long operatorId = currentOperatorId();

        VendorDataScope scope = requireWritableScope(operatorId);
        Vendor current = loadAccessible(providerId, scope);

        String targetStatus = VendorStatusMachine.targetStatus(current.getStatus(), actionCode);

        List<VendorActionBlockerVO> blockers = checkService.check(
                buildContext(current, targetStatus, actionCode));

        VendorActionResultVO result = new VendorActionResultVO();
        result.setProviderId(String.valueOf(providerId));
        result.setPreviousStatus(current.getStatus());
        result.setPreviousStatusDescription(
                VendorConstants.statusDescription(current.getStatus()));
        // 预览不改库：currentStatus 保持原状态，目标状态单独给 targetStatus
        result.setCurrentStatus(current.getStatus());
        result.setCurrentStatusDescription(
                VendorConstants.statusDescription(current.getStatus()));
        result.setTargetStatus(targetStatus);
        result.setTargetStatusDescription(
                VendorConstants.statusDescription(targetStatus));
        result.setVersion(current.getVersionNo());
        result.setBlockers(blockers);
        return result;
    }

    @Override
    public VendorActionResultVO execute(VendorActionRequest request,
                                                 String idempotencyKey) {
        if (request == null) {
            throw new ServiceException("状态变更请求不能为空");
        }
        Long providerId = requireId(request.getId());
        String actionCode = requireAction(request.getActionCode());
        String key = requireIdempotencyKey(idempotencyKey);
        String reason = trimToNull(request.getReason());
        Long operatorId = currentOperatorId();

        if (request.getVersion() == null) {
            throw new ServiceException("缺少版本号，请刷新后重试");
        }

        String businessType = BUSINESS_TYPE_PREFIX + actionCode;
        String fingerprint = fingerprint(providerId, request.getVersion(), actionCode, reason);

        VendorActionResultVO replay = findReplay(businessType, key, fingerprint);
        if (replay != null) {
            return replay;
        }

        VendorDataScope scope = requireWritableScope(operatorId);
        Vendor current = loadAccessible(providerId, scope);

        if (!request.getVersion().equals(current.getVersionNo())) {
            throw new ServiceException("服务商档案已被他人修改，请刷新后重试");
        }

        String targetStatus = VendorStatusMachine.targetStatus(current.getStatus(), actionCode);

        // 执行前再查一遍：检查结果可能已经过期，preview 的结论不能当凭证用
        List<VendorActionBlockerVO> blockers = checkService.check(
                buildContext(current, targetStatus, actionCode));
        if (!blockers.isEmpty()) {
            throw new ServiceException(blockerMessage(actionCode, blockers));
        }

        VendorWriteMeta meta =
                new VendorWriteMeta(businessType, key, fingerprint, operatorId);
        try {
            return txService.changeStatus(current, targetStatus, actionCode, reason, scope, meta);
        } catch (DuplicateKeyException ex) {
            // 并发同键：对方已提交，回读它的确切结果；否则是真冲突
            VendorActionResultVO concurrent = findReplay(businessType, key, fingerprint);
            if (concurrent != null) {
                return concurrent;
            }
            throw new ServiceException("该操作正在处理中，请刷新后确认当前状态");
        }
    }

    // ------------------------------------------------------------ 读书与权限

    private Vendor loadAccessible(Long providerId, VendorDataScope scope) {
        Vendor current = providerMapper.selectAccessibleById(providerId, scope);
        if (current == null) {
            throw new ServiceException("服务商档案不存在、已删除或无权访问");
        }
        return current;
    }

    private VendorActionContext buildContext(Vendor current,
                                                      String targetStatus,
                                                      String actionCode) {
        return new VendorActionContext(
                current.getId(),
                current.getCompanyId(),
                current.getProviderNo(),
                current.getStatus(),
                targetStatus,
                actionCode);
    }

    /**
     * 状态变更属于写操作：网关缺失或范围为空时一律拒绝，不做「单公司兜底」。
     */
    private VendorDataScope requireWritableScope(Long operatorId) {
        DataPermissionGateway gateway = dataPermissionProvider.getIfAvailable();
        if (gateway == null) {
            throw new ServiceException("数据权限服务尚未接入，暂不允许变更服务商状态");
        }
        VendorDataScope scope = gateway.getDataScope(operatorId);
        if (scope == null) {
            throw new ServiceException("数据权限服务未返回公司范围，拒绝变更状态");
        }
        return scope;
    }

    // ------------------------------------------------------------ 幂等

    private VendorActionResultVO findReplay(String businessType,
                                                     String key,
                                                     String fingerprint) {
        VendorIdempotency existing =
                idempotencyMapper.selectByBusinessKey(businessType, key);
        if (existing == null) {
            return null;
        }
        if (existing.getRequestFingerprint() == null
                || !existing.getRequestFingerprint().equals(fingerprint)) {
            throw new ServiceException("同一幂等键已用于不同的状态变更请求，请刷新页面后重试");
        }
        // 用状态历史回读，才能返回「当时那一次」的 from/to/version，
        // 而不是此刻主档上的状态（之后可能又发生了别的变更）
        VendorStatusHistory history =
                statusHistoryMapper.selectByIdempotencyKey(key);
        if (history == null) {
            throw new ServiceException("幂等记录存在但状态历史缺失，请联系管理员核对数据");
        }
        VendorActionResultVO result = new VendorActionResultVO();
        result.setProviderId(String.valueOf(history.getVendorId()));
        result.setPreviousStatus(history.getFromStatus());
        result.setPreviousStatusDescription(
                VendorConstants.statusDescription(history.getFromStatus()));
        result.setCurrentStatus(history.getToStatus());
        result.setCurrentStatusDescription(
                VendorConstants.statusDescription(history.getToStatus()));
        result.setTargetStatus(history.getToStatus());
        result.setTargetStatusDescription(
                VendorConstants.statusDescription(history.getToStatus()));
        result.setVersion(history.getAfterVersion());
        return result;
    }

    private String fingerprint(Long providerId, Integer version, String actionCode, String reason) {
        return VendorRequestFingerprint.of(Arrays.asList(
                "STATUS",
                String.valueOf(providerId),
                String.valueOf(version),
                actionCode,
                reason == null ? "" : reason));
    }

    // ------------------------------------------------------------ 基础校验

    private String blockerMessage(String actionCode, List<VendorActionBlockerVO> blockers) {
        StringBuilder builder = new StringBuilder();
        builder.append("存在阻止项，不能执行")
                .append(actionCode)
                .append("：");
        for (int i = 0; i < blockers.size(); i++) {
            if (i > 0) {
                builder.append("；");
            }
            builder.append(blockers.get(i).getMessage());
        }
        return builder.toString();
    }

    private Long requireId(Long id) {
        if (id == null || id <= 0L) {
            throw new ServiceException("服务商ID不能为空");
        }
        return id;
    }

    private String requireAction(String actionCode) {
        if (!StringUtils.hasText(actionCode)) {
            throw new ServiceException("缺少动作编码");
        }
        String trimmed = actionCode.trim();
        if (!VendorStatusMachine.isStatusAction(trimmed)) {
            throw new ServiceException("不支持的服务商动作：" + trimmed);
        }
        return trimmed;
    }

    private String requireIdempotencyKey(String value) {
        if (!StringUtils.hasText(value)) {
            throw new ServiceException("缺少幂等键（Idempotency-Key），请重新打开页面后提交");
        }
        String trimmed = value.trim();
        if (trimmed.length() > IDEMPOTENCY_KEY_MAX_LENGTH) {
            throw new ServiceException("幂等键超长，最多 " + IDEMPOTENCY_KEY_MAX_LENGTH + " 字符");
        }
        return trimmed;
    }

    private String trimToNull(String value) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        String trimmed = value.trim();
        if (trimmed.length() > REASON_MAX_LENGTH) {
            throw new ServiceException("变更原因超长，最多 " + REASON_MAX_LENGTH + " 字符");
        }
        return trimmed;
    }

    private Long currentOperatorId() {
        try {
            Long userId = SecurityUtils.getUserId();
            if (userId == null) {
                throw new ServiceException("无法确定当前操作人");
            }
            return userId;
        } catch (ServiceException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new ServiceException("无法确定当前操作人");
        }
    }
}
