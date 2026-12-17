package com.bory.gad.report.run;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.report.catalog.domain.ReportDefinition;
import com.bory.gad.report.catalog.mapper.ReportDefinitionMapper;
import com.bory.gad.report.run.constants.ReportRunConstants;
import com.bory.gad.report.run.domain.ReportQueryProfile;
import com.bory.gad.report.run.dto.ReportQueryProfileActionRequest;
import com.bory.gad.report.run.dto.ReportQueryProfileQuery;
import com.bory.gad.report.run.dto.ReportQueryProfileUpsertRequest;
import com.bory.gad.report.run.mapper.ReportQueryProfileMapper;
import com.bory.gad.report.run.service.impl.ReportQueryProfileServiceImpl;
import com.bory.gad.report.run.service.impl.ReportQueryProfileTxService;
import com.bory.gad.report.run.vo.ReportQueryProfileVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DuplicateKeyException;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 用户报表查询方案守卫（GAD-11 批次9B）：
 * 仅本人可维护；编码同公司同用户同报表唯一；同范围仅一个默认方案且默认不可停用；
 * 仅所有者可修改/设默认/改状态；PRIVATE/SHARED 可见性；ACTIVE↔INACTIVE；行锁+CAS+审计+幂等。
 */
class ReportQueryProfileGuardTest extends ReportRunGuardTestBase {

    private static final String BIZ = ReportRunConstants.BIZ_QUERY_PROFILE;

    private ReportQueryProfileMapper profileMapper;
    private ReportDefinitionMapper definitionMapper;
    private AuditTrail auditTrail;
    private IdempotencyGuard idempotencyGuard;
    private CompanyScopeResolver companyScopeResolver;
    private ReportQueryProfileServiceImpl service;

