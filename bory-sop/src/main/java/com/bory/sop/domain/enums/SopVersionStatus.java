package com.bory.sop.domain.enums;

/**
 * SOP 版本七态（规格 §4.1 基线 6 / 索引.md；九态稿已作废）。
 * <p>驳回/审核通过是审核结论（sop_review.review_result），不是版本状态（X01/X02 对齐）。</p>
 */
public enum SopVersionStatus
{
    /** 草稿：唯一可原位编辑内容的状态 */
    DRAFT,
    /** 审核中：内容冻结，仅审核可写 */
    REVIEWING,
    /** 已发布未生效：不进主档当前有效指针（G2-1） */
    SCHEDULED,
    /** 当前有效：一码至多一个（I1） */
    EFFECTIVE,
    /** 紧急暂停：不动指针（T1 边界②） */
    SUSPENDED,
    /** 已顶替：保留历史 */
    SUPERSEDED,
    /** 已废止：不可回、不物理删 */
    RETIRED;

    public static SopVersionStatus of(String code)
    {
        for (SopVersionStatus s : values())
        {
            if (s.name().equals(code))
            {
                return s;
            }
        }
        throw new IllegalArgumentException("未知版本状态: " + code);
    }

    /** 活跃态（可被暂停的状态，§4.2 SUSPEND 前置） */
    public boolean isActive()
    {
        return this == REVIEWING || this == SCHEDULED || this == EFFECTIVE;
    }
}
