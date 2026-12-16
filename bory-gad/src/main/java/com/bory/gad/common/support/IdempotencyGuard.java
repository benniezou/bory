package com.bory.gad.common.support;

import com.bory.common.exception.ServiceException;
import com.bory.gad.common.domain.IdempotencyRecord;
import com.bory.gad.common.mapper.IdempotencyMapper;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;

/**
 * 写操作幂等：同键同指纹重放返回原结果，同键不同指纹拒绝。
 *
 * <p>{@link #record} 必须在业务事务内调用（与业务写同生同灭）；
 * 业务失败回滚后幂等键自动释放，允许重试。
 */
@Component
public class IdempotencyGuard {

    private static final int KEY_MAX_LENGTH = 100;

    private final IdempotencyMapper idempotencyMapper;

    public IdempotencyGuard(IdempotencyMapper idempotencyMapper) {
        this.idempotencyMapper = idempotencyMapper;
    }

    public String requireKey(String value) {
        if (!StringUtils.hasText(value)) {
            throw new ServiceException("缺少幂等键（Idempotency-Key），请重新打开页面后提交");
        }
        String trimmed = value.trim();
        if (trimmed.length() > KEY_MAX_LENGTH) {
            throw new ServiceException("幂等键超长，最多 " + KEY_MAX_LENGTH + " 字符");
        }
        return trimmed;
    }

    /** @return 命中的上次结果业务主键；未命中返回 null */
    public Long findReplayResult(String businessType, String idempotencyKey, String fingerprint) {
        IdempotencyRecord existing = idempotencyMapper.selectByBusinessKey(businessType, idempotencyKey);
        if (existing == null) {
            return null;
        }
        if (fingerprint != null && fingerprint.equals(existing.getRequestFingerprint())) {
            return existing.getResultId();
        }
        throw new ServiceException("同一幂等键已用于不同的请求内容，请刷新页面后重试");
    }

    public void record(String businessType, String idempotencyKey, String fingerprint,
                       Long resultId, Long companyId, Long operatorId) {
        idempotencyMapper.insert(new IdempotencyRecord(businessType, idempotencyKey, fingerprint,
                resultId, companyId, operatorId, LocalDateTime.now()));
    }
}
