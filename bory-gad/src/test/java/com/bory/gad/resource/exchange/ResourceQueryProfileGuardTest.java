package com.bory.gad.resource.exchange;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.resource.exchange.domain.ResourceQueryProfile;
import com.bory.gad.resource.exchange.dto.ResourceQueryProfileQuery;
import com.bory.gad.resource.exchange.dto.ResourceQueryProfileUpsertRequest;
import com.bory.gad.resource.exchange.mapper.ResourceQueryProfileMapper;
import com.bory.gad.resource.exchange.service.impl.ResourceQueryProfileServiceImpl;
import com.bory.gad.resource.exchange.service.impl.ResourceQueryProfileTxService;
import com.bory.gad.resource.exchange.vo.ResourceQueryProfileVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 查询方案服务守卫：分页/详情公司隔离、方案编码与名称/JSON 配置/默认标记校验、
 * 同公司同员工方案编码唯一性（编辑排除自身）、默认方案分配、进入写事务前参数装配与幂等重放。
 */
class ResourceQueryProfileGuardTest extends ResourceExchangeGuardTestBase {

    private ResourceQueryProfileTxService txService;

    private ResourceQueryProfileMapper profileMapper;

    private IdempotencyGuard idempotencyGuard;

    private CompanyScopeResolver companyScopeResolver;

    private ResourceQueryProfileServiceImpl service;

    @BeforeEach
    void setUp() {
        txService = mock(ResourceQueryProfileTxService.class);
        profileMapper = mock(ResourceQueryProfileMapper.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        companyScopeResolver = mock(CompanyScopeResolver.class);
        service = new ResourceQueryProfileServiceImpl(txService, profileMapper, idempotencyGuard,
                companyScopeResolver);
        when(idempotencyGuard.requireKey("k")).thenReturn("k");
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);
    }

    // ------------------------------------------------------------ 辅助

    private ResourceQueryProfile profile(long id, long companyId, long employeeId, String code, int isDefault) {
        ResourceQueryProfile profile = new ResourceQueryProfile();
        profile.setId(id);
        profile.setCompanyId(companyId);
        profile.setEmployeeId(employeeId);
        profile.setProfileCode(code);
        profile.setProfileName("我的资源方案");
        profile.setQueryConfig("{\"status\":\"AVAILABLE\"}");
        profile.setColumnConfig("[\"resourceCode\"]");
        profile.setSortConfig("[\"resourceCode,asc\"]");
        profile.setIsDefault(isDefault);
        profile.setCreatedAt(LocalDateTime.of(2026, 12, 17, 10, 0));
        profile.setUpdatedAt(LocalDateTime.of(2026, 12, 17, 11, 0));
        return profile;
    }

    private ResourceQueryProfileUpsertRequest upsertRequest(Long companyId, Long employeeId) {
        ResourceQueryProfileUpsertRequest request = new ResourceQueryProfileUpsertRequest();
        request.setCompanyId(companyId);
        request.setEmployeeId(employeeId);
        request.setProfileCode(" code-1 ");
        request.setProfileName(" 我的方案 ");
        request.setQueryConfig(" {\"status\":\"AVAILABLE\"} ");
        request.setColumnConfig("[\"resourceCode\",\"resourceName\"]");
        request.setSortConfig("[\"resourceCode,asc\"]");
        return request;
    }

    // ------------------------------------------------------------ 查询

    @Test
    void page_rejectsNullQuery() {
        ServiceException ex = assertThrows(ServiceException.class, () -> service.page(null));
        assertTrue(ex.getMessage().contains("查询条件不能为空"));
    }

