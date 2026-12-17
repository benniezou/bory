package com.bory.gad.base.role.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.base.role.constants.RoleConstants;
import com.bory.gad.base.role.domain.GadRole;
import com.bory.gad.base.role.domain.GadRoleDataScope;
import com.bory.gad.base.role.domain.GadRolePermission;
import com.bory.gad.base.role.dto.RoleDataScopeRequest;
import com.bory.gad.base.role.dto.RolePermissionAssignRequest;
import com.bory.gad.base.role.dto.RolePermissionItem;
import com.bory.gad.base.role.dto.RoleQuery;
import com.bory.gad.base.role.dto.RoleUpsertRequest;
import com.bory.gad.base.role.mapper.GadRoleDataScopeMapper;
import com.bory.gad.base.role.mapper.GadRoleMapper;
import com.bory.gad.base.role.mapper.GadRolePermissionMapper;
import com.bory.gad.base.role.service.IRoleService;
import com.bory.gad.base.role.vo.RoleDataScopeVO;
import com.bory.gad.base.role.vo.RoleDetailVO;
import com.bory.gad.base.role.vo.RolePermissionVO;
import com.bory.gad.base.role.vo.RoleVO;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.common.support.RequestFingerprint;
import com.bory.gad.common.support.ValueFormats;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * GAD-01 行政角色、权限与数据范围编排。
 *
 * <p>角色为全局定义（gad_role 无 company_id），请求中的 companyId 仅用于审计留痕与幂等记录归属；
 * 角色编码创建后不可修改；系统预置角色（is_system=1）不可停用，且仅允许修改角色名称与说明；
 * 权限配置为整单全量替换（按 permissionCode 去重），数据范围按 (roleId, domainCode) upsert。
 */
@Service
public class GadRoleServiceImpl implements IRoleService {

    private static final String BIZ = RoleTxService.BIZ;

    /** 权限编码格式：gad:&lt;域&gt;:&lt;功能&gt;:&lt;动作&gt;（动作允许冒号分段与连字符）。 */
    private static final Pattern PERMISSION_CODE_PATTERN =
            Pattern.compile("^gad:[a-z0-9-]+:[a-z0-9-]+:[a-z0-9:-]+$");

    private final RoleTxService txService;

    private final GadRoleMapper roleMapper;

    private final GadRolePermissionMapper permissionMapper;

    private final GadRoleDataScopeMapper dataScopeMapper;

    private final IdempotencyGuard idempotencyGuard;

    private final CompanyScopeResolver companyScopeResolver;

    public GadRoleServiceImpl(RoleTxService txService, GadRoleMapper roleMapper,
                           GadRolePermissionMapper permissionMapper,
                           GadRoleDataScopeMapper dataScopeMapper, IdempotencyGuard idempotencyGuard,
                           CompanyScopeResolver companyScopeResolver) {
        this.txService = txService;
        this.roleMapper = roleMapper;
        this.permissionMapper = permissionMapper;
        this.dataScopeMapper = dataScopeMapper;
        this.idempotencyGuard = idempotencyGuard;
        this.companyScopeResolver = companyScopeResolver;
    }

    // ------------------------------------------------------------ 查询

    @Override
    public IPage<RoleVO> page(RoleQuery query) {
        RoleQuery q = query == null ? new RoleQuery() : query;
        long pageNum = q.getPageNum() <= 0L ? 1L : q.getPageNum();
        long pageSize = q.getPageSize() <= 0L ? 10L : Math.min(q.getPageSize(), 200L);
        Page<GadRole> page = new Page<>(pageNum, pageSize);
        IPage<GadRole> source = roleMapper.selectPage(page, Wrappers.<GadRole>lambdaQuery()
                .like(StringUtils.hasText(q.getRoleCode()), GadRole::getRoleCode, trim(q.getRoleCode()))
                .like(StringUtils.hasText(q.getRoleName()), GadRole::getRoleName, trim(q.getRoleName()))
                .eq(StringUtils.hasText(q.getRoleCategory()), GadRole::getRoleCategory,
                        trim(q.getRoleCategory()))
                .eq(StringUtils.hasText(q.getSourceType()), GadRole::getSourceType,
                        trim(q.getSourceType()).toUpperCase(Locale.ROOT))
                .eq(StringUtils.hasText(q.getStatus()), GadRole::getStatus,
                        trim(q.getStatus()).toUpperCase(Locale.ROOT))
                .orderByAsc(GadRole::getId));
        Page<RoleVO> result = new Page<>(source.getCurrent(), source.getSize(), source.getTotal());
        result.setRecords(source.getRecords().stream().map(this::toVO).collect(Collectors.toList()));
        return result;
    }

