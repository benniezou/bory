package com.bory.scm.supplier.portal.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.lang.reflect.Method;
import java.time.LocalDateTime;
import java.util.concurrent.atomic.AtomicReference;

import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.common.constant.HttpStatus;
import com.bory.common.exception.ServiceException;
import com.bory.scm.supplier.master.constants.ScmSupplierConstants;
import com.bory.scm.supplier.master.domain.ScmSupplier;
import com.bory.scm.supplier.master.mapper.ScmSupplierMapper;
import com.bory.scm.supplier.portal.domain.ScmSupplierPortalIdentity;
import com.bory.scm.supplier.portal.domain.ScmSupplierPortalRequestLog;
import com.bory.scm.supplier.portal.dto.ScmSupplierPortalDtos.IdentityBindRequest;
import com.bory.scm.supplier.portal.dto.ScmSupplierPortalDtos.PortalAccessRequest;
import com.bory.scm.supplier.portal.dto.ScmSupplierPortalDtos.PortalRequestBeginRequest;
import com.bory.scm.supplier.portal.dto.ScmSupplierPortalDtos.PortalRequestCompleteRequest;
import com.bory.scm.supplier.portal.mapper.ScmSupplierPortalIdentityMapper;
import com.bory.scm.supplier.portal.mapper.ScmSupplierPortalRequestLogMapper;
import com.bory.scm.supplier.portal.service.IScmSupplierPortalService;
import com.bory.scm.supplier.portal.vo.ScmSupplierPortalVOs.IdentityVO;
import com.bory.scm.supplier.portal.vo.ScmSupplierPortalVOs.PortalAccessContextVO;
import com.bory.scm.supplier.portal.vo.ScmSupplierPortalVOs.PortalRequestContextVO;

class ScmSupplierPortalServiceImplTest
{
    private ScmSupplierPortalIdentityMapper identityMapper;
    private ScmSupplierPortalRequestLogMapper requestLogMapper;
    private ScmSupplierMapper supplierMapper;
    private IScmSupplierPortalService service;

    @BeforeEach
    void setUp() throws Exception
    {
        initTableInfo(ScmSupplierPortalIdentity.class);
        initTableInfo(ScmSupplierPortalRequestLog.class);
        identityMapper = mock(ScmSupplierPortalIdentityMapper.class);
        requestLogMapper = mock(ScmSupplierPortalRequestLogMapper.class);
        supplierMapper = mock(ScmSupplierMapper.class);
        when(identityMapper.insert(any(ScmSupplierPortalIdentity.class))).thenReturn(1);
        when(identityMapper.updateById(any(ScmSupplierPortalIdentity.class))).thenReturn(1);
        when(requestLogMapper.insert(any(ScmSupplierPortalRequestLog.class))).thenReturn(1);
        when(requestLogMapper.updateById(any(ScmSupplierPortalRequestLog.class))).thenReturn(1);
        Class<?> impl = Class.forName("com.bory.scm.supplier.portal.service.impl.ScmSupplierPortalServiceImpl");
        service = (IScmSupplierPortalService) impl
                .getConstructor(ScmSupplierPortalIdentityMapper.class,
                        ScmSupplierPortalRequestLogMapper.class, ScmSupplierMapper.class)
                .newInstance(identityMapper, requestLogMapper, supplierMapper);
    }

    private static void initTableInfo(Class<?> type)
    {
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        TableInfoHelper.initTableInfo(assistant, type);
    }

    private static ScmSupplier supplier(Long id, String cooperationStatus)
    {
        ScmSupplier supplier = new ScmSupplier();
        supplier.setId(id);
        supplier.setCooperationStatus(cooperationStatus);
        return supplier;
    }

