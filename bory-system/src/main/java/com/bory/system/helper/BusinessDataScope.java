package com.bory.system.helper;

import java.util.Set;
import java.util.stream.Collectors;

/**
 * 当前登录人的业务数据范围快照。
 * <p>非管理员按系统角色的 data_scope 解析：自定义部门、本部门、本部门及下级、仅本人。
 * 解析不到任何部门时只保留本人记录，其它记录一律拒绝（失败关闭）。</p>
 *
 * @author bory
 */
public final class BusinessDataScope
{
    private final boolean all;
    private final Long userId;
    private final String username;
    private final Set<Long> deptIds;

    public BusinessDataScope(boolean all, Long userId, String username, Set<Long> deptIds)
    {
        this.all = all;
        this.userId = userId;
        this.username = username;
        this.deptIds = deptIds == null ? Set.of() : Set.copyOf(deptIds);
    }

    public static BusinessDataScope allScope()
    {
        return new BusinessDataScope(true, null, null, Set.of());
    }

    public static BusinessDataScope deny()
    {
        return new BusinessDataScope(false, null, null, Set.of());
    }

    public boolean isAll()
    {
        return all;
    }

    public Long getUserId()
    {
        return userId;
    }

    public String getUsername()
    {
        return username;
    }

    public Set<Long> getDeptIds()
    {
        return deptIds;
    }

    public boolean isSelf(Long ownerUserId, String createBy)
    {
        if (userId != null && ownerUserId != null && userId.equals(ownerUserId))
        {
            return true;
        }
        return username != null && createBy != null && username.equals(createBy);
    }

    public boolean includesDept(Long deptId)
    {
        return deptId != null && deptIds.contains(deptId);
    }

    public boolean canAccessRecord(Long ownerUserId, String createBy, Long deptId)
    {
        return all || isSelf(ownerUserId, createBy) || includesDept(deptId);
    }

    /** 部门 ID 逗号串，仅用于拼接数字集合的 in 条件 */
    public String deptIdCsv()
    {
        return deptIds.stream().map(String::valueOf).collect(Collectors.joining(","));
    }
}
