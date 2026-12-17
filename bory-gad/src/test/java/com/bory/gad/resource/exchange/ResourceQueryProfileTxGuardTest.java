package com.bory.gad.resource.exchange;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.resource.exchange.constants.ExchangeConstants;
import com.bory.gad.resource.exchange.domain.ResourceQueryProfile;
import com.bory.gad.resource.exchange.mapper.ResourceQueryProfileMapper;
import com.bory.gad.resource.exchange.service.impl.ResourceQueryProfileTxService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DuplicateKeyException;

import java.util.Collection;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 查询方案写事务守卫：新增/编辑默认方案先清同员工其他默认、唯一键冲突翻译、CAS 失败拦截、
 * 物理删除与幂等键同事务落库。
 */
class ResourceQueryProfileTxGuardTest extends ResourceExchangeGuardTestBase {

    private static final String BIZ = ExchangeConstants.BIZ_QUERY_PROFILE;

    private ResourceQueryProfileMapper profileMapper;

    private IdempotencyGuard idempotencyGuard;

    private ResourceQueryProfileTxService txService;

    @BeforeEach
    void setUp() {
        profileMapper = mock(ResourceQueryProfileMapper.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        txService = new ResourceQueryProfileTxService(profileMapper, idempotencyGuard);
    }

    private ResourceQueryProfile profile(Long id, Long companyId, Long employeeId, String code, int isDefault) {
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
        return profile;
    }

    private Collection<Object> updateParams(int expectedCalls, int callIndex) {
        @SuppressWarnings("unchecked")
        ArgumentCaptor<Wrapper<ResourceQueryProfile>> captor = ArgumentCaptor.forClass(Wrapper.class);
        verify(profileMapper, times(expectedCalls)).update(isNull(), captor.capture());
        LambdaUpdateWrapper<ResourceQueryProfile> wrapper =
                (LambdaUpdateWrapper<ResourceQueryProfile>) captor.getAllValues().get(callIndex);
        wrapper.getSqlSegment();
        return wrapper.getParamNameValuePairs().values();
    }

    @Test
    void create_defaultClearsOtherDefaultsBeforeInsert() {
        ResourceQueryProfile profile = profile(null, 1L, 2L, "code-1", 0);
        doAnswer(inv -> {
            inv.<ResourceQueryProfile>getArgument(0).setId(400L);
            return 1;
        }).when(profileMapper).insert(any(ResourceQueryProfile.class));
        when(profileMapper.update(isNull(), any())).thenReturn(1);

        Long result = txService.create(profile, 1, operator, "k", "fp");

        assertEquals(400L, result);
        assertEquals(1, profile.getIsDefault());
        assertNotNull(profile.getCreatedAt());
        assertNotNull(profile.getUpdatedAt());
        verify(profileMapper).insert(profile);
        Collection<Object> params = updateParams(1, 0);
        assertTrue(params.contains(0));
        assertTrue(params.contains(1));
        assertTrue(params.contains(1L));
        assertTrue(params.contains(2L));
        verify(idempotencyGuard).record(eq(BIZ), eq("k"), eq("fp"), eq(400L), eq(1L), eq(2L));
    }

    @Test
    void create_nonDefaultDoesNotClearDefaults() {
        ResourceQueryProfile profile = profile(null, 1L, 2L, "code-2", 1);
        doAnswer(inv -> {
            inv.<ResourceQueryProfile>getArgument(0).setId(401L);
            return 1;
        }).when(profileMapper).insert(any(ResourceQueryProfile.class));

        Long result = txService.create(profile, 0, operator, "k", "fp");

        assertEquals(401L, result);
        assertEquals(0, profile.getIsDefault());
        assertNotNull(profile.getCreatedAt());
        verify(profileMapper, never()).update(any(), any());
        verify(profileMapper).insert(profile);
        verify(idempotencyGuard).record(eq(BIZ), eq("k"), eq("fp"), eq(401L), eq(1L), eq(2L));
    }

    @Test
    void create_translatesDuplicateKeyException() {
        ResourceQueryProfile profile = profile(null, 1L, 2L, "code-1", 0);
        when(profileMapper.insert(any(ResourceQueryProfile.class))).thenThrow(new DuplicateKeyException("dup"));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.create(profile, 0, operator, "k", "fp"));

        assertTrue(ex.getMessage().contains("方案编码已存在"));
        verify(profileMapper, never()).update(any(), any());
        verify(idempotencyGuard, never()).record(any(), any(), any(), any(), any(), any());
    }