    @Override
    public RoleDetailVO detail(Long roleId) {
        GadRole role = require(roleId);
        List<GadRolePermission> permissions = permissionMapper.selectList(
                Wrappers.<GadRolePermission>lambdaQuery()
                        .eq(GadRolePermission::getRoleId, role.getId())
                        .orderByAsc(GadRolePermission::getDomainCode)
                        .orderByAsc(GadRolePermission::getFunctionCode)
                        .orderByAsc(GadRolePermission::getActionCode));
        List<GadRoleDataScope> scopes = dataScopeMapper.selectList(
                Wrappers.<GadRoleDataScope>lambdaQuery()
                        .eq(GadRoleDataScope::getRoleId, role.getId())
                        .orderByAsc(GadRoleDataScope::getDomainCode));
        RoleDetailVO detail = new RoleDetailVO();
        detail.setRole(toVO(role));
        detail.setPermissions(permissions.stream().map(this::toPermissionVO).collect(Collectors.toList()));
        detail.setDataScopes(scopes.stream().map(this::toScopeVO).collect(Collectors.toList()));
        return detail;
    }

    @Override
    public List<RoleDataScopeVO> listScopeByRoleDomain(Long roleId, String domainCode) {
        if (roleId == null) {
            throw new ServiceException("缺少角色ID");
        }
        String domain = StringUtils.hasText(domainCode) ? domainCode.trim() : null;
        List<GadRoleDataScope> scopes = dataScopeMapper.selectList(
                Wrappers.<GadRoleDataScope>lambdaQuery()
                        .eq(GadRoleDataScope::getRoleId, roleId)
                        .eq(domain != null, GadRoleDataScope::getDomainCode, domain)
                        .orderByAsc(GadRoleDataScope::getDomainCode));
        return scopes.stream().map(this::toScopeVO).collect(Collectors.toList());
    }

    // ------------------------------------------------------------ 写动作

    @Override
    public String create(RoleUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = fingerprint(RoleConstants.ACTION_CREATE, companyId, null, request);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        String roleCode = ValueFormats.requireText(request.getRoleCode(), "角色编码", 64);
        String roleName = ValueFormats.requireText(request.getRoleName(), "角色名称", 128);
        String roleCategory = ValueFormats.trimToNull(request.getRoleCategory(), 32, "角色分类");
        String description = ValueFormats.trimToNull(request.getDescription(), 500, "角色说明");
        String sourceType = normalizeSourceType(request.getSourceType());
        Long exists = roleMapper.selectCount(Wrappers.<GadRole>lambdaQuery()
                .eq(GadRole::getRoleCode, roleCode));
        if (exists != null && exists > 0L) {
            throw new ServiceException("GAD角色编码已存在");
        }
        GadRole role = new GadRole();
        role.setRoleCode(roleCode);
        role.setRoleName(roleName);
        role.setRoleCategory(roleCategory);
        role.setDescription(description);
        role.setSourceType(sourceType);
        role.setSourceId(request.getSourceId());
        role.setIsSystem(0);
        role.setStatus(RoleConstants.STATUS_ACTIVE);
        return String.valueOf(txService.create(companyId, role, operator, key, fingerprint));
    }

