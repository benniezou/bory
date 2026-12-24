package com.bory.gad.base.idempotency.constants;

/** GAD 公共业务幂等控制权限点。 */
public final class IdempotencyRecordPermissions {

    private IdempotencyRecordPermissions() {
    }

    public static final String LIST = "gad:base:idempotency:list";

    public static final String QUERY = "gad:base:idempotency:query";

    public static final String ACQUIRE = "gad:base:idempotency:acquire";

    public static final String COMPLETE = "gad:base:idempotency:complete";

    public static final String FAIL = "gad:base:idempotency:fail";
}