    @Test
    void update_defaultClearsOtherProfilesExcludingSelfAndRecordsIdempotency() {
        ResourceQueryProfile current = profile(400L, 1L, 2L, "code-1", 0);
        ResourceQueryProfile patch = profile(400L, 1L, 2L, "code-2", 1);
        when(profileMapper.update(isNull(), any())).thenReturn(1);

        txService.update(current, patch, 1, operator, "k", "fp");

        Collection<Object> clearParams = updateParams(2, 0);
        assertTrue(clearParams.contains(0));
        assertTrue(clearParams.contains(1));
        assertTrue(clearParams.contains(400L));
        assertTrue(clearParams.contains(1L));
        assertTrue(clearParams.contains(2L));
        Collection<Object> patchParams = updateParams(2, 1);
        assertTrue(patchParams.contains("code-2"));
        assertTrue(patchParams.contains(1));
        assertTrue(patchParams.contains(400L));
        verify(idempotencyGuard).record(eq(BIZ), eq("k"), eq("fp"), eq(400L), eq(1L), eq(2L));
    }

    @Test
    void update_nonDefaultSkipsClearing() {
        ResourceQueryProfile current = profile(400L, 1L, 2L, "code-1", 0);
        ResourceQueryProfile patch = profile(400L, 1L, 2L, "code-2", 0);
        when(profileMapper.update(isNull(), any())).thenReturn(1);

        txService.update(current, patch, 0, operator, "k", "fp");

        Collection<Object> params = updateParams(1, 0);
        assertTrue(params.contains("code-2"));
        assertTrue(params.contains(0));
        assertTrue(params.contains(400L));
        verify(idempotencyGuard).record(eq(BIZ), eq("k"), eq("fp"), eq(400L), eq(1L), eq(2L));
    }

    @Test
    void update_rejectsStaleProfile() {
        ResourceQueryProfile current = profile(400L, 1L, 2L, "code-1", 0);
        ResourceQueryProfile patch = profile(400L, 1L, 2L, "code-2", 0);
        when(profileMapper.update(isNull(), any())).thenReturn(0);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.update(current, patch, 0, operator, "k", "fp"));

        assertTrue(ex.getMessage().contains("GAD办公资源查询方案已被他人修改或删除"));
        verify(idempotencyGuard, never()).record(any(), any(), any(), any(), any(), any());
    }

    @Test
    void update_translatesDuplicateKeyException() {
        ResourceQueryProfile current = profile(400L, 1L, 2L, "code-1", 0);
        ResourceQueryProfile patch = profile(400L, 1L, 2L, "code-2", 0);
        when(profileMapper.update(isNull(), any())).thenThrow(new DuplicateKeyException("dup"));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.update(current, patch, 0, operator, "k", "fp"));

        assertTrue(ex.getMessage().contains("方案编码已存在"));
        verify(idempotencyGuard, never()).record(any(), any(), any(), any(), any(), any());
    }

    @Test
    void delete_deletesProfileAndRecordsIdempotency() {
        ResourceQueryProfile current = profile(400L, 1L, 2L, "code-1", 1);
        when(profileMapper.delete(any())).thenReturn(1);

        txService.delete(current, operator, "k", "fp");

        verify(profileMapper).delete(any());
        verify(idempotencyGuard).record(eq(BIZ), eq("k"), eq("fp"), eq(400L), eq(1L), eq(2L));
    }

    @Test
    void delete_rejectsStaleProfile() {
        ResourceQueryProfile current = profile(400L, 1L, 2L, "code-1", 1);
        when(profileMapper.delete(any())).thenReturn(0);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.delete(current, operator, "k", "fp"));

        assertTrue(ex.getMessage().contains("GAD办公资源查询方案已被他人修改或删除"));
        verify(idempotencyGuard, never()).record(any(), any(), any(), any(), any(), any());
    }

    @Test
    void setDefault_clearsOtherDefaultsAndMarksSelfDefault() {
        ResourceQueryProfile current = profile(400L, 1L, 2L, "code-1", 0);
        when(profileMapper.update(isNull(), any())).thenReturn(1);

        txService.setDefault(current, operator, "k", "fp");

        Collection<Object> clearParams = updateParams(2, 0);
        assertTrue(clearParams.contains(0));
        assertTrue(clearParams.contains(400L));
        assertTrue(clearParams.contains(1L));
        assertTrue(clearParams.contains(2L));
        Collection<Object> markParams = updateParams(2, 1);
        assertTrue(markParams.contains(1));
        assertTrue(markParams.contains(400L));
        verify(idempotencyGuard).record(eq(BIZ), eq("k"), eq("fp"), eq(400L), eq(1L), eq(2L));
    }

    @Test
    void setDefault_rejectsStaleProfile() {
        ResourceQueryProfile current = profile(400L, 1L, 2L, "code-1", 0);
        when(profileMapper.update(isNull(), any())).thenReturn(1, 0);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.setDefault(current, operator, "k", "fp"));

        assertTrue(ex.getMessage().contains("GAD办公资源查询方案已被他人修改或删除"));
        verify(idempotencyGuard, never()).record(any(), any(), any(), any(), any(), any());
    }
}
