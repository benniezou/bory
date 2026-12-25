package com.bory.scm.supplier.control;

/**
 * 控制决策结果：决策枚举 + 可读原因（BLOCKED/MAPPING_MISSING 必须携带可向操作员展示的原因）。
 */
public record ScmSupplierControlResult(ScmSupplierControlDecision decision, String reason)
{
    public static ScmSupplierControlResult of(ScmSupplierControlDecision decision)
    {
        return new ScmSupplierControlResult(decision, null);
    }

    public static ScmSupplierControlResult of(ScmSupplierControlDecision decision, String reason)
    {
        return new ScmSupplierControlResult(decision, reason);
    }
}
