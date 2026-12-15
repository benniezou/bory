package com.bory.system.organization;

import com.bory.system.domain.OrgReferenceCounts;

/**
 * 组织删除前跨模块引用校验。
 *
 * @author bory
 * @date 2026-12-15
 */
public interface IOrgReferenceService
{
    OrgReferenceCounts countReferences(Long orgId);

    /** 返回非零引用项的中文描述（无引用返回空串）。 */
    String describeReferences(OrgReferenceCounts counts);
}