    private static ScmSupplierPortalIdentity identity(Long id, Long supplierId, String status,
            long version)
    {
        ScmSupplierPortalIdentity identity = new ScmSupplierPortalIdentity();
        identity.setId(id);
        identity.setPortalSystem("SUPPLIER_PORTAL");
        identity.setExternalUserId("ext-user-1");
        identity.setExternalUsername("supplier-user");
        identity.setSupplierId(supplierId);
        identity.setSupplierContactId(800L);
        identity.setIdentityStatus(status);
        identity.setPermissionVersion(version);
        identity.setEffectiveAt(LocalDateTime.of(2026, 12, 1, 0, 0));
        identity.setBoundBy(1L);
        identity.setBoundAt(LocalDateTime.of(2026, 12, 1, 0, 0));
        identity.setCreatedAt(LocalDateTime.of(2026, 12, 1, 0, 0));
        return identity;
    }

    private static PortalRequestBeginRequest beginRequest(String requestId, String idemKey,
            String digest, Long claimedSupplierId, LocalDateTime startedAt)
    {
        return new PortalRequestBeginRequest("SUPPLIER_PORTAL", requestId, idemKey,
                "ext-user-1", claimedSupplierId, "ORDER_CONFIRM", "ORDER", digest, startedAt);
    }

    @Test
    void bindDisableAndRebindIncrementPermissionVersionAndKeepSingleIdentity()
    {
        when(identityMapper.selectByPortalUser("SUPPLIER_PORTAL", "ext-user-1")).thenReturn(null);
        when(supplierMapper.selectById(10L))
                .thenReturn(supplier(10L, ScmSupplierConstants.COOPERATION_ACTIVE));
        IdentityBindRequest bind = new IdentityBindRequest("SUPPLIER_PORTAL", "ext-user-1",
                "supplier-user", 10L, 800L, 1L, LocalDateTime.of(2026, 12, 1, 0, 0), null);
        IdentityVO created = service.bindIdentity(bind);

        assertEquals("ACTIVE", created.identityStatus());
        assertEquals(1L, created.permissionVersion());
        assertEquals(10L, created.supplierId());
        assertEquals(1L, created.boundBy());
        verify(identityMapper).insert(any(ScmSupplierPortalIdentity.class));

        ScmSupplierPortalIdentity active = identity(101L, 10L, "ACTIVE", 1L);
        when(identityMapper.selectByPortalUser("SUPPLIER_PORTAL", "ext-user-1"))
                .thenReturn(active);
        ServiceException duplicate = assertThrows(ServiceException.class,
                () -> service.bindIdentity(bind));
        assertEquals("门户身份已绑定", duplicate.getMessage());
        assertEquals(HttpStatus.CONFLICT, duplicate.getCode().intValue());
        verify(identityMapper, never()).updateById(any(ScmSupplierPortalIdentity.class));

        when(identityMapper.selectByIdForUpdate(101L)).thenReturn(active);
        IdentityVO disabled = service.changeIdentityStatus(101L, "DISABLED", "联系人离职",
                2L, LocalDateTime.of(2026, 12, 2, 9, 0));
        assertEquals("DISABLED", disabled.identityStatus());
        assertEquals(2L, disabled.permissionVersion());
        assertEquals(2L, disabled.disabledBy());
        assertEquals("联系人离职", disabled.disabledReason());
        verify(identityMapper).updateById(active);

        IdentityVO rebound = service.changeIdentityStatus(101L, "ACTIVE", null, 3L,
                LocalDateTime.of(2026, 12, 3, 9, 0));
        assertEquals("ACTIVE", rebound.identityStatus());
        assertEquals(3L, rebound.permissionVersion());
        assertNull(active.getDisabledBy());
        assertNull(active.getDisabledAt());
        assertNull(active.getDisabledReason());
    }

