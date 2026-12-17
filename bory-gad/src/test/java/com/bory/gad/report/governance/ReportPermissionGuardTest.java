package com.bory.gad.report.governance;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.report.catalog.domain.ReportDefinition;
import com.bory.gad.report.catalog.mapper.ReportDefinitionMapper;
import com.bory.gad.report.governance.constants.ReportGovernanceConstants;
import com.bory.gad.report.governance.domain.ReportPermission;
import com.bory.gad.report.governance.dto.ReportPermissionGrantRequest;
import com.bory.gad.report.governance.dto.ReportPermissionQuery;
import com.bory.gad.report.governance.dto.ReportPermissionRevokeRequest;
import com.bory.gad.report.governance.mapper.ReportPermissionMapper;
import com.bory.gad.report.governance.service.impl.ReportPermissionServiceImpl;
import com.bory.gad.report.governance.service.impl.ReportPermissionTxService;
import com.bory.gad.report.governance.vo.ReportPermissionVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DuplicateKeyException;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 报表授权配置守卫（GAD-11 批次9C）：
 * 报表访问权限(VIEW/EXPORT/CONFIGURE/SHARE)与数据范围(INHERIT/COMPANY/GROUP/DEPARTMENT/SELF)分离；
 * 唯一键 (company_id, report_id, principal_type, principal_id, permission_type)：ACTIVE 重复授权拒绝，
 * INACTIVE 再授权原地重新启用并刷新数据范围/有效期；撤销 ACTIVE→INACTIVE 行锁+CAS+审计+幂等；不物理删除。
 */
class ReportPermissionGuardTest extends ReportGovernanceGuardTestBase {

    private static final String BIZ = ReportGovernanceConstants.BIZ_PERMISSION;

    private ReportPermissionMapper permissionMapper;
    private ReportDefinitionMapper definitionMapper;
    private AuditTrail auditTrail;
    private IdempotencyGuard idempotencyGuard;
    private CompanyScopeResolver companyScopeResolver;
    private ReportPermissionServiceImpl service;

