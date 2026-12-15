package com.bory.system.organization;

import java.util.Collection;
import java.util.List;

import com.bory.system.domain.PlatformOrg;

/**
 * 平台统一只读组织服务（D8）：所有查询统一按当前公司 + del_flag='0' 过滤。
 * <p>对应 hr_org / hr_org_closure，禁止调用方跨模块直连表。</p>
 *
 * @author bory
 * @date 2026-12-15
 */
public interface IOrgReadService
{
    /** 按 id 查询（不存在或不属于当前公司返回 null）。 */
    PlatformOrg getById(Long id);

    /** 批量 id 查询（空集合返回空列表）。 */
    List<PlatformOrg> listByIds(Collection<Long> ids);

    /** 按公司内编码查询。 */
    PlatformOrg getByCode(String orgCode);

    /** 查询公司根组织（parent_id IS NULL）。 */
    PlatformOrg getRoot();

    /** 直接子组织；parentId 为 null 时返回根组织列表。 */
    List<PlatformOrg> listChildren(Long parentId);

    /** 子树查询（闭包表），includeSelf 控制是否包含自身。 */
    List<PlatformOrg> listSubtree(Long orgId, boolean includeSelf);

    /** 子树 id 列表（闭包表），includeSelf 控制是否包含自身。 */
    List<Long> listSubtreeIds(Long orgId, boolean includeSelf);

    /** 条件列表查询：orgCode 精确，orgName 模糊，orgType/status 精确，parentId 非空时按父过滤。 */
    List<PlatformOrg> list(PlatformOrg query);

    /** 当前公司全部未删除组织。 */
    List<PlatformOrg> listAll();
}