    @Test
    void bindIdentityReusesDisabledIdentityForSameSupplier()
    {
        ScmSupplierPortalIdentity disabled = identity(102L, 10L, "DISABLED", 3L);
        disabled.setExternalUsername("old-name");
        disabled.setSupplierContactId(800L);
        disabled.setDisabledBy(2L);
        disabled.setDisabledAt(LocalDateTime.of(2026, 12, 2, 9, 0));
        disabled.setDisabledReason("联系人离职");
        disabled.setExpireAt(LocalDateTime.of(2026, 12, 20, 0, 0));
        when(identityMapper.selectByPortalUser("SUPPLIER_PORTAL", "ext-user-1"))
                .thenReturn(disabled);
        when(supplierMapper.selectById(10L))
                .thenReturn(supplier(10L, ScmSupplierConstants.COOPERATION_ACTIVE));
        LocalDateTime effectiveAt = LocalDateTime.of(2026, 12, 10, 0, 0);
        LocalDateTime expireAt = LocalDateTime.of(2027, 1, 1, 0, 0);

        IdentityVO rebound = service.bindIdentity(new IdentityBindRequest("SUPPLIER_PORTAL",
                "ext-user-1", "new-name", 10L, 810L, 9L, effectiveAt, expireAt));

        assertEquals(102L, rebound.id());
        assertEquals("ACTIVE", rebound.identityStatus());
        assertEquals(4L, rebound.permissionVersion());
        assertEquals(10L, rebound.supplierId());
        assertEquals(810L, rebound.supplierContactId());
        assertEquals("new-name", rebound.externalUsername());
        assertEquals(9L, rebound.boundBy());
        assertEquals(effectiveAt, rebound.effectiveAt());
        assertEquals(expireAt, rebound.expireAt());
        assertNull(rebound.disabledBy());
        assertNull(rebound.disabledAt());
        assertNull(rebound.disabledReason());
        assertNotNull(rebound.boundAt());
        assertNotNull(rebound.updatedAt());
        verify(identityMapper, never()).insert(any(ScmSupplierPortalIdentity.class));
        verify(identityMapper).updateById(disabled);
    }

    @Test
    void bindIdentityRejectsCrossSupplierRebindForActiveAndDisabledIdentity()
    {
        ScmSupplierPortalIdentity active = identity(101L, 10L, "ACTIVE", 1L);
        active.setSupplierContactId(800L);
        when(identityMapper.selectByPortalUser("SUPPLIER_PORTAL", "ext-user-1"))
                .thenReturn(active);
        when(supplierMapper.selectById(20L))
                .thenReturn(supplier(20L, ScmSupplierConstants.COOPERATION_ACTIVE));
        IdentityBindRequest crossSupplier = new IdentityBindRequest("SUPPLIER_PORTAL",
                "ext-user-1", "other-user", 20L, 900L, 9L,
                LocalDateTime.of(2026, 12, 10, 0, 0), null);

        ServiceException activeConflict = assertThrows(ServiceException.class,
                () -> service.bindIdentity(crossSupplier));
        assertEquals("门户身份已绑定其他供应商，不可跨供应商改绑", activeConflict.getMessage());
        assertEquals(HttpStatus.CONFLICT, activeConflict.getCode().intValue());
        assertEquals(10L, active.getSupplierId());
        assertEquals(800L, active.getSupplierContactId());
        assertEquals("ACTIVE", active.getIdentityStatus());
        assertEquals(1L, active.getPermissionVersion());
        assertEquals("supplier-user", active.getExternalUsername());
        verify(identityMapper, never()).updateById(any(ScmSupplierPortalIdentity.class));
        verify(identityMapper, never()).insert(any(ScmSupplierPortalIdentity.class));

        ScmSupplierPortalIdentity disabled = identity(102L, 10L, "DISABLED", 3L);
        disabled.setExternalUsername("old-name");
        disabled.setSupplierContactId(800L);
        disabled.setDisabledBy(2L);
        LocalDateTime disabledAt = LocalDateTime.of(2026, 12, 2, 9, 0);
        disabled.setDisabledAt(disabledAt);
        disabled.setDisabledReason("联系人离职");
        when(identityMapper.selectByPortalUser("SUPPLIER_PORTAL", "ext-user-1"))
                .thenReturn(disabled);

        ServiceException disabledConflict = assertThrows(ServiceException.class,
                () -> service.bindIdentity(crossSupplier));
        assertEquals("门户身份已绑定其他供应商，不可跨供应商改绑", disabledConflict.getMessage());
        assertEquals(HttpStatus.CONFLICT, disabledConflict.getCode().intValue());
        assertEquals(10L, disabled.getSupplierId());
        assertEquals(800L, disabled.getSupplierContactId());
        assertEquals("DISABLED", disabled.getIdentityStatus());
        assertEquals(3L, disabled.getPermissionVersion());
        assertEquals("old-name", disabled.getExternalUsername());
        assertEquals(2L, disabled.getDisabledBy());
        assertEquals(disabledAt, disabled.getDisabledAt());
        assertEquals("联系人离职", disabled.getDisabledReason());
        verify(identityMapper, never()).updateById(any(ScmSupplierPortalIdentity.class));
        verify(identityMapper, never()).insert(any(ScmSupplierPortalIdentity.class));
    }

