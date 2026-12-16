package com.bory.gad.base.config;

import com.bory.common.exception.ServiceException;
import com.bory.gad.base.BaseGuardTestBase;
import com.bory.gad.base.BaseTestSupport;
import com.bory.gad.base.config.constants.ConfigConstants;
import com.bory.gad.base.config.domain.ServiceConfig;
import com.bory.gad.base.config.domain.ServiceConfigHistory;
import com.bory.gad.base.config.dto.ServiceConfigUpsertRequest;
import com.bory.gad.base.config.mapper.ServiceConfigHistoryMapper;
import com.bory.gad.base.config.mapper.ServiceConfigMapper;
import com.bory.gad.base.config.service.impl.ServiceConfigServiceImpl;
import com.bory.gad.base.config.service.impl.ServiceConfigTxService;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 行政服务配置：同公司分组+键唯一、值类型白名单、新建默认 v1 与历史、
 * 修改原因必填且递增版本并写前后值历史、启停切换、按启用取值缺失抛错。
 */
class ServiceConfigServiceImplGuardTest extends BaseGuardTestBase {

    private ServiceConfigTxService txService;

    private ServiceConfigMapper configMapper;

    private ServiceConfigHistoryMapper historyMapper;

    private IdempotencyGuard idempotencyGuard;

    private CompanyScopeResolver companyScopeResolver;

    private ServiceConfigServiceImpl service;

    @BeforeAll
    static void initTables() {
        BaseTestSupport.initTableInfo();
    }

    @BeforeEach
    void setUp() {
        txService = mock(ServiceConfigTxService.class);
        configMapper = mock(ServiceConfigMapper.class);
        historyMapper = mock(ServiceConfigHistoryMapper.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        companyScopeResolver = mock(CompanyScopeResolver.class);
        service = new ServiceConfigServiceImpl(txService, configMapper, historyMapper, idempotencyGuard,
                companyScopeResolver);
        when(idempotencyGuard.requireKey("k")).thenReturn("k");
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);
    }

    private ServiceConfigUpsertRequest createRequest() {
        ServiceConfigUpsertRequest request = new ServiceConfigUpsertRequest();
        request.setCompanyId(1L);
        request.setConfigGroup("PRINT");
        request.setConfigKey("retryTimes");
        request.setConfigName("打印重试次数");
        request.setConfigValue("3");
        request.setValueType("NUMBER");
        return request;
    }

    private ServiceConfig config(long id, String value, int versionNo, int isEnabled) {
        ServiceConfig config = new ServiceConfig();
        config.setId(id);
        config.setCompanyId(1L);
        config.setConfigGroup("PRINT");
        config.setConfigKey("retryTimes");
        config.setConfigName("打印重试次数");
        config.setConfigValue(value);
        config.setValueType(ConfigConstants.TYPE_NUMBER);
        config.setIsEnabled(isEnabled);
        config.setVersionNo(versionNo);
        return config;
    }

    @Test
    void create_rejectsDuplicateGroupKey() {
        when(configMapper.selectCount(any())).thenReturn(1L);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(createRequest(), "k"));