    @Override
    public void update(RoleUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        GadRole current = require(request.getId());
        String fingerprint = fingerprint(RoleConstants.ACTION_EDIT, companyId, current.getId(), request);
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        if (StringUtils.hasText(request.getRoleCode())
                && !trim(request.getRoleCode()).equals(current.getRoleCode())) {
            throw new ServiceException("角色编码不可修改");
        }
        if (StringUtils.hasText(request.getSourceType())) {
            String sourceType = normalizeSourceType(request.getSourceType());
            if (!sourceType.equals(current.getSourceType())) {
                throw new ServiceException("角色来源不可修改");
            }
        }
        if (request.getSourceId() != null && !request.getSourceId().equals(current.getSourceId())) {
            throw new ServiceException("角色来源不可修改");
        }
        boolean system = current.getIsSystem() != null && current.getIsSystem() == 1;
        String roleName = ValueFormats.requireText(request.getRoleName(), "角色名称", 128);
        String roleCategory = ValueFormats.trimToNull(request.getRoleCategory(), 32, "角色分类");
        if (system && roleCategory != null && !roleCategory.equals(current.getRoleCategory())) {
            throw new ServiceException("系统预置角色只能修改角色名称和说明");
        }
        String description = ValueFormats.trimToNull(request.getDescription(), 500, "角色说明");
        GadRole patch = new GadRole();
        patch.setId(current.getId());
        patch.setRoleName(roleName);
        patch.setRoleCategory(system ? current.getRoleCategory() : roleCategory);
        patch.setDescription(description);
        patch.setUpdatedBy(operator.getOperatorId());
        patch.setUpdatedAt(LocalDateTime.now());
        txService.update(companyId, current, patch, operator, key, fingerprint);
    }

    @Override
    public void enable(Long companyId, Long roleId, String reason, String rawKey) {
        setStatus(companyId, roleId, RoleConstants.STATUS_ACTIVE, RoleConstants.ACTION_ENABLE,
                reason, rawKey);
    }

    @Override
    public void disable(Long companyId, Long roleId, String reason, String rawKey) {
        setStatus(companyId, roleId, RoleConstants.STATUS_DISABLED, RoleConstants.ACTION_DISABLE,
                reason, rawKey);
    }

