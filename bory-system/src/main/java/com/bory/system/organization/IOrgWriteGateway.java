package com.bory.system.organization;

import com.bory.common.core.domain.entity.SysDept;

/**
 * 兼容层部门写网关（D8：写路径唯一入口为 HRM 组织域服务）。
 * <p>实现由 bory-hrm 提供，适配到 IOrganizationService；bory-system 仅保留兼容 API 转调。</p>
 *
 * @author bory
 * @date 2026-12-15
 */
public interface IOrgWriteGateway
{
    int insertDept(SysDept dept);

    int updateDept(SysDept dept);

    int deleteDept(Long deptId);

    void updateDeptSort(String[] deptIds, String[] orderNums);
}