        assertTrue(ex.getMessage().contains("该公司下配置分组与配置键已存在"));
        verify(txService, never()).create(any(), any(), any(), anyString(), anyString());
    }

    @Test
    void create_rejectsInvalidValueType() {
        ServiceConfigUpsertRequest request = createRequest();
        request.setValueType("XML");

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(request, "k"));

        assertTrue(ex.getMessage().contains("配置值类型不正确"));
        verify(txService, never()).create(any(), any(), any(), anyString(), anyString());
    }

    @Test
    void create_createsConfigAndHistoryV1() {
        when(configMapper.selectCount(any())).thenReturn(0L);
        when(txService.create(any(ServiceConfig.class), any(ServiceConfigHistory.class), eq(operator), eq("k"),
                anyString())).thenReturn(55L);

        String result = service.create(createRequest(), "k");

        assertEquals("55", result);
        ArgumentCaptor<ServiceConfig> configCaptor = ArgumentCaptor.forClass(ServiceConfig.class);
        ArgumentCaptor<ServiceConfigHistory> historyCaptor = ArgumentCaptor.forClass(ServiceConfigHistory.class);
        verify(txService).create(configCaptor.capture(), historyCaptor.capture(), eq(operator), eq("k"),
                anyString());
        ServiceConfig saved = configCaptor.getValue();
        assertEquals(1, saved.getVersionNo());
        assertEquals(1, saved.getIsEnabled());
        assertEquals(ConfigConstants.TYPE_NUMBER, saved.getValueType());
        assertEquals("PRINT", saved.getConfigGroup());
        assertEquals("retryTimes", saved.getConfigKey());
        assertEquals("3", saved.getConfigValue());
        assertEquals(1L, saved.getCompanyId());
        ServiceConfigHistory history = historyCaptor.getValue();
        assertEquals(1, history.getVersionNo());
        assertNull(history.getBeforeValue());
        assertEquals("3", history.getAfterValue());
        assertEquals("新建配置", history.getChangeReason());
        assertEquals(2L, history.getOperatorId());
        assertNotNull(history.getOperatedAt());
    }

    @Test
    void update_requiresChangeReason() {
        when(txService.selectInCompany(1L, 20L)).thenReturn(config(20L, "3", 1, 1));
        ServiceConfigUpsertRequest request = createRequest();
        request.setId(20L);
        request.setConfigValue("5");

        ServiceException ex = assertThrows(ServiceException.class, () -> service.update(request, "k"));

        assertTrue(ex.getMessage().contains("变更原因不能为空"));
        verify(txService, never()).update(any(), any(), any(), any(), any(), anyString(), anyString());
    }

    @Test
    void update_rejectsInvalidValueType() {
        when(txService.selectInCompany(1L, 20L)).thenReturn(config(20L, "3", 1, 1));
        ServiceConfigUpsertRequest request = createRequest();
        request.setId(20L);
        request.setConfigValue("5");
        request.setValueType("DATE");
        request.setChangeReason("调整重试");

        ServiceException ex = assertThrows(ServiceException.class, () -> service.update(request, "k"));

        assertTrue(ex.getMessage().contains("配置值类型不正确"));
        verify(txService, never()).update(any(), any(), any(), any(), any(), anyString(), anyString());
    }

    @Test
    void update_bumpsVersionAndWritesHistory() {
        ServiceConfig current = config(20L, "10", 1, 1);
        when(txService.selectInCompany(1L, 20L)).thenReturn(current);
        ServiceConfigUpsertRequest request = createRequest();
        request.setId(20L);
        request.setConfigValue("20");
        request.setChangeReason("重试次数调大");

        service.update(request, "k");

        ArgumentCaptor<ServiceConfig> patchCaptor = ArgumentCaptor.forClass(ServiceConfig.class);
        ArgumentCaptor<ServiceConfigHistory> historyCaptor = ArgumentCaptor.forClass(ServiceConfigHistory.class);
        verify(txService).update(eq(1L), eq(current), patchCaptor.capture(), historyCaptor.capture(),
                eq(operator), eq("k"), anyString());
        ServiceConfig patch = patchCaptor.getValue();
        assertEquals(2, patch.getVersionNo());
        assertEquals("20", patch.getConfigValue());
        assertEquals(ConfigConstants.TYPE_NUMBER, patch.getValueType());
        assertEquals(2L, patch.getUpdatedBy());
        assertNotNull(patch.getUpdatedAt());
        assertNull(patch.getConfigGroup());
        assertNull(patch.getIsEnabled());
        ServiceConfigHistory history = historyCaptor.getValue();
        assertEquals(2, history.getVersionNo());
        assertEquals("10", history.getBeforeValue());
        assertEquals("20", history.getAfterValue());
        assertEquals("重试次数调大", history.getChangeReason());
        assertEquals(2L, history.getOperatorId());
        assertNotNull(history.getOperatedAt());
    }

    @Test
    void enable_togglesWithAudit() {
        ServiceConfig disabled = config(20L, "3", 1, 0);
        when(txService.selectInCompany(1L, 20L)).thenReturn(disabled);

        service.enable(1L, 20L, "k");

        ArgumentCaptor<ServiceConfig> enableCaptor = ArgumentCaptor.forClass(ServiceConfig.class);
        verify(txService).toggle(eq(1L), eq(disabled), enableCaptor.capture(),
                eq(ConfigConstants.ACTION_ENABLE), isNull(), eq(operator), eq("k"), anyString());
        assertEquals(1, enableCaptor.getValue().getIsEnabled());

        ServiceConfig enabled = config(20L, "3", 1, 1);
        when(txService.selectInCompany(1L, 20L)).thenReturn(enabled);

        service.disable(1L, 20L, "k");

        ArgumentCaptor<ServiceConfig> disableCaptor = ArgumentCaptor.forClass(ServiceConfig.class);
        verify(txService).toggle(eq(1L), eq(enabled), disableCaptor.capture(),
                eq(ConfigConstants.ACTION_DISABLE), isNull(), eq(operator), eq("k"), anyString());
        assertEquals(0, disableCaptor.getValue().getIsEnabled());
    }

    @Test
    void resolveValue_returnsEnabledOrThrows() {
        when(configMapper.selectOne(any())).thenReturn(null);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.resolveValue(1L, "PRINT", "retryTimes"));
        assertTrue(ex.getMessage().contains("未找到可用的服务配置：PRINT/retryTimes"));

        when(configMapper.selectOne(any())).thenReturn(config(20L, "30", 1, 1));

        assertEquals("30", service.resolveValue(1L, "PRINT", "retryTimes"));
    }
}
