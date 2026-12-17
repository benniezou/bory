package com.bory.gad.base.sequence.constants;

import java.util.Set;

/**
 * GAD-01 公共编码流水常量（gad_code_sequence，批次 01 公共基础表 / 批次 10 后端落地）。
 *
 * <p>流水范围：GLOBAL 集团级（company_id 为空）或 COMPANY 公司级；流水只增不减、不回收。
 */
public final class CodeSequenceConstants {

    private CodeSequenceConstants() {
    }

    /** 业务类型 / 审计 business_type。 */
    public static final String BUSINESS_TYPE = "GAD_CODE_SEQUENCE";

    public static final String SCOPE_GLOBAL = "GLOBAL";

    public static final String SCOPE_COMPANY = "COMPANY";

    public static final Set<String> SCOPES = Set.of(SCOPE_GLOBAL, SCOPE_COMPANY);

    public static final int SEQUENCE_KEY_MAX_LEN = 80;

    public static final int SEQUENCE_SCOPE_MAX_LEN = 40;

    public static final int CODE_PREFIX_MAX_LEN = 40;

    public static final int DEFAULT_STEP_VALUE = 1;

    public static final long DEFAULT_CURRENT_VALUE = 0L;

    public static final int DEFAULT_VERSION_NO = 0;
}
