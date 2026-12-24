package com.bory.gad.vendor.service;

/**
 * 写操作的事务元数据：幂等键、指纹、操作人。
 *
 * <p>单独成一个对象，是因为这三项与业务字段无关，
 * 却要在「幂等记录」「操作历史」两处都用到；塞进实体或 DTO 都会污染业务模型。
 */
public class VendorWriteMeta {

    public static final String BUSINESS_CREATE = "GAD_SERVICE_PROVIDER_CREATE";

    public static final String BUSINESS_UPDATE = "GAD_SERVICE_PROVIDER_UPDATE";

    /**
     * 状态动作的业务类型前缀，实际值为前缀 + 动作码
     * （GAD_SERVICE_PROVIDER_STATUS_ACTIVATE / _SUSPEND / _CLOSE）。
     *
     * <p>按动作分开而不是共用一个类型：同一个幂等键被用于「暂停」和「关闭」时，
     * 必须能被识别成不同请求，否则指纹相同就会误当成重放。
     */
    public static final String BUSINESS_STATUS_PREFIX = "GAD_SERVICE_PROVIDER_STATUS_";

    private final String businessType;

    private final String idempotencyKey;

    private final String requestFingerprint;

    private final Long operatorId;

    public VendorWriteMeta(String businessType,
                                    String idempotencyKey,
                                    String requestFingerprint,
                                    Long operatorId) {
        this.businessType = businessType;
        this.idempotencyKey = idempotencyKey;
        this.requestFingerprint = requestFingerprint;
        this.operatorId = operatorId;
    }

    public String getBusinessType() {
        return businessType;
    }

    public String getIdempotencyKey() {
        return idempotencyKey;
    }

    public String getRequestFingerprint() {
        return requestFingerprint;
    }

    public Long getOperatorId() {
        return operatorId;
    }
}
