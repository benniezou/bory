package com.bory.eam.inspection.support;

import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.common.support.RequestFingerprint;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.function.Supplier;

/** 统一引擎写接口幂等辅助：校验 Idempotency-Key、请求指纹并记录回放结果。 */
@Component
public class InspIdempotency {

    private final IdempotencyGuard guard;
    private final InspSupport support;

    public InspIdempotency(IdempotencyGuard guard, InspSupport support) {
        this.guard = guard;
        this.support = support;
    }

    public Long execute(String businessType, String rawKey, Object body, Supplier<Long> action) {
        String key = guard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(List.of(businessType, support.toJson(body == null ? "" : body)));
        Long replay = guard.findReplayResult(businessType, key, fingerprint);
        if (replay != null) return replay;
        Long result = action.get();
        Long resultId = result == null ? 0L : result;
        guard.record(businessType, key, fingerprint, resultId, OperatorContext.current().getOperatorId());
        return resultId;
    }

    public void run(String businessType, String rawKey, Object body, Runnable action) {
        execute(businessType, rawKey, body, () -> {
            action.run();
            return 0L;
        });
    }
}
