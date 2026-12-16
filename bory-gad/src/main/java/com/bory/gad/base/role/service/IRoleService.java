package com.bory.gad.base.role.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.base.role.dto.RoleDataScopeRequest;
import com.bory.gad.base.role.dto.RolePermissionAssignRequest;
import com.bory.gad.base.role.dto.RoleQuery;
import com.bory.gad.base.role.dto.RoleUpsertRequest;
import com.bory.gad.base.role.vo.RoleDataScopeVO;
import com.bory.gad.base.role.vo.RoleDetailVO;
import com.bory.gad.base.role.vo.RoleVO;

import java.util.List;

/** GAD-01 行政角色与权限配置服务。角色为全局定义，companyId 仅用于审计与幂等归属。 */
public interface IRoleService {

    IPage<RoleVO> page(RoleQuery query);

    RoleDetailVO detail(Long roleId);

    String create(RoleUpsertRequest request, String rawKey);

    void update(RoleUpsertRequest request, String rawKey);

    void enable(Long companyId, Long roleId, String reason, String rawKey);

    void disable(Long companyId, Long roleId, String reason, String rawKey);

    Integer assignPermissions(Long companyId, Long roleId, RolePermissionAssignRequest request, String rawKey);

    void setDataScope(Long companyId, Long roleId, RoleDataScopeRequest request, String rawKey);

    List<RoleDataScopeVO> listScopeByRoleDomain(Long roleId, String domainCode);
}
