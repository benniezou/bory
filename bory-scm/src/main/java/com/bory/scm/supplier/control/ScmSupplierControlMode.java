package com.bory.scm.supplier.control;

/**
 * SCM 供应商管控模式（N-226-06）。配置键 scm.supplier.control.mode，缺省与一切非法/异常取值
 * 均降级 OBSERVE（只记录决策、不改变业务结果）；ENFORCE 须显式配置且另行授权。
 */
public enum ScmSupplierControlMode
{
    OBSERVE,
    ENFORCE;

    /** 容错解析：trim 后大小写不敏感匹配枚举名，其余一律 OBSERVE，绝不默认 ENFORCE。 */
    public static ScmSupplierControlMode fromRaw(String raw)
    {
        if (raw == null)
        {
            return OBSERVE;
        }
        String normalized = raw.trim();
        for (ScmSupplierControlMode mode : values())
        {
            if (mode.name().equalsIgnoreCase(normalized) && !normalized.isEmpty())
            {
                return mode;
            }
        }
        return OBSERVE;
    }
}
