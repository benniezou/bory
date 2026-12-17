package com.bory.gad.resource.usage;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.BusinessNumberGenerator;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.resource.archive.constants.ResourceArchiveConstants;
import com.bory.gad.resource.archive.domain.ResourceArchive;
import com.bory.gad.resource.archive.mapper.ResourceArchiveMapper;
import com.bory.gad.resource.usage.constants.UsageConstants;
import com.bory.gad.resource.usage.domain.ResourceInspection;
import com.bory.gad.resource.usage.dto.ResourceInspectionActionRequest;
import com.bory.gad.resource.usage.dto.ResourceInspectionQuery;
import com.bory.gad.resource.usage.dto.ResourceInspectionUpsertRequest;
import com.bory.gad.resource.usage.mapper.ResourceInspectionMapper;
import com.bory.gad.resource.usage.service.impl.ResourceInspectionServiceImpl;
import com.bory.gad.resource.usage.service.impl.ResourceInspectionTxService;
import com.bory.gad.resource.usage.vo.ResourceInspectionVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.LocalDateTime;
import java.util.List;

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
 * 办公资源检查记录守卫：查询/详情、创建字段与枚举校验（FAIL/CONDITIONAL 必填检查发现、状态固定 COMPLETED、
 * 检查人默认操作人、检查时间默认当前）、可检查资源拦截、单号生成与幂等重放、已取消记录禁止修改/重复取消。
 */
class ResourceInspectionGuardTest extends ResourceUsageGuardTestBase {

    private static final String BIZ = UsageConstants.BIZ_INSPECTION;

    private ResourceInspectionTxService txService;

    private ResourceInspectionMapper inspectionMapper;

    private ResourceArchiveMapper archiveMapper;

    private BusinessNumberGenerator numberGenerator;

    private IdempotencyGuard idempotencyGuard;

    private CompanyScopeResolver companyScopeResolver;

    private ResourceInspectionServiceImpl service;

    @BeforeEach
    void setUp() {
        txService = mock(ResourceInspectionTxService.class);
        inspectionMapper = mock(ResourceInspectionMapper.class);
        archiveMapper = mock(ResourceArchiveMapper.class);
        numberGenerator = mock(BusinessNumberGenerator.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        companyScopeResolver = mock(CompanyScopeResolver.class);
        service = new ResourceInspectionServiceImpl(txService, inspectionMapper, archiveMapper,
                numberGenerator, idempotencyGuard, companyScopeResolver);
        when(idempotencyGuard.requireKey("k")).thenReturn("k");
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);
    }

    // ------------------------------------------------------------ 辅助

    private ResourceInspection inspection(long id, long companyId, String status) {
        ResourceInspection inspection = new ResourceInspection();
        inspection.setId(id);
        inspection.setCompanyId(companyId);
        inspection.setInspectionNo("GAD-RIN-000001");
        inspection.setResourceId(10L);
        inspection.setInspectionType("PERIODIC");
        inspection.setPlannedAt(LocalDateTime.of(2026, 12, 20, 9, 0));
        inspection.setInspectedAt(LocalDateTime.of(2026, 12, 20, 9, 30));
        inspection.setInspectorId(8L);
        inspection.setResultStatus("PASS");
        inspection.setStatus(status);
        inspection.setCreatedAt(LocalDateTime.of(2026, 12, 20, 9, 35));
        return inspection;
    }

    private ResourceArchive resource(long id, long companyId, String status) {
        ResourceArchive resource = new ResourceArchive();
        resource.setId(id);
        resource.setCompanyId(companyId);
        resource.setResourceName("灭火器");
        resource.setManagementMode(ResourceArchiveConstants.MODE_INDIVIDUAL);
        resource.setStatus(status);
        return resource;
    }

    private ResourceInspectionUpsertRequest createRequest() {
        ResourceInspectionUpsertRequest request = new ResourceInspectionUpsertRequest();
        request.setCompanyId(1L);
        request.setResourceId(10L);
        request.setInspectionType(" periodic ");
        request.setInspectedAt(LocalDateTime.of(2026, 12, 20, 9, 30));
        request.setResultStatus(" pass ");
        request.setRuleVersion(1);
        return request;
    }