    @Test
    void page_rejectsMissingCompanyId() {
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.page(new ResourceQueryProfileQuery()));
        assertTrue(ex.getMessage().contains("缺少公司ID"));
        verify(profileMapper, never()).selectPage(any(), any());
    }

    @Test
    void page_rejectsInvalidEmployeeId() {
        ResourceQueryProfileQuery query = new ResourceQueryProfileQuery();
        query.setCompanyId(1L);
        query.setEmployeeId(0L);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.page(query));

        assertTrue(ex.getMessage().contains("所属员工ID不能为空"));
    }

    @Test
    void page_rejectsInvalidDefaultFlag() {
        ResourceQueryProfileQuery query = new ResourceQueryProfileQuery();
        query.setCompanyId(1L);
        query.setIsDefault(2);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.page(query));

        assertTrue(ex.getMessage().contains("是否默认方案只能为 0 或 1"));
    }

    @Test
    void page_returnsMappedRecords() {
        ResourceQueryProfileQuery query = new ResourceQueryProfileQuery();
        query.setCompanyId(1L);
        query.setEmployeeId(2L);
        query.setIsDefault(1);
        query.setKeyword(" code ");
        Page<ResourceQueryProfile> source = new Page<>(1, 10);
        source.setTotal(1);
        source.setRecords(List.of(profile(400L, 1L, 2L, "code-1", 1)));
        when(profileMapper.selectPage(any(Page.class), any())).thenReturn(source);

        var result = service.page(query);

        assertEquals(1, result.getRecords().size());
        ResourceQueryProfileVO vo = result.getRecords().get(0);
        assertEquals("400", vo.getId());
        assertEquals("1", vo.getCompanyId());
        assertEquals("2", vo.getEmployeeId());
        assertEquals("code-1", vo.getProfileCode());
        assertEquals("我的资源方案", vo.getProfileName());
        assertEquals("{\"status\":\"AVAILABLE\"}", vo.getQueryConfig());
        assertEquals("[\"resourceCode\"]", vo.getColumnConfig());
        assertEquals("[\"resourceCode,asc\"]", vo.getSortConfig());
        assertEquals(1, vo.getIsDefault());
        assertEquals("2026-12-17 10:00:00", vo.getCreatedAt());
        assertEquals("2026-12-17 11:00:00", vo.getUpdatedAt());
    }

    @Test
    void page_handlesNullMapperResult() {
        ResourceQueryProfileQuery query = new ResourceQueryProfileQuery();
        query.setCompanyId(1L);
        when(profileMapper.selectPage(any(Page.class), any())).thenReturn(null);

        var result = service.page(query);

        assertEquals(0, result.getRecords().size());
        assertEquals(0, result.getTotal());
    }

    @Test
    void detail_rejectsMissingCompanyId() {
        ServiceException ex = assertThrows(ServiceException.class, () -> service.detail(null, 400L));
        assertTrue(ex.getMessage().contains("缺少公司ID"));
    }

    @Test
    void detail_rejectsMissingProfile() {
        when(profileMapper.selectById(400L)).thenReturn(null);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.detail(1L, 400L));

        assertTrue(ex.getMessage().contains("查询方案不存在或无权访问"));
    }

    @Test
    void detail_rejectsCompanyMismatch() {
        when(profileMapper.selectById(400L)).thenReturn(profile(400L, 2L, 2L, "code-1", 0));

        ServiceException ex = assertThrows(ServiceException.class, () -> service.detail(1L, 400L));

        assertTrue(ex.getMessage().contains("查询方案不存在或无权访问"));
    }

    @Test
    void detail_returnsRawJsonConfigs() {
        when(profileMapper.selectById(400L)).thenReturn(profile(400L, 1L, 2L, "code-1", 0));

        ResourceQueryProfileVO vo = service.detail(1L, 400L);

        assertEquals("400", vo.getId());
        assertEquals("2", vo.getEmployeeId());
        assertEquals("{\"status\":\"AVAILABLE\"}", vo.getQueryConfig());
        assertEquals("[\"resourceCode\"]", vo.getColumnConfig());
        assertEquals("[\"resourceCode,asc\"]", vo.getSortConfig());
        assertEquals(0, vo.getIsDefault());
    }

    // ------------------------------------------------------------ 新增

    @Test
    void create_rejectsNullRequest() {
        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(null, "k"));
        assertTrue(ex.getMessage().contains("请求体不能为空"));
    }

    @Test
    void create_rejectsMissingCompanyId() {
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(upsertRequest(null, null), "k"));
        assertTrue(ex.getMessage().contains("缺少公司ID"));
    }

    @Test
    void create_rejectsInvalidEmployeeId() {
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(upsertRequest(1L, 0L), "k"));
        assertTrue(ex.getMessage().contains("所属员工ID不能为空"));
    }

    @Test
    void create_rejectsBlankProfileCode() {
        ResourceQueryProfileUpsertRequest request = upsertRequest(1L, null);
        request.setProfileCode("  ");

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(request, "k"));

        assertTrue(ex.getMessage().contains("方案编码不能为空"));
    }

    @Test
    void create_rejectsTooLongProfileCode() {
        ResourceQueryProfileUpsertRequest request = upsertRequest(1L, null);
        request.setProfileCode("c".repeat(65));

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(request, "k"));

        assertTrue(ex.getMessage().contains("方案编码超长，最多 64 字符"));
    }

    @Test
    void create_rejectsBlankProfileName() {
        ResourceQueryProfileUpsertRequest request = upsertRequest(1L, null);
        request.setProfileName(" ");

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(request, "k"));

        assertTrue(ex.getMessage().contains("方案名称不能为空"));
    }

    @Test
    void create_rejectsTooLongProfileName() {
        ResourceQueryProfileUpsertRequest request = upsertRequest(1L, null);
        request.setProfileName("n".repeat(129));

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(request, "k"));

        assertTrue(ex.getMessage().contains("方案名称超长，最多 128 字符"));
    }

    @Test
    void create_rejectsBlankQueryConfig() {
        ResourceQueryProfileUpsertRequest request = upsertRequest(1L, null);
        request.setQueryConfig("  ");

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(request, "k"));

        assertTrue(ex.getMessage().contains("查询条件配置不能为空"));
    }

    @Test
    void create_rejectsInvalidQueryConfig() {
        ResourceQueryProfileUpsertRequest request = upsertRequest(1L, null);
        request.setQueryConfig("{bad");

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(request, "k"));

        assertTrue(ex.getMessage().contains("查询条件配置必须是合法的 JSON"));
    }

    @Test
    void create_rejectsInvalidColumnConfig() {
        ResourceQueryProfileUpsertRequest request = upsertRequest(1L, null);
        request.setColumnConfig("[bad");

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(request, "k"));

        assertTrue(ex.getMessage().contains("显示列配置必须是合法的 JSON"));
    }

    @Test
    void create_rejectsInvalidSortConfig() {
        ResourceQueryProfileUpsertRequest request = upsertRequest(1L, null);
        request.setSortConfig("not-json");

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(request, "k"));

        assertTrue(ex.getMessage().contains("排序配置必须是合法的 JSON"));
    }

    @Test
    void create_rejectsInvalidDefaultFlag() {
        ResourceQueryProfileUpsertRequest request = upsertRequest(1L, null);
        request.setIsDefault(2);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(request, "k"));

        assertTrue(ex.getMessage().contains("是否默认方案只能为 0 或 1"));
    }

    @Test
    void create_rejectsDuplicateProfileCodeWithinEmployee() {
        when(profileMapper.selectCount(any())).thenReturn(1L);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(upsertRequest(1L, 2L), "k"));

        assertTrue(ex.getMessage().contains("方案编码已存在"));
        verify(txService, never()).create(any(), anyInt(), any(), anyString(), anyString());
    }

    @Test
    void create_defaultsEmployeeToOperatorAndPersistsProfile() {
        when(profileMapper.selectCount(any())).thenReturn(0L);
        when(txService.create(any(ResourceQueryProfile.class), eq(0), eq(operator), eq("k"), anyString()))
                .thenReturn(400L);

        String result = service.create(upsertRequest(1L, null), "k");

        assertEquals("400", result);
        verify(companyScopeResolver, atLeastOnce()).assertWritable(2L, 1L);
        ArgumentCaptor<ResourceQueryProfile> captor = ArgumentCaptor.forClass(ResourceQueryProfile.class);
        verify(txService).create(captor.capture(), eq(0), eq(operator), eq("k"), anyString());
        ResourceQueryProfile created = captor.getValue();
        assertEquals(1L, created.getCompanyId());
        assertEquals(2L, created.getEmployeeId());
        assertEquals("code-1", created.getProfileCode());
        assertEquals("我的方案", created.getProfileName());
        assertEquals("{\"status\":\"AVAILABLE\"}", created.getQueryConfig());
        assertEquals("[\"resourceCode\",\"resourceName\"]", created.getColumnConfig());
        assertEquals("[\"resourceCode,asc\"]", created.getSortConfig());
        assertEquals(0, created.getIsDefault());
    }

    @Test
    void create_keepsExplicitEmployeeAndDefaultFlag() {
        when(profileMapper.selectCount(any())).thenReturn(0L);
        when(txService.create(any(ResourceQueryProfile.class), eq(1), eq(operator), eq("k"), anyString()))
                .thenReturn(401L);
        ResourceQueryProfileUpsertRequest request = upsertRequest(1L, 9L);
        request.setIsDefault(1);
        request.setColumnConfig(null);
        request.setSortConfig(null);

        String result = service.create(request, "k");

        assertEquals("401", result);
        ArgumentCaptor<ResourceQueryProfile> captor = ArgumentCaptor.forClass(ResourceQueryProfile.class);
        verify(txService).create(captor.capture(), eq(1), eq(operator), eq("k"), anyString());
        assertEquals(9L, captor.getValue().getEmployeeId());
        assertEquals(1, captor.getValue().getIsDefault());
        assertNull(captor.getValue().getColumnConfig());
        assertNull(captor.getValue().getSortConfig());
    }

    @Test
    void create_replaysIdempotentResult() {
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(400L);

        String result = service.create(upsertRequest(1L, null), "k");

        assertEquals("400", result);
        verify(profileMapper, never()).selectCount(any());
        verify(txService, never()).create(any(), anyInt(), any(), anyString(), anyString());
    }

    // ------------------------------------------------------------ 编辑

    @Test
    void update_rejectsNullRequest() {
        ServiceException ex = assertThrows(ServiceException.class, () -> service.update(400L, null, "k"));
        assertTrue(ex.getMessage().contains("请求体不能为空"));
    }

    @Test
    void update_rejectsMissingProfileId() {
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.update(0L, upsertRequest(1L, null), "k"));
        assertTrue(ex.getMessage().contains("查询方案ID不能为空"));
    }

    @Test
    void update_rejectsMissingCompanyId() {
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.update(400L, upsertRequest(null, null), "k"));
        assertTrue(ex.getMessage().contains("缺少公司ID"));
    }

    @Test
    void update_rejectsMissingProfile() {
        when(profileMapper.selectById(400L)).thenReturn(null);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.update(400L, upsertRequest(1L, null), "k"));

        assertTrue(ex.getMessage().contains("查询方案不存在或无权访问"));
        verify(profileMapper, never()).selectCount(any());
    }

    @Test
    void update_rejectsDuplicateCodeExcludingSelf() {
        when(profileMapper.selectById(400L)).thenReturn(profile(400L, 1L, 2L, "code-1", 0));
        when(profileMapper.selectCount(any())).thenReturn(1L);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.update(400L, upsertRequest(1L, null), "k"));

        assertTrue(ex.getMessage().contains("方案编码已存在"));
        verify(txService, never()).update(any(), any(), anyInt(), any(), anyString(), anyString());
    }

    @Test
    void update_keepsCurrentEmployeeWhenOmitted() {
        ResourceQueryProfile current = profile(400L, 1L, 2L, "code-1", 0);
        when(profileMapper.selectById(400L)).thenReturn(current);
        when(profileMapper.selectCount(any())).thenReturn(0L);

        service.update(400L, upsertRequest(1L, null), "k");

        verify(companyScopeResolver, atLeastOnce()).assertWritable(2L, 1L);
        ArgumentCaptor<ResourceQueryProfile> patchCaptor = ArgumentCaptor.forClass(ResourceQueryProfile.class);
        verify(txService).update(eq(current), patchCaptor.capture(), eq(0), eq(operator), eq("k"), anyString());
        ResourceQueryProfile patch = patchCaptor.getValue();
        assertEquals(2L, patch.getEmployeeId());
        assertEquals("code-1", patch.getProfileCode());
        assertEquals("我的方案", patch.getProfileName());
        assertEquals("{\"status\":\"AVAILABLE\"}", patch.getQueryConfig());
        assertEquals(1L, patch.getCompanyId());
    }

    @Test
    void update_appliesProvidedEmployeeAndDefaultFlag() {
        ResourceQueryProfile current = profile(400L, 1L, 2L, "code-1", 0);
        when(profileMapper.selectById(400L)).thenReturn(current);
        when(profileMapper.selectCount(any())).thenReturn(0L);
        ResourceQueryProfileUpsertRequest request = upsertRequest(1L, 9L);
        request.setIsDefault(1);

        service.update(400L, request, "k");

        ArgumentCaptor<ResourceQueryProfile> patchCaptor = ArgumentCaptor.forClass(ResourceQueryProfile.class);
        verify(txService).update(eq(current), patchCaptor.capture(), eq(1), eq(operator), eq("k"), anyString());
        assertEquals(9L, patchCaptor.getValue().getEmployeeId());
        assertEquals(1, patchCaptor.getValue().getIsDefault());
    }

    @Test
    void update_replaysIdempotently() {
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(400L);

        service.update(400L, upsertRequest(1L, null), "k");

        verify(profileMapper, never()).selectById(any());
        verify(txService, never()).update(any(), any(), anyInt(), any(), anyString(), anyString());
    }

    // ------------------------------------------------------------ 删除

    @Test
    void delete_rejectsMissingCompanyId() {
        ServiceException ex = assertThrows(ServiceException.class, () -> service.delete(null, 400L, "k"));
        assertTrue(ex.getMessage().contains("缺少公司ID"));
    }

    @Test
    void delete_rejectsMissingProfileId() {
        ServiceException ex = assertThrows(ServiceException.class, () -> service.delete(1L, 0L, "k"));
        assertTrue(ex.getMessage().contains("查询方案ID不能为空"));
    }

    @Test
    void delete_rejectsMissingProfile() {
        when(profileMapper.selectById(400L)).thenReturn(null);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.delete(1L, 400L, "k"));

        assertTrue(ex.getMessage().contains("查询方案不存在或无权访问"));
        verify(txService, never()).delete(any(), any(), anyString(), anyString());
    }

    @Test
    void delete_delegatesToTransactionService() {
        ResourceQueryProfile current = profile(400L, 1L, 2L, "code-1", 1);
        when(profileMapper.selectById(400L)).thenReturn(current);

        service.delete(1L, 400L, "k");

        verify(companyScopeResolver, atLeastOnce()).assertWritable(2L, 1L);
        verify(txService).delete(eq(current), eq(operator), eq("k"), anyString());
    }

    @Test
    void delete_replaysIdempotently() {
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(400L);

        service.delete(1L, 400L, "k");

        verify(profileMapper, never()).selectById(any());
        verify(txService, never()).delete(any(), any(), anyString(), anyString());
    }

    // ------------------------------------------------------------ 设为默认

    @Test
    void setDefault_rejectsMissingCompanyId() {
        ServiceException ex = assertThrows(ServiceException.class, () -> service.setDefault(null, 400L, "k"));
        assertTrue(ex.getMessage().contains("缺少公司ID"));
    }

    @Test
    void setDefault_rejectsMissingProfile() {
        when(profileMapper.selectById(400L)).thenReturn(null);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.setDefault(1L, 400L, "k"));

        assertTrue(ex.getMessage().contains("查询方案不存在或无权访问"));
        verify(txService, never()).setDefault(any(), any(), anyString(), anyString());
    }

    @Test
    void setDefault_delegatesToTransactionService() {
        ResourceQueryProfile current = profile(400L, 1L, 2L, "code-1", 0);
        when(profileMapper.selectById(400L)).thenReturn(current);

        service.setDefault(1L, 400L, "k");

        verify(companyScopeResolver, atLeastOnce()).assertWritable(2L, 1L);
        verify(txService).setDefault(eq(current), eq(operator), eq("k"), anyString());
    }

    @Test
    void setDefault_replaysIdempotently() {
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(400L);

        service.setDefault(1L, 400L, "k");

        verify(profileMapper, never()).selectById(any());
        verify(txService, never()).setDefault(any(), any(), anyString(), anyString());
    }
}