    @BeforeEach
    void setUp() {
        permissionMapper = mock(ReportPermissionMapper.class);
        definitionMapper = mock(ReportDefinitionMapper.class);
        auditTrail = mock(AuditTrail.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        companyScopeResolver = mock(CompanyScopeResolver.class);
        ReportPermissionTxService tx = new ReportPermissionTxService(permissionMapper,
                auditTrail, idempotencyGuard);
        service = new ReportPermissionServiceImpl(tx, permissionMapper, definitionMapper,
                idempotencyGuard, companyScopeResolver);
        when(idempotencyGuard.requireKey("k")).thenReturn("k");
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString()))
                .thenReturn(null);
        when(permissionMapper.update(isNull(), any())).thenReturn(1);
        when(permissionMapper.selectOne(any())).thenReturn(null);
        when(definitionMapper.selectById(3001L)).thenReturn(definition(1L));
    }

    private static void assertMessage(String expected, org.junit.jupiter.api.function.Executable call) {
        ServiceException ex = assertThrows(ServiceException.class, call);
        assertTrue(ex.getMessage().contains(expected), "实际消息：" + ex.getMessage());
    }

    private static ReportDefinition definition(Long companyId) {
        ReportDefinition definition = new ReportDefinition();
        definition.setId(3001L);
        definition.setCompanyId(companyId);
        definition.setReportStatus("ACTIVE");
        return definition;
    }

    private static ReportPermissionGrantRequest grantRequest() {
        ReportPermissionGrantRequest request = new ReportPermissionGrantRequest();
        request.setCompanyId(1L);
        request.setReportId(3001L);
        request.setPrincipalType("user");
        request.setPrincipalId(501L);
        request.setPermissionType("view");
        request.setDataScopeType("department");
        request.setEffectiveFrom(LocalDateTime.of(2026, 1, 1, 0, 0));
        request.setEffectiveTo(LocalDateTime.of(2026, 12, 31, 23, 59));
        return request;
    }

    private static ReportPermission permission(long id, Long companyId, String status) {
        ReportPermission permission = new ReportPermission();
        permission.setId(id);
        permission.setCompanyId(companyId);
        permission.setReportId(3001L);
        permission.setPrincipalType("USER");
        permission.setPrincipalId(501L);
        permission.setPermissionType("VIEW");
        permission.setDataScopeType("INHERIT");
        permission.setPermissionStatus(status);
        permission.setGrantedBy(2L);
        permission.setCreatedAt(LocalDateTime.of(2026, 11, 1, 9, 0));
        return permission;
    }

    private static ReportPermissionRevokeRequest revokeRequest(Long companyId) {
        ReportPermissionRevokeRequest request = new ReportPermissionRevokeRequest();
        request.setCompanyId(companyId);
        return request;
    }

    // ------------------------------------------------------------ 授予

    @Test
    void grant_createsActivePermissionWithSeparatedDataScopeAndAudits() {
        when(permissionMapper.insert(any(ReportPermission.class))).thenAnswer(invocation -> {
            ReportPermission entity = invocation.getArgument(0);
            entity.setId(9101L);
            return 1;
        });
        String id = service.grant(grantRequest(), "k");
        assertEquals("9101", id);
        ArgumentCaptor<ReportPermission> captor =
                ArgumentCaptor.forClass(ReportPermission.class);
        verify(permissionMapper).insert(captor.capture());
        ReportPermission saved = captor.getValue();
        assertEquals(1L, saved.getCompanyId());
        assertEquals(3001L, saved.getReportId());
        assertEquals("USER", saved.getPrincipalType());
        assertEquals(501L, saved.getPrincipalId());
        assertEquals("VIEW", saved.getPermissionType());
        assertEquals("DEPARTMENT", saved.getDataScopeType());
        assertEquals("ACTIVE", saved.getPermissionStatus());
        assertEquals(2L, saved.getGrantedBy());
        assertEquals(LocalDateTime.of(2026, 1, 1, 0, 0), saved.getEffectiveFrom());
        assertEquals(LocalDateTime.of(2026, 12, 31, 23, 59), saved.getEffectiveTo());
        assertNotNull(saved.getCreatedAt());
        verify(companyScopeResolver).assertWritable(2L, 1L);
        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(9101L), eq(StatusLog.DIM_BUSINESS),
                isNull(), eq("ACTIVE"), eq(ReportGovernanceConstants.ACTION_GRANT),
                eq(operator), anyString());
        verify(idempotencyGuard).record(eq(BIZ), eq("k"), anyString(), eq(9101L), eq(1L), eq(2L));
    }

    @Test
    void grant_defaultsDataScopeInheritAndAllowsGroupLevelGrantOnGroupDefinition() {
        when(definitionMapper.selectById(3001L)).thenReturn(definition(null));
        when(permissionMapper.insert(any(ReportPermission.class))).thenAnswer(invocation -> {
            ReportPermission entity = invocation.getArgument(0);
            entity.setId(9102L);
            return 1;
        });
        ReportPermissionGrantRequest request = grantRequest();
        request.setCompanyId(null);
        request.setDataScopeType(null);
        request.setPrincipalType("role");
        assertEquals("9102", service.grant(request, "k"));
        ArgumentCaptor<ReportPermission> captor =
                ArgumentCaptor.forClass(ReportPermission.class);
        verify(permissionMapper).insert(captor.capture());
        assertEquals("ROLE", captor.getValue().getPrincipalType());
        assertEquals("INHERIT", captor.getValue().getDataScopeType());
        assertNull(captor.getValue().getCompanyId());
        verify(companyScopeResolver, never()).assertWritable(anyLong(), anyLong());
        verify(auditTrail, never()).logStatus(any(), anyString(), any(), anyString(), any(),
                any(), anyString(), any(), anyString());
        verify(idempotencyGuard).record(eq(BIZ), eq("k"), anyString(), eq(9102L), isNull(),
                eq(2L));
    }

    @Test
    void grant_rejectsMissingOrForeignDefinition() {
        when(definitionMapper.selectById(3001L)).thenReturn(null);
        assertMessage("报表定义不存在或无权访问", () -> service.grant(grantRequest(), "k"));

        when(definitionMapper.selectById(3001L)).thenReturn(definition(2L));
        assertMessage("报表定义不存在或无权访问", () -> service.grant(grantRequest(), "k"));

        ReportPermissionGrantRequest groupLevel = grantRequest();
        groupLevel.setCompanyId(null);
        assertMessage("报表定义不存在或无权访问", () -> service.grant(groupLevel, "k"));
        verify(permissionMapper, never()).insert(any(ReportPermission.class));
    }

    @Test
    void grant_rejectsInvalidEnumsIdsWindowAndCompany() {
        ReportPermissionGrantRequest noReport = grantRequest();
        noReport.setReportId(null);
        assertMessage("报表ID不能为空", () -> service.grant(noReport, "k"));

        ReportPermissionGrantRequest badPrincipal = grantRequest();
        badPrincipal.setPrincipalType("TEAM");
        assertMessage("授权对象类型不正确：TEAM", () -> service.grant(badPrincipal, "k"));

        ReportPermissionGrantRequest badPrincipalId = grantRequest();
        badPrincipalId.setPrincipalId(0L);
        assertMessage("授权对象ID不能为空", () -> service.grant(badPrincipalId, "k"));

        ReportPermissionGrantRequest badPermission = grantRequest();
        badPermission.setPermissionType("DELETE");
        assertMessage("权限类型不正确：DELETE", () -> service.grant(badPermission, "k"));

        ReportPermissionGrantRequest badScope = grantRequest();
        badScope.setDataScopeType("GLOBAL");
        assertMessage("数据范围类型不正确：GLOBAL", () -> service.grant(badScope, "k"));

        ReportPermissionGrantRequest badWindow = grantRequest();
        badWindow.setEffectiveTo(LocalDateTime.of(2025, 12, 31, 0, 0));
        assertMessage("失效时间必须晚于生效时间", () -> service.grant(badWindow, "k"));

        ReportPermissionGrantRequest badCompany = grantRequest();
        badCompany.setCompanyId(-1L);
        assertMessage("公司ID格式不正确", () -> service.grant(badCompany, "k"));
        verify(permissionMapper, never()).insert(any(ReportPermission.class));
    }

    @Test
    void grant_rejectsDuplicateActivePermissionAndAbnormalStatus() {
        when(permissionMapper.selectOne(any())).thenReturn(permission(9201L, 1L, "ACTIVE"));
        assertMessage("该报表授权已存在，请勿重复授权", () -> service.grant(grantRequest(), "k"));

        when(permissionMapper.selectOne(any())).thenReturn(permission(9202L, 1L, "LOCKED"));
        assertMessage("报表授权当前状态异常", () -> service.grant(grantRequest(), "k"));
        verify(permissionMapper, never()).insert(any(ReportPermission.class));
    }

    @Test
    void grant_translatesDuplicateKeyExceptionToBusinessMessage() {
        when(permissionMapper.insert(any(ReportPermission.class)))
                .thenThrow(new DuplicateKeyException("uk_gad_report_permission"));
        assertMessage("该报表授权已存在，请勿重复授权", () -> service.grant(grantRequest(), "k"));
        verify(auditTrail, never()).logStatus(any(), anyString(), any(), anyString(), any(),
                any(), anyString(), any(), anyString());
    }

    @Test
    void grant_reactivatesInactiveUniqueKeyUpdatingScopeValidityAndAudit() {
        when(permissionMapper.selectOne(any())).thenReturn(permission(9203L, 1L, "INACTIVE"));
        when(permissionMapper.lockById(9203L)).thenReturn(permission(9203L, 1L, "INACTIVE"));
        String id = service.grant(grantRequest(), "k");
        assertEquals("9203", id);
        verify(permissionMapper).update(isNull(), any());
        verify(permissionMapper, never()).insert(any(ReportPermission.class));
        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(9203L), eq(StatusLog.DIM_BUSINESS),
                eq("INACTIVE"), eq("ACTIVE"), eq(ReportGovernanceConstants.ACTION_GRANT),
                eq(operator), anyString());
        verify(idempotencyGuard).record(eq(BIZ), eq("k"), anyString(), eq(9203L), eq(1L), eq(2L));
    }

    @Test
    void grant_reactivateRejectsCasMissAndLockedCompanyMismatch() {
        when(permissionMapper.selectOne(any())).thenReturn(permission(9204L, 1L, "INACTIVE"));
        when(permissionMapper.lockById(9204L)).thenReturn(permission(9204L, 1L, "INACTIVE"));
        when(permissionMapper.update(isNull(), any())).thenReturn(0);
        assertMessage("报表授权配置已被他人修改或删除，请刷新后重试",
                () -> service.grant(grantRequest(), "k"));

        when(permissionMapper.lockById(9204L)).thenReturn(permission(9204L, 2L, "INACTIVE"));
        assertMessage("报表授权配置不存在或无权访问",
                () -> service.grant(grantRequest(), "k"));
    }

    @Test
    void grant_reactivateRechecksLockedStatus() {
        when(permissionMapper.selectOne(any())).thenReturn(permission(9205L, 1L, "INACTIVE"));
        when(permissionMapper.lockById(9205L)).thenReturn(permission(9205L, 1L, "ACTIVE"));
        assertMessage("该报表授权已存在，请勿重复授权", () -> service.grant(grantRequest(), "k"));
        when(permissionMapper.lockById(9205L)).thenReturn(permission(9205L, 1L, "LOCKED"));
        assertMessage("报表授权当前状态异常，无法重新启用",
                () -> service.grant(grantRequest(), "k"));
        verify(permissionMapper, never()).update(any(), any());
    }

    @Test
    void grant_replaysIdempotentResultAndRequiresKey() {
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString()))
                .thenReturn(33L);
        assertEquals("33", service.grant(grantRequest(), "k"));
        verify(permissionMapper, never()).insert(any(ReportPermission.class));
        verify(permissionMapper, never()).selectOne(any());

        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString()))
                .thenReturn(null);
        when(idempotencyGuard.requireKey(null)).thenThrow(new ServiceException("幂等键不能为空"));
        assertMessage("幂等键不能为空", () -> service.grant(grantRequest(), null));
    }

    // ------------------------------------------------------------ 撤销

    @Test
    void revoke_transitsActiveToInactiveWithCasAuditAndIdempotency() {
        when(permissionMapper.selectById(9301L)).thenReturn(permission(9301L, 1L, "ACTIVE"));
        when(permissionMapper.lockById(9301L)).thenReturn(permission(9301L, 1L, "ACTIVE"));
        service.revoke(9301L, revokeRequest(1L), "k");
        verify(permissionMapper).update(isNull(), any());
        verify(companyScopeResolver).assertWritable(2L, 1L);
        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(9301L), eq(StatusLog.DIM_BUSINESS),
                eq("ACTIVE"), eq("INACTIVE"), eq(ReportGovernanceConstants.ACTION_REVOKE),
                eq(operator), anyString());
        verify(idempotencyGuard).record(eq(BIZ), eq("k"), anyString(), eq(9301L), eq(1L), eq(2L));
    }

    @Test
    void revoke_rejectsAlreadyInactiveAndAbnormalStatus() {
        when(permissionMapper.selectById(9302L)).thenReturn(permission(9302L, 1L, "INACTIVE"));
        assertMessage("报表授权当前已停用，无需重复撤销",
                () -> service.revoke(9302L, revokeRequest(1L), "k"));

        when(permissionMapper.selectById(9303L)).thenReturn(permission(9303L, 1L, "LOCKED"));
        assertMessage("报表授权当前状态异常", () -> service.revoke(9303L, revokeRequest(1L), "k"));
        verify(permissionMapper, never()).lockById(anyLong());
    }

    @Test
    void revoke_enforcesCompanyIsolationAndGroupLevelAccess() {
        when(permissionMapper.selectById(9304L)).thenReturn(null);
        assertMessage("报表授权配置不存在或无权访问",
                () -> service.revoke(9304L, revokeRequest(1L), "k"));

        when(permissionMapper.selectById(9305L)).thenReturn(permission(9305L, 1L, "ACTIVE"));
        assertMessage("报表授权配置不存在或无权访问",
                () -> service.revoke(9305L, revokeRequest(2L), "k"));
        assertMessage("报表授权配置不存在或无权访问",
                () -> service.revoke(9305L, null, "k"));
        assertMessage("报表授权ID不能为空",
                () -> service.revoke(0L, revokeRequest(1L), "k"));
        assertMessage("公司ID格式不正确",
                () -> service.revoke(9305L, revokeRequest(0L), "k"));

        when(permissionMapper.selectById(9306L)).thenReturn(permission(9306L, null, "ACTIVE"));
        when(permissionMapper.lockById(9306L)).thenReturn(permission(9306L, null, "ACTIVE"));
        service.revoke(9306L, null, "k");
        verify(companyScopeResolver, never()).assertWritable(anyLong(), anyLong());
        verify(auditTrail, never()).logStatus(any(), anyString(), any(), anyString(), any(),
                any(), anyString(), any(), anyString());
        verify(idempotencyGuard).record(eq(BIZ), eq("k"), anyString(), eq(9306L), isNull(),
                eq(2L));
    }

    @Test
    void revoke_throwsConflictWhenCasMissedAndReplaysIdempotency() {
        when(permissionMapper.selectById(9307L)).thenReturn(permission(9307L, 1L, "ACTIVE"));
        when(permissionMapper.lockById(9307L)).thenReturn(permission(9307L, 1L, "ACTIVE"));
        when(permissionMapper.update(isNull(), any())).thenReturn(0);
        assertMessage("报表授权配置已被他人修改或删除，请刷新后重试",
                () -> service.revoke(9307L, revokeRequest(1L), "k"));

        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString()))
                .thenReturn(9308L);
        service.revoke(9308L, revokeRequest(1L), "k");
        verify(permissionMapper, never()).selectById(9308L);
    }

    // ------------------------------------------------------------ 查询

    @Test
    void detail_enforcesCompanyIsolationAndPageValidatesFilters() {
        when(permissionMapper.selectById(9401L)).thenReturn(permission(9401L, 1L, "ACTIVE"));
        ReportPermissionVO vo = service.detail(1L, 9401L);
        assertEquals("9401", vo.getId());
        assertEquals("VIEW", vo.getPermissionType());
        assertEquals("INHERIT", vo.getDataScopeType());
        assertMessage("报表授权配置不存在或无权访问", () -> service.detail(2L, 9401L));
        assertMessage("缺少公司ID", () -> service.detail(null, 9401L));
        assertMessage("报表授权ID不能为空", () -> service.detail(1L, 0L));

        when(permissionMapper.selectById(9402L)).thenReturn(permission(9402L, null, "ACTIVE"));
        assertEquals("9402", service.detail(2L, 9402L).getId());

        ReportPermissionQuery query = new ReportPermissionQuery();
        assertMessage("缺少公司ID", () -> service.page(query));
        query.setCompanyId(1L);
        query.setReportId(0L);
        assertMessage("报表ID格式不正确", () -> service.page(query));
        query.setReportId(3001L);
        query.setPrincipalId(0L);
        assertMessage("授权对象ID格式不正确", () -> service.page(query));
        query.setPrincipalId(501L);
        query.setPrincipalType("USER");
        query.setPermissionType("EXPORT");
        query.setPermissionStatus("active");
        Page<ReportPermission> page = new Page<>(1, 10);
        page.setRecords(List.of(permission(9401L, 1L, "ACTIVE")));
        page.setTotal(1);
        when(permissionMapper.selectPage(any(), any())).thenReturn(page);
        var result = service.page(query);
        assertEquals(1, result.getRecords().size());
        assertEquals("9401", result.getRecords().get(0).getId());

        ReportPermissionQuery badPrincipal = new ReportPermissionQuery();
        badPrincipal.setCompanyId(1L);
        badPrincipal.setPrincipalType("TEAM");
        assertMessage("授权对象类型不正确：TEAM", () -> service.page(badPrincipal));
        ReportPermissionQuery badPermission = new ReportPermissionQuery();
        badPermission.setCompanyId(1L);
        badPermission.setPermissionType("DELETE");
        assertMessage("权限类型不正确：DELETE", () -> service.page(badPermission));
        ReportPermissionQuery badStatus = new ReportPermissionQuery();
        badStatus.setCompanyId(1L);
        badStatus.setPermissionStatus("LOCKED");
        assertMessage("授权状态不正确：LOCKED", () -> service.page(badStatus));
    }

    @Test
    void stateMachine_onlyTogglesActiveAndInactive() {
        assertTrue(ReportGovernanceConstants.canPermissionTransit("ACTIVE", "INACTIVE"));
        assertTrue(ReportGovernanceConstants.canPermissionTransit("INACTIVE", "ACTIVE"));
        assertFalse(ReportGovernanceConstants.canPermissionTransit("ACTIVE", "LOCKED"));
        assertFalse(ReportGovernanceConstants.canPermissionTransit("LOCKED", "ACTIVE"));
        assertTrue(ReportGovernanceConstants.PERMISSION_TYPES.containsAll(
                List.of("VIEW", "EXPORT", "CONFIGURE", "SHARE")));
        assertTrue(ReportGovernanceConstants.DATA_SCOPE_TYPES.containsAll(
                List.of("INHERIT", "COMPANY", "GROUP", "DEPARTMENT", "SELF")));
        assertFalse(ReportGovernanceConstants.DATA_SCOPE_TYPES.contains("VIEW"));
    }
}