    @BeforeEach
    void setUp() {
        profileMapper = mock(ReportQueryProfileMapper.class);
        definitionMapper = mock(ReportDefinitionMapper.class);
        auditTrail = mock(AuditTrail.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        companyScopeResolver = mock(CompanyScopeResolver.class);
        ReportQueryProfileTxService tx = new ReportQueryProfileTxService(profileMapper,
                auditTrail, idempotencyGuard);
        service = new ReportQueryProfileServiceImpl(tx, profileMapper, definitionMapper,
                idempotencyGuard, companyScopeResolver);
        when(idempotencyGuard.requireKey("k")).thenReturn("k");
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString()))
                .thenReturn(null);
        when(profileMapper.update(isNull(), any())).thenReturn(1);
        when(definitionMapper.selectById(3001L)).thenReturn(definition(3001L, 1L));
    }

    private static void assertMessage(String expected, org.junit.jupiter.api.function.Executable call) {
        ServiceException ex = assertThrows(ServiceException.class, call);
        assertTrue(ex.getMessage().contains(expected), "实际消息：" + ex.getMessage());
    }

    private static ReportDefinition definition(long id, long companyId) {
        ReportDefinition definition = new ReportDefinition();
        definition.setId(id);
        definition.setCompanyId(companyId);
        definition.setVersion(1);
        definition.setReportStatus("ACTIVE");
        return definition;
    }

    private static ReportQueryProfileUpsertRequest createRequest() {
        ReportQueryProfileUpsertRequest request = new ReportQueryProfileUpsertRequest();
        request.setCompanyId(1L);
        request.setReportId(3001L);
        request.setProfileCode("PF-001");
        request.setProfileName("月度销售分析");
        request.setFilterConfig("{\"month\":1}");
        return request;
    }

    private static ReportQueryProfile profile(long id, long companyId, long userId, String code,
                                              int isDefault, String status, String visibility) {
        ReportQueryProfile profile = new ReportQueryProfile();
        profile.setId(id);
        profile.setCompanyId(companyId);
        profile.setUserId(userId);
        profile.setReportId(3001L);
        profile.setProfileCode(code);
        profile.setProfileName("方案-" + code);
        profile.setIsDefault(isDefault);
        profile.setVisibility(visibility);
        profile.setProfileStatus(status);
        profile.setCreatedAt(LocalDateTime.of(2026, 1, 31, 9, 0));
        profile.setUpdatedAt(LocalDateTime.of(2026, 1, 31, 10, 0));
        return profile;
    }

    private static ReportQueryProfileActionRequest actionRequest(String status) {
        ReportQueryProfileActionRequest request = new ReportQueryProfileActionRequest();
        request.setCompanyId(1L);
        request.setStatus(status);
        return request;
    }

    @Test
    void create_defaultsOwnerPrivateNonDefaultWithAuditAndRecord() {
        when(profileMapper.insert(any(ReportQueryProfile.class))).thenAnswer(invocation -> {
            ReportQueryProfile entity = invocation.getArgument(0);
            entity.setId(9001L);
            return 1;
        });
        String id = service.create(createRequest(), "k");
        assertEquals("9001", id);
        ArgumentCaptor<ReportQueryProfile> captor = ArgumentCaptor.forClass(ReportQueryProfile.class);
        verify(profileMapper).insert(captor.capture());
        ReportQueryProfile saved = captor.getValue();
        assertEquals(1L, saved.getCompanyId());
        assertEquals(2L, saved.getUserId());
        assertEquals("PF-001", saved.getProfileCode());
        assertEquals(0, saved.getIsDefault());
        assertEquals(ReportRunConstants.VISIBILITY_PRIVATE, saved.getVisibility());
        assertEquals(ReportRunConstants.PROFILE_STATUS_ACTIVE, saved.getProfileStatus());
        assertNotNull(saved.getCreatedAt());
        verify(companyScopeResolver).assertWritable(2L, 1L);
        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(9001L), eq(StatusLog.DIM_BUSINESS),
                isNull(), eq("ACTIVE"), eq(ReportRunConstants.ACTION_CREATE), eq(operator),
                anyString());
        verify(idempotencyGuard).record(eq(BIZ), eq("k"), anyString(), eq(9001L), eq(1L), eq(2L));
    }

    @Test
    void create_withDefaultFlagClearsOtherDefaultsBeforeInsert() {
        ReportQueryProfileUpsertRequest request = createRequest();
        request.setIsDefault(1);
        request.setVisibility("shared");
        when(profileMapper.insert(any(ReportQueryProfile.class))).thenAnswer(invocation -> {
            ReportQueryProfile entity = invocation.getArgument(0);
            entity.setId(9001L);
            return 1;
        });
        service.create(request, "k");
        verify(profileMapper, times(1)).update(isNull(), any());
        ArgumentCaptor<ReportQueryProfile> captor = ArgumentCaptor.forClass(ReportQueryProfile.class);
        verify(profileMapper).insert(captor.capture());
        assertEquals(1, captor.getValue().getIsDefault());
        assertEquals(ReportRunConstants.VISIBILITY_SHARED, captor.getValue().getVisibility());
    }

    @Test
    void create_rejectsOtherUserTarget() {
        ReportQueryProfileUpsertRequest request = createRequest();
        request.setUserId(9L);
        assertMessage("仅允许为本人维护查询方案", () -> service.create(request, "k"));
        verify(profileMapper, never()).insert(any(ReportQueryProfile.class));
    }

    @Test
    void create_rejectsMissingOrForeignReportDefinition() {
        when(definitionMapper.selectById(3001L)).thenReturn(null);
        assertMessage("报表定义不存在或无权访问", () -> service.create(createRequest(), "k"));
        when(definitionMapper.selectById(3001L)).thenReturn(definition(3001L, 2L));
        assertMessage("报表定义不存在或无权访问", () -> service.create(createRequest(), "k"));
        verify(profileMapper, never()).insert(any(ReportQueryProfile.class));
    }

    @Test
    void create_rejectsDuplicateProfileCode() {
        when(profileMapper.selectCount(any())).thenReturn(1L);
        assertMessage("查询方案编码已存在", () -> service.create(createRequest(), "k"));
        verify(profileMapper, never()).insert(any(ReportQueryProfile.class));
    }

    @Test
    void create_translatesDuplicateKeyException() {
        when(profileMapper.insert(any(ReportQueryProfile.class)))
                .thenThrow(new DuplicateKeyException("dup"));
        assertMessage("查询方案编码已存在", () -> service.create(createRequest(), "k"));
        verify(auditTrail, never()).logStatus(any(), anyString(), any(), anyString(), any(), any(),
                anyString(), any(), anyString());
    }

    @Test
    void create_validatesJsonFlagAndVisibility() {
        ReportQueryProfileUpsertRequest badJson = createRequest();
        badJson.setFilterConfig("{bad");
        assertMessage("筛选配置必须是合法的 JSON", () -> service.create(badJson, "k"));

        ReportQueryProfileUpsertRequest badFlag = createRequest();
        badFlag.setIsDefault(2);
        assertMessage("默认标志只能为 0 或 1", () -> service.create(badFlag, "k"));

        ReportQueryProfileUpsertRequest badVisibility = createRequest();
        badVisibility.setVisibility("PUBLIC");
        assertMessage("可见范围不正确：PUBLIC", () -> service.create(badVisibility, "k"));

        ReportQueryProfileUpsertRequest missingCode = createRequest();
        missingCode.setProfileCode(" ");
        assertMessage("方案编码不能为空", () -> service.create(missingCode, "k"));
    }

    @Test
    void create_replaysExistingIdempotencyResult() {
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString()))
                .thenReturn(777L);
        assertEquals("777", service.create(createRequest(), "k"));
        verify(profileMapper, never()).insert(any(ReportQueryProfile.class));
        verify(profileMapper, never()).selectCount(any());
    }

    @Test
    void update_rejectsManualCodeChangeAndInactiveDefault() {
        when(profileMapper.selectById(9001L))
                .thenReturn(profile(9001L, 1L, 2L, "PF-OLD", 0, "ACTIVE", "PRIVATE"));
        ReportQueryProfileUpsertRequest codeChanged = createRequest();
        assertMessage("查询方案编码不允许修改", () -> service.update(9001L, codeChanged, "k"));

        ReportQueryProfileUpsertRequest inactiveDefault = createRequest();
        inactiveDefault.setIsDefault(1);
        when(profileMapper.selectById(9001L))
                .thenReturn(profile(9001L, 1L, 2L, "PF-001", 0, "INACTIVE", "PRIVATE"));
        assertMessage("已停用(INACTIVE)的查询方案不允许设为默认方案",
                () -> service.update(9001L, inactiveDefault, "k"));
        verify(profileMapper, never()).update(isNull(), any());
    }

    @Test
    void update_rejectsNonOwnerAndCrossCompany() {
        when(profileMapper.selectById(9001L))
                .thenReturn(profile(9001L, 1L, 9L, "PF-001", 0, "ACTIVE", "PRIVATE"));
        assertMessage("仅方案所有者可操作查询方案",
                () -> service.update(9001L, createRequest(), "k"));

        when(profileMapper.selectById(9001L))
                .thenReturn(profile(9001L, 2L, 2L, "PF-001", 0, "ACTIVE", "PRIVATE"));
        assertMessage("查询方案不存在或无权访问",
                () -> service.update(9001L, createRequest(), "k"));
    }

    @Test
    void update_successLocksCasAuditsAndRecords() {
        ReportQueryProfile current = profile(9001L, 1L, 2L, "PF-001", 0, "ACTIVE", "PRIVATE");
        when(profileMapper.selectById(9001L)).thenReturn(current);
        when(profileMapper.lockById(9001L)).thenReturn(current);
        ReportQueryProfileUpsertRequest request = createRequest();
        request.setProfileName("新名称");
        request.setVisibility("SHARED");
        request.setColumnConfig("[1,2]");
        service.update(9001L, request, "k");
        verify(profileMapper).update(isNull(), any());
        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(9001L), eq(StatusLog.DIM_BUSINESS),
                eq("ACTIVE"), eq("ACTIVE"), eq(ReportRunConstants.ACTION_UPDATE), eq(operator),
                anyString());
        verify(idempotencyGuard).record(eq(BIZ), eq("k"), anyString(), eq(9001L), eq(1L), eq(2L));
    }

    @Test
    void update_casConflictThrowsConflictMessage() {
        ReportQueryProfile current = profile(9001L, 1L, 2L, "PF-001", 0, "ACTIVE", "PRIVATE");
        when(profileMapper.selectById(9001L)).thenReturn(current);
        when(profileMapper.lockById(9001L)).thenReturn(current);
        when(profileMapper.update(isNull(), any())).thenReturn(0);
        assertMessage("用户报表查询方案已被他人修改或删除，请刷新后重试",
                () -> service.update(9001L, createRequest(), "k"));
        verify(auditTrail, never()).logStatus(any(), anyString(), any(), anyString(), any(), any(),
                anyString(), any(), anyString());
    }

    @Test
    void setDefault_clearsOtherDefaultsAndMarksCurrent() {
        ReportQueryProfile current = profile(9001L, 1L, 2L, "PF-001", 0, "ACTIVE", "PRIVATE");
        when(profileMapper.selectById(9001L)).thenReturn(current);
        when(profileMapper.lockById(9001L)).thenReturn(current);
        service.setDefault(1L, 9001L, new ReportQueryProfileActionRequest(), "k");
        verify(profileMapper, times(2)).update(isNull(), any());
        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(9001L), eq(StatusLog.DIM_BUSINESS),
                eq("ACTIVE"), eq("ACTIVE"), eq(ReportRunConstants.ACTION_SET_DEFAULT),
                eq(operator), anyString());
        verify(idempotencyGuard).record(eq(BIZ), eq("k"), anyString(), eq(9001L), eq(1L), eq(2L));
    }

    @Test
    void setDefault_rejectsAlreadyDefault() {
        when(profileMapper.selectById(9001L))
                .thenReturn(profile(9001L, 1L, 2L, "PF-001", 1, "ACTIVE", "PRIVATE"));
        assertMessage("该查询方案已是默认方案，无需重复设置",
                () -> service.setDefault(1L, 9001L, new ReportQueryProfileActionRequest(), "k"));
        verify(profileMapper, never()).lockById(any());
    }

    @Test
    void setDefault_rejectsInactiveProfile() {
        when(profileMapper.selectById(9001L))
                .thenReturn(profile(9001L, 1L, 2L, "PF-001", 0, "INACTIVE", "PRIVATE"));
        assertMessage("已停用(INACTIVE)的查询方案不允许设为默认方案",
                () -> service.setDefault(1L, 9001L, new ReportQueryProfileActionRequest(), "k"));
    }

    @Test
    void setDefault_rejectsNonOwnerAndCompanyMismatch() {
        when(profileMapper.selectById(9001L))
                .thenReturn(profile(9001L, 1L, 9L, "PF-001", 0, "ACTIVE", "PRIVATE"));
        assertMessage("仅方案所有者可操作查询方案",
                () -> service.setDefault(1L, 9001L, new ReportQueryProfileActionRequest(), "k"));
        when(profileMapper.selectById(9001L))
                .thenReturn(profile(9001L, 2L, 2L, "PF-001", 0, "ACTIVE", "PRIVATE"));
        ReportQueryProfileActionRequest mismatch = new ReportQueryProfileActionRequest();
        mismatch.setCompanyId(2L);
        assertMessage("公司ID不一致", () -> service.setDefault(1L, 9001L, mismatch, "k"));
    }

    @Test
    void changeStatus_activatesInactiveProfileWithAudit() {
        ReportQueryProfile current = profile(9001L, 1L, 2L, "PF-001", 0, "INACTIVE", "PRIVATE");
        when(profileMapper.selectById(9001L)).thenReturn(current);
        when(profileMapper.lockById(9001L)).thenReturn(current);
        service.changeStatus(1L, 9001L, actionRequest("active"), "k");
        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(9001L), eq(StatusLog.DIM_BUSINESS),
                eq("INACTIVE"), eq("ACTIVE"), eq(ReportRunConstants.ACTION_STATUS), eq(operator),
                anyString());
        verify(idempotencyGuard).record(eq(BIZ), eq("k"), anyString(), eq(9001L), eq(1L), eq(2L));
    }

    @Test
    void changeStatus_rejectsSameStatusAndDefaultDeactivation() {
        when(profileMapper.selectById(9001L))
                .thenReturn(profile(9001L, 1L, 2L, "PF-001", 0, "ACTIVE", "PRIVATE"));
        assertMessage("查询方案当前已处于 ACTIVE 状态，无需重复操作",
                () -> service.changeStatus(1L, 9001L, actionRequest("ACTIVE"), "k"));

        when(profileMapper.selectById(9001L))
                .thenReturn(profile(9001L, 1L, 2L, "PF-001", 1, "ACTIVE", "PRIVATE"));
        assertMessage("默认查询方案不允许停用，请先设置其他默认方案",
                () -> service.changeStatus(1L, 9001L, actionRequest("INACTIVE"), "k"));
        verify(profileMapper, never()).update(isNull(), any());
    }

    @Test
    void changeStatus_rejectsInvalidTargetAndCasConflict() {
        assertMessage("目标状态不正确：BAD",
                () -> service.changeStatus(1L, 9001L, actionRequest("BAD"), "k"));

        ReportQueryProfile current = profile(9001L, 1L, 2L, "PF-001", 0, "ACTIVE", "PRIVATE");
        when(profileMapper.selectById(9001L)).thenReturn(current);
        when(profileMapper.lockById(9001L)).thenReturn(current);
        when(profileMapper.update(isNull(), any())).thenReturn(0);
        assertMessage("用户报表查询方案已被他人修改或删除，请刷新后重试",
                () -> service.changeStatus(1L, 9001L, actionRequest("INACTIVE"), "k"));
    }

    @Test
    void detail_allowsOwnerOrSharedButRejectsPrivateOtherAndCrossCompany() {
        when(profileMapper.selectById(9001L))
                .thenReturn(profile(9001L, 1L, 2L, "PF-001", 1, "ACTIVE", "PRIVATE"));
        ReportQueryProfileVO own = service.detail(1L, 9001L);
        assertEquals("9001", own.getId());
        assertEquals("PF-001", own.getProfileCode());
        assertEquals("2", own.getUserId());
        assertEquals("ACTIVE", own.getProfileStatus());

        setOperator(3L);
        assertMessage("查询方案不存在或无权访问", () -> service.detail(1L, 9001L));

        when(profileMapper.selectById(9001L))
                .thenReturn(profile(9001L, 1L, 2L, "PF-001", 1, "ACTIVE", "SHARED"));
        ReportQueryProfileVO shared = service.detail(1L, 9001L);
        assertEquals("PF-001", shared.getProfileCode());

        setOperator(2L);
        when(profileMapper.selectById(9001L))
                .thenReturn(profile(9001L, 2L, 2L, "PF-001", 1, "ACTIVE", "SHARED"));
        assertMessage("查询方案不存在或无权访问", () -> service.detail(1L, 9001L));
    }

    @Test
    void page_validatesFiltersAndMapsRecords() {
        assertMessage("查询条件不能为空", () -> service.page(null));
        ReportQueryProfileQuery badStatus = new ReportQueryProfileQuery();
        badStatus.setCompanyId(1L);
        badStatus.setProfileStatus("BAD");
        assertMessage("方案状态不正确：BAD", () -> service.page(badStatus));
        ReportQueryProfileQuery badVisibility = new ReportQueryProfileQuery();
        badVisibility.setCompanyId(1L);
        badVisibility.setVisibility("PUBLIC");
        assertMessage("可见范围不正确：PUBLIC", () -> service.page(badVisibility));

        when(profileMapper.selectPage(any(), any())).thenReturn(null);
        ReportQueryProfileQuery empty = new ReportQueryProfileQuery();
        empty.setCompanyId(1L);
        assertEquals(0L, service.page(empty).getTotal());

        Page<ReportQueryProfile> page = new Page<>(1, 10, 1);
        page.setRecords(List.of(profile(9001L, 1L, 2L, "PF-001", 1, "ACTIVE", "PRIVATE")));
        when(profileMapper.selectPage(any(), any())).thenReturn(page);
        ReportQueryProfileQuery query = new ReportQueryProfileQuery();
        query.setCompanyId(1L);
        query.setProfileStatus("active");
        query.setKeyword("PF");
        var result = service.page(query);
        assertEquals(1, result.getRecords().size());
        assertEquals("9001", result.getRecords().get(0).getId());
    }

    @Test
    void constants_visibilityStatusAndActions() {
        assertEquals(List.of("PRIVATE", "SHARED"),
                List.copyOf(ReportRunConstants.VISIBILITIES).stream().sorted().toList());
        assertTrue(ReportRunConstants.PROFILE_STATUSES.containsAll(List.of("ACTIVE", "INACTIVE")));
        assertEquals(2, ReportRunConstants.PROFILE_STATUSES.size());
        assertEquals("SET_DEFAULT", ReportRunConstants.ACTION_SET_DEFAULT);
    }
}