    @Test
    void bindIdentityRejectsMissingOrDeletedSupplier()
    {
        when(supplierMapper.selectById(30L)).thenReturn(null);
        IdentityBindRequest missingSupplier = new IdentityBindRequest("SUPPLIER_PORTAL",
                "ext-user-1", "supplier-user", 30L, 800L, 1L,
                LocalDateTime.of(2026, 12, 1, 0, 0), null);
        ServiceException missing = assertThrows(ServiceException.class,
                () -> service.bindIdentity(missingSupplier));
        assertEquals("供应商不存在或已删除，禁止门户绑定", missing.getMessage());

        ScmSupplier deletedSupplier = supplier(31L, ScmSupplierConstants.COOPERATION_ACTIVE);
        deletedSupplier.setDeleted(1);
        when(supplierMapper.selectById(31L)).thenReturn(deletedSupplier);
        IdentityBindRequest deletedRequest = new IdentityBindRequest("SUPPLIER_PORTAL",
                "ext-user-1", "supplier-user", 31L, 800L, 1L,
                LocalDateTime.of(2026, 12, 1, 0, 0), null);
        ServiceException deleted = assertThrows(ServiceException.class,
                () -> service.bindIdentity(deletedRequest));
        assertEquals("供应商不存在或已删除，禁止门户绑定", deleted.getMessage());

        verify(supplierMapper).selectById(30L);
        verify(supplierMapper).selectById(31L);
        verify(identityMapper, never()).insert(any(ScmSupplierPortalIdentity.class));
        verify(identityMapper, never()).updateById(any(ScmSupplierPortalIdentity.class));
    }

    @Test
    void bindIdentityRejectsNonActiveSupplier()
    {
        when(supplierMapper.selectById(10L))
                .thenReturn(supplier(10L, ScmSupplierConstants.COOPERATION_SUSPENDED));
        IdentityBindRequest suspendedRequest = new IdentityBindRequest("SUPPLIER_PORTAL",
                "ext-user-1", "supplier-user", 10L, 800L, 1L,
                LocalDateTime.of(2026, 12, 1, 0, 0), null);
        ServiceException suspended = assertThrows(ServiceException.class,
                () -> service.bindIdentity(suspendedRequest));
        assertEquals("供应商非合作状态，禁止门户绑定", suspended.getMessage());

        when(supplierMapper.selectById(20L))
                .thenReturn(supplier(20L, ScmSupplierConstants.COOPERATION_TERMINATED));
        IdentityBindRequest terminatedRequest = new IdentityBindRequest("SUPPLIER_PORTAL",
                "ext-user-2", "supplier-user", 20L, 800L, 1L,
                LocalDateTime.of(2026, 12, 1, 0, 0), null);
        ServiceException terminated = assertThrows(ServiceException.class,
                () -> service.bindIdentity(terminatedRequest));
        assertEquals("供应商非合作状态，禁止门户绑定", terminated.getMessage());

        when(supplierMapper.selectById(20L)).thenReturn(supplier(20L, null));
        ServiceException missingStatus = assertThrows(ServiceException.class,
                () -> service.bindIdentity(terminatedRequest));
        assertEquals("供应商非合作状态，禁止门户绑定", missingStatus.getMessage());

        verify(supplierMapper).selectById(10L);
        verify(supplierMapper, times(2)).selectById(20L);
        verify(identityMapper, never()).insert(any(ScmSupplierPortalIdentity.class));
        verify(identityMapper, never()).updateById(any(ScmSupplierPortalIdentity.class));
    }