    @Override
    public Integer assignPermissions(Long companyIdRaw, Long roleId, RolePermissionAssignRequest request,
                                     String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(companyIdRaw);
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        GadRole role = require(roleId);
        if (request == null || request.getItems() == null || request.getItems().isEmpty()) {
            throw new ServiceException("请至少配置一项权限");
        }
        List<String> parts = new ArrayList<>(Arrays.asList(BIZ, RoleConstants.ACTION_ASSIGN_PERMISSION,
                str(companyId), str(role.getId())));
        List<GadRolePermission> rows = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (RolePermissionItem item : request.getItems()) {
            if (item == null) {
                throw new ServiceException("权限项不能为空");
            }
            String permissionCode = ValueFormats.requireText(item.getPermissionCode(), "权限编码", 160);
            if (!PERMISSION_CODE_PATTERN.matcher(permissionCode).matches()) {
                throw new ServiceException("权限编码格式非法：" + permissionCode);
            }
            String domainCode = ValueFormats.requireText(item.getDomainCode(), "业务域编码", 32);
            String functionCode = ValueFormats.requireText(item.getFunctionCode(), "功能编码", 64);
            String actionCode = ValueFormats.requireText(item.getActionCode(), "动作编码", 32);
            String permissionName = ValueFormats.trimToNull(item.getPermissionName(), 128, "权限名称");
            if (!seen.add(permissionCode)) {
                continue;
            }
            parts.add(permissionCode);
            parts.add(domainCode);
            parts.add(functionCode);
            parts.add(actionCode);
            parts.add(trim(permissionName));
            GadRolePermission row = new GadRolePermission();
            row.setRoleId(role.getId());
            row.setPermissionCode(permissionCode);
            row.setPermissionName(permissionName);
            row.setDomainCode(domainCode);
            row.setFunctionCode(functionCode);
            row.setActionCode(actionCode);
            rows.add(row);
        }
        String fingerprint = RequestFingerprint.of(parts);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return replayed.intValue();
        }
        return txService.assignPermissions(companyId, role.getId(), rows, operator, key, fingerprint);
    }

    @Override
    public void setDataScope(Long companyIdRaw, Long roleId, RoleDataScopeRequest request, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(companyIdRaw);
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        GadRole role = require(roleId);
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        String domainCode = ValueFormats.requireText(request.getDomainCode(), "业务域编码", 32);
        String scopeLevel = request.getScopeLevel() == null
                ? "" : request.getScopeLevel().trim().toUpperCase(Locale.ROOT);
        if (!RoleConstants.SCOPE_LEVELS.contains(scopeLevel)) {
            throw new ServiceException("数据范围级别仅支持 L0/L1/L2/L3/L4");
        }
        String rawMode = request.getScopeMode() == null ? "" : request.getScopeMode().trim();
        String scopeMode = rawMode.isEmpty()
                ? RoleConstants.SCOPE_MODE_ASSIGNED : rawMode.toUpperCase(Locale.ROOT);
        if (!RoleConstants.SCOPE_MODES.contains(scopeMode)) {
            throw new ServiceException("数据范围模式仅支持 ALL/ASSIGNED/SELF");
        }
        String scopeConfig = ValueFormats.trimToNull(request.getScopeConfig(), 65535, "范围配置");
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, RoleConstants.ACTION_SET_DATA_SCOPE,
                str(companyId), str(role.getId()), domainCode, scopeLevel, scopeMode, trim(scopeConfig)));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        GadRoleDataScope existing = dataScopeMapper.selectOne(Wrappers.<GadRoleDataScope>lambdaQuery()
                .eq(GadRoleDataScope::getRoleId, role.getId())
                .eq(GadRoleDataScope::getDomainCode, domainCode)
                .last("LIMIT 1"));
        GadRoleDataScope scope = new GadRoleDataScope();
        scope.setRoleId(role.getId());
        scope.setDomainCode(domainCode);
        scope.setScopeLevel(scopeLevel);
        scope.setScopeMode(scopeMode);
        scope.setScopeConfig(scopeConfig);
        if (existing == null) {
            scope.setIsEnabled(1);
        }
        txService.setDataScope(companyId, role.getId(), existing, scope, operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 内部

    private void setStatus(Long companyIdRaw, Long roleId, String targetStatus, String actionCode,
                           String reason, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(companyIdRaw);
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        GadRole current = require(roleId);
        String text = ValueFormats.trimToNull(reason, 500, "变更原因");
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, actionCode,
                str(companyId), str(roleId), trim(text)));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        boolean system = current.getIsSystem() != null && current.getIsSystem() == 1;
        if (RoleConstants.STATUS_DISABLED.equals(targetStatus) && system) {
            throw new ServiceException("系统预置角色不能停用");
        }
        if (targetStatus.equals(current.getStatus())) {
            throw new ServiceException(RoleConstants.STATUS_ACTIVE.equals(targetStatus)
                    ? "角色已处于启用状态" : "角色已处于停用状态");
        }
        GadRole patch = new GadRole();
        patch.setStatus(targetStatus);
        patch.setUpdatedBy(operator.getOperatorId());
        patch.setUpdatedAt(LocalDateTime.now());
        txService.toggle(companyId, current, patch, actionCode, text, operator, key, fingerprint);
    }

    private GadRole require(Long roleId) {
        if (roleId == null) {
            throw new ServiceException("缺少角色ID");
        }
        GadRole role = txService.selectById(roleId);
        if (role == null) {
            throw new ServiceException("GAD角色不存在或无权访问");
        }
        return role;
    }

    private static String normalizeSourceType(String value) {
        if (!StringUtils.hasText(value)) {
            return RoleConstants.SOURCE_GAD;
        }
        String normalized = value.trim().toUpperCase(Locale.ROOT);
        if (!RoleConstants.SOURCE_TYPES.contains(normalized)) {
            throw new ServiceException("角色来源类型仅支持 GAD/HRM_POSITION");
        }
        return normalized;
    }

    private String fingerprint(String action, Long companyId, Long id, RoleUpsertRequest request) {
        List<String> parts = new ArrayList<>(Arrays.asList(BIZ, action, str(companyId), str(id)));
        if (request != null) {
            parts.addAll(Arrays.asList(trim(request.getRoleCode()), trim(request.getRoleName()),
                    trim(request.getRoleCategory()), trim(request.getDescription()),
                    trim(request.getSourceType()), str(request.getSourceId())));
        }
        return RequestFingerprint.of(parts);
    }

    private RoleVO toVO(GadRole role) {
        RoleVO vo = new RoleVO();
        vo.setId(ValueFormats.id(role.getId()));
        vo.setRoleCode(role.getRoleCode());
        vo.setRoleName(role.getRoleName());
        vo.setRoleCategory(role.getRoleCategory());
        vo.setDescription(role.getDescription());
        vo.setSourceType(role.getSourceType());
        vo.setSourceId(ValueFormats.id(role.getSourceId()));
        vo.setIsSystem(role.getIsSystem());
        vo.setStatus(role.getStatus());
        vo.setCreatedBy(ValueFormats.id(role.getCreatedBy()));
        vo.setCreatedAt(ValueFormats.dateTime(role.getCreatedAt()));
        vo.setUpdatedBy(ValueFormats.id(role.getUpdatedBy()));
        vo.setUpdatedAt(ValueFormats.dateTime(role.getUpdatedAt()));
        return vo;
    }

    private RolePermissionVO toPermissionVO(GadRolePermission permission) {
        RolePermissionVO vo = new RolePermissionVO();
        vo.setId(ValueFormats.id(permission.getId()));
        vo.setRoleId(ValueFormats.id(permission.getRoleId()));
        vo.setPermissionCode(permission.getPermissionCode());
        vo.setPermissionName(permission.getPermissionName());
        vo.setDomainCode(permission.getDomainCode());
        vo.setFunctionCode(permission.getFunctionCode());
        vo.setActionCode(permission.getActionCode());
        vo.setCreatedBy(ValueFormats.id(permission.getCreatedBy()));
        vo.setCreatedAt(ValueFormats.dateTime(permission.getCreatedAt()));
        return vo;
    }

    private RoleDataScopeVO toScopeVO(GadRoleDataScope scope) {
        RoleDataScopeVO vo = new RoleDataScopeVO();
        vo.setId(ValueFormats.id(scope.getId()));
        vo.setRoleId(ValueFormats.id(scope.getRoleId()));
        vo.setDomainCode(scope.getDomainCode());
        vo.setScopeLevel(scope.getScopeLevel());
        vo.setScopeMode(scope.getScopeMode());
        vo.setScopeConfig(scope.getScopeConfig());
        vo.setIsEnabled(scope.getIsEnabled());
        vo.setCreatedBy(ValueFormats.id(scope.getCreatedBy()));
        vo.setCreatedAt(ValueFormats.dateTime(scope.getCreatedAt()));
        vo.setUpdatedBy(ValueFormats.id(scope.getUpdatedBy()));
        vo.setUpdatedAt(ValueFormats.dateTime(scope.getUpdatedAt()));
        return vo;
    }

    private static Long requireCompany(Long companyId) {
        if (companyId == null) {
            throw new ServiceException("缺少公司ID");
        }
        return companyId;
    }

    private static String str(Long value) {
        return value == null ? "" : String.valueOf(value);
    }

    private static String trim(String value) {
        return value == null ? "" : value.trim();
    }
}
