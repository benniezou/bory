package com.bory.gad.base.idempotency.constants;

import java.util.Set;

/**
 * GAD-01 公共业务幂等控制常量（gad_idempotency_record，批次 01 公共基础表 / 批次 10 后端落地）。
 *
 * <p>唯一键 (company_id, idempotency_key)；处理状态 PROCESSING/SUCCESS/FAILED，
 * FAILED 允许同摘要重试复位，SUCCESS 重放原处理结果。
 */
public final class IdempotencyRecordConstants {

    private IdempotencyRecordConstants() {
    }

    /** 业务类型 / 审计 business_type。 */
    public static final String BUSINESS_TYPE = "GAD_IDEMPOTENCY_RECORD";

    public static final String STATUS_PROCESSING = "PROCESSING";

    public static final String STATUS_SUCCESS = "SUCCESS";

    public static final String STATUS_FAILED = "FAILED";

    public static final Set<String> STATUSES = Set.of(STATUS_PROCESSING, STATUS_SUCCESS,
            STATUS_FAILED);

    public static final int IDEMPOTENCY_KEY_MAX_LEN = 128;

    public static final int BUSINESS_DOMAIN_MAX_LEN = 40;

    public static final int BUSINESS_TYPE_MAX_LEN = 80;

    public static final int ACTION_CODE_MAX_LEN = 60;

    public static final int REQUEST_DIGEST_LENGTH = 64;

    public static final int ERROR_CODE_MAX_LEN = 80;

    public static final int ERROR_MESSAGE_MAX_LEN = 1000;

    public static final long DEFAULT_PAGE_NUM = 1L;

    public static final long DEFAULT_PAGE_SIZE = 10L;

    public static final long MAX_PAGE_SIZE = 200L;
}