    @Test
    void authorizeUsesIdentityMappingAndEnforcesSupplierStatus()
    {
        ScmSupplierPortalIdentity identity = identity(101L, 10L, "ACTIVE", 5L);
        when(identityMapper.selectByPortalUser("SUPPLIER_PORTAL", "ext-user-1"))
                .thenReturn(identity);
        when(supplierMapper.selectById(10L)).thenReturn(supplier(10L, "ACTIVE"));
        AtomicReference<ScmSupplierPortalIdentity> updated = new AtomicReference<>();
        when(identityMapper.updateById(any(ScmSupplierPortalIdentity.class))).thenAnswer(inv -> {
            updated.set(inv.getArgument(0));
            return 1;
        });

        PortalAccessContextVO context = service.authorizePortalAccess(
                new PortalAccessRequest("SUPPLIER_PORTAL", "ext-user-1", 10L,
                        LocalDateTime.of(2026, 12, 5, 10, 0)));
        assertEquals(10L, context.supplierId());
        assertEquals(5L, context.permissionVersion());
        assertEquals(800L, context.supplierContactId());
        assertEquals(LocalDateTime.of(2026, 12, 5, 10, 0), updated.get().getLastAccessAt());

        ServiceException mismatch = assertThrows(ServiceException.class,
                () -> service.authorizePortalAccess(
                        new PortalAccessRequest("SUPPLIER_PORTAL", "ext-user-1", 99L,
                                LocalDateTime.of(2026, 12, 5, 10, 0))));
        assertEquals("门户请求供应商与身份绑定不一致", mismatch.getMessage());

        when(supplierMapper.selectById(10L)).thenReturn(supplier(10L, "SUSPENDED"));
        ServiceException suspended = assertThrows(ServiceException.class,
                () -> service.authorizePortalAccess(
                        new PortalAccessRequest("SUPPLIER_PORTAL", "ext-user-1", null,
                                LocalDateTime.of(2026, 12, 5, 10, 0))));
        assertEquals("供应商非合作状态，禁止门户访问", suspended.getMessage());

        ScmSupplierPortalIdentity disabled = identity(102L, 10L, "DISABLED", 4L);
        when(identityMapper.selectByPortalUser("SUPPLIER_PORTAL", "ext-user-2"))
                .thenReturn(disabled);
        ServiceException unavailable = assertThrows(ServiceException.class,
                () -> service.authorizePortalAccess(
                        new PortalAccessRequest("SUPPLIER_PORTAL", "ext-user-2", null,
                                LocalDateTime.of(2026, 12, 5, 10, 0))));
        assertEquals("门户身份不可用", unavailable.getMessage());
    }