    private ResourceInspectionActionRequest actionRequest(String reason) {
        ResourceInspectionActionRequest request = new ResourceInspectionActionRequest();
        request.setReason(reason);
        return request;
    }

    // ------------------------------------------------------------ 查询 / 详情

    @Test
    void page_rejectsNullQuery() {
        ServiceException ex = assertThrows(ServiceException.class, () -> service.page(null));
        assertTrue(ex.getMessage().contains("查询条件不能为空"));
    }

    @Test
    void page_rejectsMissingCompanyId() {
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.page(new ResourceInspectionQuery()));

        assertTrue(ex.getMessage().contains("缺少公司ID"));
        verify(inspectionMapper, never()).selectPage(any(), any());
    }

    @Test
    void page_returnsMappedRecords() {
        ResourceInspectionQuery query = new ResourceInspectionQuery();
        query.setCompanyId(1L);
        query.setResourceId(10L);
        query.setStatus("completed");
        query.setInspectionType("periodic");
        query.setResultStatus("pass");
        query.setKeyword(" GAD-RIN ");
        ResourceInspection inspection = inspection(600L, 1L, UsageConstants.INSPECTION_STATUS_COMPLETED);
        inspection.setFindingDescription("运行正常");
        inspection.setCorrectiveAction("无");
        inspection.setNextInspectionAt(LocalDateTime.of(2027, 3, 20, 9, 0));
        inspection.setRuleVersion(1);
        Page<ResourceInspection> source = new Page<>(1, 10);
        source.setTotal(1);
        source.setRecords(List.of(inspection));
        when(inspectionMapper.selectPage(any(Page.class), any())).thenReturn(source);

        var result = service.page(query);

        assertEquals(1, result.getRecords().size());
        ResourceInspectionVO vo = result.getRecords().get(0);
        assertEquals("600", vo.getId());
        assertEquals("1", vo.getCompanyId());
        assertEquals("GAD-RIN-000001", vo.getInspectionNo());
        assertEquals("10", vo.getResourceId());
        assertEquals("PERIODIC", vo.getInspectionType());
        assertEquals("2026-12-20 09:00:00", vo.getPlannedAt());
        assertEquals("2026-12-20 09:30:00", vo.getInspectedAt());
        assertEquals("8", vo.getInspectorId());
        assertEquals("PASS", vo.getResultStatus());
        assertEquals("运行正常", vo.getFindingDescription());
        assertEquals("无", vo.getCorrectiveAction());
        assertEquals("2027-03-20 09:00:00", vo.getNextInspectionAt());
        assertEquals(1, vo.getRuleVersion());
        assertEquals("COMPLETED", vo.getStatus());
        assertEquals("2026-12-20 09:35:00", vo.getCreatedAt());
    }

    @Test
    void page_handlesNullMapperResult() {
        ResourceInspectionQuery query = new ResourceInspectionQuery();
        query.setCompanyId(1L);
        when(inspectionMapper.selectPage(any(Page.class), any())).thenReturn(null);

        var result = service.page(query);

        assertEquals(0, result.getRecords().size());
        assertEquals(0, result.getTotal());
    }

    @Test
    void detail_rejectsCompanyMismatch() {
        when(inspectionMapper.selectById(600L)).thenReturn(
                inspection(600L, 2L, UsageConstants.INSPECTION_STATUS_COMPLETED));

        ServiceException ex = assertThrows(ServiceException.class, () -> service.detail(1L, 600L));

        assertTrue(ex.getMessage().contains("检查记录不存在或无权访问"));
    }

    @Test
    void detail_returnsMappedVO() {
        when(inspectionMapper.selectById(600L)).thenReturn(
                inspection(600L, 1L, UsageConstants.INSPECTION_STATUS_COMPLETED));

        ResourceInspectionVO vo = service.detail(1L, 600L);

        assertEquals("600", vo.getId());
        assertEquals("GAD-RIN-000001", vo.getInspectionNo());
        assertEquals("PASS", vo.getResultStatus());
        assertEquals("COMPLETED", vo.getStatus());
    }

    // ------------------------------------------------------------ 新建

    @Test
    void create_rejectsNullRequest() {
        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(null, "k"));
        assertTrue(ex.getMessage().contains("请求体不能为空"));
    }

    @Test
    void create_rejectsMissingCompanyId() {
        ResourceInspectionUpsertRequest request = createRequest();
        request.setCompanyId(null);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(request, "k"));

        assertTrue(ex.getMessage().contains("缺少公司ID"));
    }

    @Test
    void create_rejectsMissingResourceId() {
        ResourceInspectionUpsertRequest request = createRequest();
        request.setResourceId(null);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(request, "k"));

        assertTrue(ex.getMessage().contains("检查资源ID不能为空"));
    }

    @Test
    void create_rejectsInvalidInspectionType() {
        ResourceInspectionUpsertRequest request = createRequest();
        request.setInspectionType("UNKNOWN");

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(request, "k"));

        assertTrue(ex.getMessage().contains("检查类型不正确：UNKNOWN"));
    }

    @Test
    void create_rejectsMissingResultStatus() {
        ResourceInspectionUpsertRequest request = createRequest();
        request.setResultStatus(" ");

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(request, "k"));

        assertTrue(ex.getMessage().contains("检查结果不能为空"));
    }

    @Test
    void create_rejectsInvalidResultStatus() {
        ResourceInspectionUpsertRequest request = createRequest();
        request.setResultStatus("OK");

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(request, "k"));

        assertTrue(ex.getMessage().contains("检查结果不正确：OK"));
    }

    @Test
    void create_rejectsFailWithoutFindingDescription() {
        ResourceInspectionUpsertRequest request = createRequest();
        request.setResultStatus("FAIL");
        request.setFindingDescription("  ");

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(request, "k"));

        assertTrue(ex.getMessage().contains("不合格/有条件通过须填写检查发现"));
    }

    @Test
    void create_rejectsConditionalWithoutFindingDescription() {
        ResourceInspectionUpsertRequest request = createRequest();
        request.setResultStatus("CONDITIONAL");
        request.setFindingDescription(null);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(request, "k"));

        assertTrue(ex.getMessage().contains("不合格/有条件通过须填写检查发现"));
    }

    @Test
    void create_rejectsNonCompletedInitialStatus() {
        ResourceInspectionUpsertRequest request = createRequest();
        request.setStatus("PLANNED");

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(request, "k"));

        assertTrue(ex.getMessage().contains("检查记录创建时状态只能为 COMPLETED"));
        verify(archiveMapper, never()).selectById(any());
    }

    @Test
    void create_rejectsNonPositiveInspectorId() {
        ResourceInspectionUpsertRequest request = createRequest();
        request.setInspectorId(0L);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(request, "k"));

        assertTrue(ex.getMessage().contains("检查人ID不能为空"));
    }

    @Test
    void create_rejectsMissingResource() {
        when(archiveMapper.selectById(10L)).thenReturn(null);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(createRequest(), "k"));

        assertTrue(ex.getMessage().contains("检查资源不存在或无权访问"));
        verify(txService, never()).create(any(), any(), anyString(), anyString());
    }

    @Test
    void create_rejectsBlockedResource() {
        when(archiveMapper.selectById(10L)).thenReturn(
                resource(10L, 1L, ResourceArchiveConstants.STATUS_SCRAPPED));

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(createRequest(), "k"));

        assertTrue(ex.getMessage().contains("资源当前状态不允许检查：SCRAPPED"));
    }

    @Test
    void create_rejectsFailedNumberGeneration() {
        when(archiveMapper.selectById(10L)).thenReturn(
                resource(10L, 1L, ResourceArchiveConstants.STATUS_AVAILABLE));
        when(numberGenerator.next(UsageConstants.NUMBER_INSPECTION, null)).thenReturn("");

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(createRequest(), "k"));

        assertTrue(ex.getMessage().contains("检查单号生成失败"));
        verify(txService, never()).create(any(), any(), anyString(), anyString());
    }

    @Test
    void create_defaultsInspectorAndInspectedAt() {
        ResourceInspectionUpsertRequest request = createRequest();
        request.setInspectedAt(null);
        when(archiveMapper.selectById(10L)).thenReturn(
                resource(10L, 1L, ResourceArchiveConstants.STATUS_AVAILABLE));
        when(numberGenerator.next(UsageConstants.NUMBER_INSPECTION, null)).thenReturn("GAD-RIN-000001");
        when(txService.create(any(), any(), anyString(), anyString())).thenReturn(600L);

        String id = service.create(request, "k");

        assertEquals("600", id);
        ArgumentCaptor<ResourceInspection> captor = ArgumentCaptor.forClass(ResourceInspection.class);
        verify(txService).create(captor.capture(), eq(operator), eq("k"), anyString());
        ResourceInspection saved = captor.getValue();
        assertEquals(1L, saved.getCompanyId());
        assertEquals("GAD-RIN-000001", saved.getInspectionNo());
        assertEquals(10L, saved.getResourceId());
        assertEquals("PERIODIC", saved.getInspectionType());
        assertEquals("PASS", saved.getResultStatus());
        assertEquals(2L, saved.getInspectorId());
        assertNotNull(saved.getInspectedAt());
        assertEquals(UsageConstants.INSPECTION_STATUS_COMPLETED, saved.getStatus());
        assertEquals(1, saved.getRuleVersion());
    }

    @Test
    void create_keepsExplicitInspectorAndFinding() {
        ResourceInspectionUpsertRequest request = createRequest();
        request.setInspectorId(9L);
        request.setResultStatus("FAIL");
        request.setFindingDescription(" 压力不足 ");
        request.setCorrectiveAction(" 更换灭火器 ");
        request.setNextInspectionAt(LocalDateTime.of(2027, 1, 20, 9, 0));
        when(archiveMapper.selectById(10L)).thenReturn(
                resource(10L, 1L, ResourceArchiveConstants.STATUS_AVAILABLE));
        when(numberGenerator.next(UsageConstants.NUMBER_INSPECTION, null)).thenReturn("GAD-RIN-000001");
        when(txService.create(any(), any(), anyString(), anyString())).thenReturn(600L);

        service.create(request, "k");

        ArgumentCaptor<ResourceInspection> captor = ArgumentCaptor.forClass(ResourceInspection.class);
        verify(txService).create(captor.capture(), eq(operator), eq("k"), anyString());
        ResourceInspection saved = captor.getValue();
        assertEquals(9L, saved.getInspectorId());
        assertEquals("FAIL", saved.getResultStatus());
        assertEquals("压力不足", saved.getFindingDescription());
        assertEquals("更换灭火器", saved.getCorrectiveAction());
        assertEquals(LocalDateTime.of(2027, 1, 20, 9, 0), saved.getNextInspectionAt());
    }

    @Test
    void create_replaysIdempotentResult() {
        when(idempotencyGuard.findReplayResult(eq(BIZ), eq("k"), anyString())).thenReturn(600L);

        String id = service.create(createRequest(), "k");

        assertEquals("600", id);
        verify(archiveMapper, never()).selectById(any());
        verify(numberGenerator, never()).next(anyString(), any());
        verify(txService, never()).create(any(), any(), anyString(), anyString());
    }

    // ------------------------------------------------------------ 修改

    @Test
    void update_rejectsNullRequest() {
        ServiceException ex = assertThrows(ServiceException.class, () -> service.update(600L, null, "k"));
        assertTrue(ex.getMessage().contains("请求体不能为空"));
    }

    @Test
    void update_rejectsFailWithoutFindingDescription() {
        ResourceInspectionUpsertRequest request = createRequest();
        request.setResultStatus("FAIL");

        ServiceException ex = assertThrows(ServiceException.class, () -> service.update(600L, request, "k"));

        assertTrue(ex.getMessage().contains("不合格/有条件通过须填写检查发现"));
        verify(inspectionMapper, never()).selectById(any());
    }

    @Test
    void update_rejectsCancelledRecord() {
        when(inspectionMapper.selectById(600L)).thenReturn(
                inspection(600L, 1L, UsageConstants.INSPECTION_STATUS_CANCELLED));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.update(600L, createRequest(), "k"));

        assertTrue(ex.getMessage().contains("已取消的检查记录不允许修改"));
        verify(txService, never()).update(any(), any(), any(), anyString(), anyString());
    }

    @Test
    void update_succeedsForCompletedRecord() {
        ResourceInspection current = inspection(600L, 1L, UsageConstants.INSPECTION_STATUS_COMPLETED);
        when(inspectionMapper.selectById(600L)).thenReturn(current);
        ResourceInspectionUpsertRequest request = createRequest();
        request.setResultStatus("FAIL");
        request.setFindingDescription(" 存在隐患 ");
        request.setCorrectiveAction(" 立即整改 ");
        request.setInspectorId(9L);

        service.update(600L, request, "k");

        ArgumentCaptor<ResourceInspection> patchCaptor = ArgumentCaptor.forClass(ResourceInspection.class);
        verify(txService).update(eq(current), patchCaptor.capture(), eq(operator), eq("k"), anyString());
        ResourceInspection patch = patchCaptor.getValue();
        assertEquals(600L, patch.getId());
        assertEquals("PERIODIC", patch.getInspectionType());
        assertEquals("FAIL", patch.getResultStatus());
        assertEquals("存在隐患", patch.getFindingDescription());
        assertEquals("立即整改", patch.getCorrectiveAction());
        assertEquals(9L, patch.getInspectorId());
    }

    @Test
    void update_replaysIdempotentResult() {
        when(idempotencyGuard.findReplayResult(eq(BIZ), eq("k"), anyString())).thenReturn(600L);

        service.update(600L, createRequest(), "k");

        verify(inspectionMapper, never()).selectById(any());
        verify(txService, never()).update(any(), any(), any(), anyString(), anyString());
    }

    // ------------------------------------------------------------ 取消

    @Test
    void cancel_succeedsWithNullRequest() {
        ResourceInspection current = inspection(600L, 1L, UsageConstants.INSPECTION_STATUS_COMPLETED);
        when(inspectionMapper.selectById(600L)).thenReturn(current);

        service.cancel(1L, 600L, null, "k");

        verify(txService).cancel(eq(current), isNull(), eq(operator), eq("k"), anyString());
    }

    @Test
    void cancel_succeedsWithReason() {
        ResourceInspection current = inspection(600L, 1L, UsageConstants.INSPECTION_STATUS_COMPLETED);
        when(inspectionMapper.selectById(600L)).thenReturn(current);

        service.cancel(1L, 600L, actionRequest(" 记录有误 "), "k");

        verify(txService).cancel(eq(current), eq("记录有误"), eq(operator), eq("k"), anyString());
    }

    @Test
    void cancel_rejectsAlreadyCancelledRecord() {
        when(inspectionMapper.selectById(600L)).thenReturn(
                inspection(600L, 1L, UsageConstants.INSPECTION_STATUS_CANCELLED));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.cancel(1L, 600L, null, "k"));

        assertTrue(ex.getMessage().contains("检查记录已取消，不能重复取消"));
        verify(txService, never()).cancel(any(), any(), any(), anyString(), anyString());
    }

    @Test
    void cancel_replaysIdempotentResult() {
        when(idempotencyGuard.findReplayResult(eq(BIZ), eq("k"), anyString())).thenReturn(600L);

        service.cancel(1L, 600L, null, "k");

        verify(inspectionMapper, never()).selectById(any());
        verify(txService, never()).cancel(any(), any(), any(), anyString(), anyString());
    }
}
