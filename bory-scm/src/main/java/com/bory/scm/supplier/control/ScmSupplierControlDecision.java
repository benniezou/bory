package com.bory.scm.supplier.control;

/**
 * SCM 供应商控制决策（N-226-02 §4 五态契约）。
 *
 * <p>消费方（采购/委外闸门）处理口径：
 * NOT_BLOCKED 放行；BLOCKED 拒绝并展示 reason；LEGACY_ONLY 沿用旧主档闸门；
 * MAPPING_PENDING 记告警并沿用旧闸门；MAPPING_MISSING 报错阻断，
 * 不得当作「未受限」静默放行（发版窗口切换前可先观测告警）。</p>
 */
public enum ScmSupplierControlDecision
{
    /** SCM 已接管，无生效暂停/业务限制 */
    NOT_BLOCKED,
    /** SCM 已接管，存在生效暂停或匹配业务限制 */
    BLOCKED,
    /** 该旧档明确继续由旧主档管理（含已退役旧档） */
    LEGACY_ONLY,
    /** 映射已登记但未完成核验 */
    MAPPING_PENDING,
    /** 应存在映射记录而查无，属数据缺口，必须显式处理 */
    MAPPING_MISSING
}