    @Test
    void beginRequestIsIdempotentPerSupplierAndRejectsDigestConflict()
    {
        ScmSupplierPortalIdentity identity = identity(101L, 10L, "ACTIVE", 5L);
        when(identityMapper.selectByPortalUser("SUPPLIER_PORTAL", "ext-user-1"))
                .thenReturn(identity);
        when(supplierMapper.selectById(10L)).thenReturn(supplier(10L, "ACTIVE"));
        when(requestLogMapper.selectByIdempotencyKey("SUPPLIER_PORTAL", "IDEM-1"))
                .thenReturn(null);
        when(requestLogMapper.selectByRequestId("SUPPLIER_PORTAL", "REQ-1")).thenReturn(null);
        AtomicReference<ScmSupplierPortalRequestLog> saved = new AtomicReference<>();
        when(requestLogMapper.insert(any(ScmSupplierPortalRequestLog.class))).thenAnswer(inv -> {
            saved.set(inv.getArgument(0));
            return 1;
        });

        PortalRequestBeginRequest request = beginRequest("REQ-1", "IDEM-1", "digest-a", 10L,
                LocalDateTime.of(2026, 12, 5, 10, 0));
        PortalRequestContextVO created = service.beginPortalRequest(request);
        assertFalse(created.replay());
        assertEquals("PROCESSING", created.requestStatus());
        assertEquals(10L, created.supplierId());
        assertEquals("SUPPLIER_PORTAL", created.portalSystem());
        assertEquals("REQ-1", created.requestId());
        verify(requestLogMapper, times(1)).insert(any(ScmSupplierPortalRequestLog.class));

        when(requestLogMapper.selectByIdempotencyKey("SUPPLIER_PORTAL", "IDEM-1"))
                .thenReturn(saved.get());
        PortalRequestContextVO replay = service.beginPortalRequest(request);
        assertTrue(replay.replay());
        assertEquals(created.id(), replay.id());
        verify(requestLogMapper, times(1)).insert(any(ScmSupplierPortalRequestLog.class));

        PortalRequestBeginRequest differentDigest = beginRequest("REQ-1", "IDEM-1", "digest-b",
                10L, LocalDateTime.of(2026, 12, 5, 10, 0));
        ServiceException digestConflict = assertThrows(ServiceException.class,
                () -> service.beginPortalRequest(differentDigest));
        assertEquals("幂等键已被不同请求内容占用", digestConflict.getMessage());

        ScmSupplierPortalIdentity otherSupplier = identity(103L, 20L, "ACTIVE", 1L);
        otherSupplier.setExternalUserId("ext-user-2");
        when(identityMapper.selectByPortalUser("SUPPLIER_PORTAL", "ext-user-2"))
                .thenReturn(otherSupplier);
        when(supplierMapper.selectById(20L)).thenReturn(supplier(20L, "ACTIVE"));
        PortalRequestBeginRequest crossSupplier = new PortalRequestBeginRequest(
                "SUPPLIER_PORTAL", "REQ-2", "IDEM-1", "ext-user-2", null,
                "ORDER_CONFIRM", "ORDER", "digest-a",
                LocalDateTime.of(2026, 12, 5, 10, 5));
        ServiceException isolated = assertThrows(ServiceException.class,
                () -> service.beginPortalRequest(crossSupplier));
        assertEquals("幂等键已被不同请求内容占用", isolated.getMessage());
    }

    @Test
    void completeRequestRecordsResultAndRejectsSecondCompletion()
    {
        when(identityMapper.selectByPortalUser("SUPPLIER_PORTAL", "ext-user-1"))
                .thenReturn(identity(101L, 10L, "ACTIVE", 5L));
        when(supplierMapper.selectById(10L)).thenReturn(supplier(10L, "ACTIVE"));
        when(requestLogMapper.selectByIdempotencyKey(any(), any())).thenReturn(null);
        when(requestLogMapper.selectByRequestId(any(), any())).thenReturn(null);
        AtomicReference<ScmSupplierPortalRequestLog> saved = new AtomicReference<>();
        when(requestLogMapper.insert(any(ScmSupplierPortalRequestLog.class))).thenAnswer(inv -> {
            saved.set(inv.getArgument(0));
            return 1;
        });
        LocalDateTime startedAt = LocalDateTime.of(2026, 12, 5, 10, 0, 0);
        PortalRequestContextVO created = service.beginPortalRequest(
                beginRequest("REQ-9", null, "digest-9", null, startedAt));
        when(requestLogMapper.selectByIdForUpdate(created.id())).thenReturn(saved.get());

        PortalRequestContextVO completed = service.completePortalRequest(
                new PortalRequestCompleteRequest(created.id(), "SUCCEEDED", "resp-digest",
                        null, LocalDateTime.of(2026, 12, 5, 10, 0, 2, 500_000_000)));
        assertEquals("SUCCEEDED", completed.requestStatus());
        assertEquals(2500L, completed.durationMs());
        assertEquals("resp-digest", completed.responseDigest());
        verify(requestLogMapper).updateById(saved.get());

        ServiceException repeated = assertThrows(ServiceException.class,
                () -> service.completePortalRequest(new PortalRequestCompleteRequest(
                        created.id(), "FAILED", "resp-2", "ERR", startedAt.plusSeconds(3))));
        assertEquals("门户请求已处理完成", repeated.getMessage());
        verify(requestLogMapper, never()).deleteById(anyLong());
    }
}
