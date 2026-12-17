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
import com.bory.gad.resource.usage.domain.ResourceMaintenance;
import com.bory.gad.resource.usage.domain.ResourceMaintenanceLine;
import com.bory.gad.resource.usage.dto.ResourceMaintenanceActionRequest;
import com.bory.gad.resource.usage.dto.ResourceMaintenanceFinishRequest;
import com.bory.gad.resource.usage.dto.ResourceMaintenanceLineRequest;
import com.bory.gad.resource.usage.dto.ResourceMaintenanceLinesRequest;
import com.bory.gad.resource.usage.dto.ResourceMaintenanceQuery;
import com.bory.gad.resource.usage.dto.ResourceMaintenanceUpsertRequest;
import com.bory.gad.resource.usage.mapper.ResourceMaintenanceLineMapper;
import com.bory.gad.resource.usage.mapper.ResourceMaintenanceMapper;
import com.bory.gad.resource.usage.service.impl.ResourceMaintenanceServiceImpl;
import com.bory.gad.resource.usage.service.impl.ResourceMaintenanceTxService;
import com.bory.gad.resource.usage.vo.ResourceMaintenanceLineVO;
import com.bory.gad.resource.usage.vo.ResourceMaintenanceVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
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
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 办公资源维护守卫：建单字段/类型枚举/计划时间窗/费用非负/明细校验与可维护资源校验、单号生成与幂等重放、
 * 草稿修改与明细替换状态门槛、计划/开始（资源可维护）/完成（维护结果必填）/验收（制单人回避）/取消。
 */
class ResourceMaintenanceGuardTest extends ResourceUsageGuardTestBase {

    private static final String BIZ = UsageConstants.BIZ_MAINTENANCE;

    private ResourceMaintenanceTxService txService;

    private ResourceMaintenanceMapper maintenanceMapper;

    private ResourceMaintenanceLineMapper lineMapper;

    private ResourceArchiveMapper archiveMapper;

    private BusinessNumberGenerator numberGenerator;

    private IdempotencyGuard idempotencyGuard;

    private CompanyScopeResolver companyScopeResolver;

    private ResourceMaintenanceServiceImpl service;

    @BeforeEach
    void setUp() {
        txService = mock(ResourceMaintenanceTxService.class);
        maintenanceMapper = mock(ResourceMaintenanceMapper.class);
        lineMapper = mock(ResourceMaintenanceLineMapper.class);
        archiveMapper = mock(ResourceArchiveMapper.class);
        numberGenerator = mock(BusinessNumberGenerator.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        companyScopeResolver = mock(CompanyScopeResolver.class);
        service = new ResourceMaintenanceServiceImpl(txService, maintenanceMapper, lineMapper, archiveMapper,
                numberGenerator, idempotencyGuard, companyScopeResolver);
        when(idempotencyGuard.requireKey("k")).thenReturn("k");
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);
    }

    // ------------------------------------------------------------ 辅助

    private ResourceMaintenance maintenance(long id, long companyId, String status) {
        ResourceMaintenance maintenance = new ResourceMaintenance();
        maintenance.setId(id);
        maintenance.setCompanyId(companyId);
        maintenance.setMaintenanceNo("GAD-RM-000001");
        maintenance.setResourceId(10L);
        maintenance.setMaintenanceType("REPAIR");
        maintenance.setSourceType("FAULT");
        maintenance.setMaintenanceContent("更换滤芯");
        maintenance.setStatus(status);
        maintenance.setCreatedBy(7L);
        return maintenance;
    }

    private ResourceArchive resource(long id, long companyId, String status) {
        ResourceArchive resource = new ResourceArchive();
        resource.setId(id);
        resource.setCompanyId(companyId);
        resource.setResourceName("投影仪");
        resource.setManagementMode(ResourceArchiveConstants.MODE_INDIVIDUAL);
        resource.setStatus(status);
        return resource;
    }

    private ResourceMaintenanceLineRequest lineRequest(String itemCode, String itemName, String standardDesc,
                                                       String resultDesc, String resultStatus,
                                                       BigDecimal costAmount, String remark) {
        ResourceMaintenanceLineRequest request = new ResourceMaintenanceLineRequest();
        request.setItemCode(itemCode);
        request.setItemName(itemName);
        request.setStandardDesc(standardDesc);
        request.setResultDesc(resultDesc);
        request.setResultStatus(resultStatus);
        request.setCostAmount(costAmount);
        request.setRemark(remark);
        return request;
    }

    private ResourceMaintenanceUpsertRequest createRequest() {
        ResourceMaintenanceUpsertRequest request = new ResourceMaintenanceUpsertRequest();
        request.setCompanyId(1L);
        request.setResourceId(10L);
        request.setMaintenanceType(" repair ");
        request.setSourceType(" fault ");
        request.setPlanStartAt(LocalDateTime.of(2026, 12, 20, 9, 0));
        request.setPlanEndAt(LocalDateTime.of(2026, 12, 20, 11, 0));
        request.setProviderId(20L);
        request.setResponsibleId(21L);
        request.setMaintenanceContent(" 更换滤芯 ");
        request.setCostAmount(new BigDecimal("120.50"));
        request.setCurrencyCode(" CNY ");
        request.setRuleVersion(1);
        request.setLines(List.of(lineRequest(" FILTER ", " 滤芯 ", " 规格A ", " 已更换 ", " pass ",
                new BigDecimal("80.00"), " 备注 ")));
        return request;
    }

    private ResourceMaintenanceActionRequest actionRequest(String reason) {
        ResourceMaintenanceActionRequest request = new ResourceMaintenanceActionRequest();
        request.setReason(reason);
        return request;
    }

    private ResourceMaintenanceFinishRequest finishRequest(String resultDescription) {
        ResourceMaintenanceFinishRequest request = new ResourceMaintenanceFinishRequest();
        request.setResultDescription(resultDescription);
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
                () -> service.page(new ResourceMaintenanceQuery()));

        assertTrue(ex.getMessage().contains("缺少公司ID"));
        verify(maintenanceMapper, never()).selectPage(any(), any());
    }

    @Test
    void page_returnsMappedRecords() {
        ResourceMaintenanceQuery query = new ResourceMaintenanceQuery();
        query.setCompanyId(1L);
        query.setResourceId(10L);
        query.setStatus("planned");
        query.setMaintenanceType("repair");
        query.setSourceType("fault");
        query.setKeyword(" GAD-RM ");
        ResourceMaintenance maintenance = maintenance(500L, 1L, UsageConstants.MAINTENANCE_STATUS_PLANNED);
        maintenance.setPlanStartAt(LocalDateTime.of(2026, 12, 20, 9, 0));
        maintenance.setPlanEndAt(LocalDateTime.of(2026, 12, 20, 11, 0));
        maintenance.setActualStartAt(LocalDateTime.of(2026, 12, 20, 9, 5));
        maintenance.setActualEndAt(LocalDateTime.of(2026, 12, 20, 10, 30));
        maintenance.setProviderId(20L);
        maintenance.setResponsibleId(21L);
        maintenance.setResultDescription("已修复");
        maintenance.setCostAmount(new BigDecimal("120.50"));
        maintenance.setCurrencyCode("CNY");
        maintenance.setAcceptedBy(8L);
        maintenance.setAcceptedAt(LocalDateTime.of(2026, 12, 20, 12, 0));
        maintenance.setRuleVersion(1);
        maintenance.setCreatedAt(LocalDateTime.of(2026, 12, 19, 8, 0));
        maintenance.setUpdatedAt(LocalDateTime.of(2026, 12, 20, 12, 0));
        Page<ResourceMaintenance> source = new Page<>(1, 10);
        source.setTotal(1);
        source.setRecords(List.of(maintenance));
        when(maintenanceMapper.selectPage(any(Page.class), any())).thenReturn(source);

        var result = service.page(query);

        assertEquals(1, result.getRecords().size());
        ResourceMaintenanceVO vo = result.getRecords().get(0);
        assertEquals("500", vo.getId());
        assertEquals("1", vo.getCompanyId());
        assertEquals("GAD-RM-000001", vo.getMaintenanceNo());
        assertEquals("10", vo.getResourceId());
        assertEquals("REPAIR", vo.getMaintenanceType());
        assertEquals("FAULT", vo.getSourceType());
        assertEquals("2026-12-20 09:00:00", vo.getPlanStartAt());
        assertEquals("2026-12-20 11:00:00", vo.getPlanEndAt());
        assertEquals("2026-12-20 09:05:00", vo.getActualStartAt());
        assertEquals("2026-12-20 10:30:00", vo.getActualEndAt());
        assertEquals("20", vo.getProviderId());
        assertEquals("21", vo.getResponsibleId());
        assertEquals("更换滤芯", vo.getMaintenanceContent());
        assertEquals("已修复", vo.getResultDescription());
        assertEquals("120.50", vo.getCostAmount());
        assertEquals("CNY", vo.getCurrencyCode());
        assertEquals("PLANNED", vo.getStatus());
        assertEquals("8", vo.getAcceptedBy());
        assertEquals("2026-12-20 12:00:00", vo.getAcceptedAt());
        assertEquals(1, vo.getRuleVersion());
        assertEquals("7", vo.getCreatedBy());
        assertEquals("2026-12-19 08:00:00", vo.getCreatedAt());
        assertEquals("2026-12-20 12:00:00", vo.getUpdatedAt());
        assertNull(vo.getLines());
    }

    @Test
    void page_handlesNullMapperResult() {
        ResourceMaintenanceQuery query = new ResourceMaintenanceQuery();
        query.setCompanyId(1L);
        when(maintenanceMapper.selectPage(any(Page.class), any())).thenReturn(null);

        var result = service.page(query);

        assertEquals(0, result.getRecords().size());
        assertEquals(0, result.getTotal());
    }

    @Test
    void detail_rejectsCompanyMismatch() {
        when(maintenanceMapper.selectById(500L)).thenReturn(
                maintenance(500L, 2L, UsageConstants.MAINTENANCE_STATUS_DRAFT));

        ServiceException ex = assertThrows(ServiceException.class, () -> service.detail(1L, 500L));

        assertTrue(ex.getMessage().contains("维护任务不存在或无权访问"));
        verify(lineMapper, never()).selectList(any());
    }

    @Test
    void detail_includesLines() {
        when(maintenanceMapper.selectById(500L)).thenReturn(
                maintenance(500L, 1L, UsageConstants.MAINTENANCE_STATUS_DRAFT));
        ResourceMaintenanceLine line = new ResourceMaintenanceLine();
        line.setId(600L);
        line.setMaintenanceId(500L);
        line.setLineNo(1);
        line.setItemCode("FILTER");
        line.setItemName("滤芯");
        line.setStandardDesc("规格A");
        line.setResultDesc("已更换");
        line.setResultStatus("PASS");
        line.setCostAmount(new BigDecimal("80.00"));
        line.setRemark("备注");
        line.setCreatedAt(LocalDateTime.of(2026, 12, 19, 8, 0));
        when(lineMapper.selectList(any())).thenReturn(List.of(line));

        ResourceMaintenanceVO detail = service.detail(1L, 500L);

        assertNotNull(detail.getLines());
        assertEquals(1, detail.getLines().size());
        ResourceMaintenanceLineVO lineVO = detail.getLines().get(0);
        assertEquals("600", lineVO.getId());
        assertEquals("500", lineVO.getMaintenanceId());
        assertEquals(1, lineVO.getLineNo());
        assertEquals("FILTER", lineVO.getItemCode());
        assertEquals("滤芯", lineVO.getItemName());
        assertEquals("规格A", lineVO.getStandardDesc());
        assertEquals("已更换", lineVO.getResultDesc());
        assertEquals("PASS", lineVO.getResultStatus());
        assertEquals("80.00", lineVO.getCostAmount());
        assertEquals("备注", lineVO.getRemark());
        assertEquals("2026-12-19 08:00:00", lineVO.getCreatedAt());
    }

    // ------------------------------------------------------------ 新建

    @Test
    void create_rejectsNullRequest() {
        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(null, "k"));
        assertTrue(ex.getMessage().contains("请求体不能为空"));
    }

    @Test
    void create_rejectsMissingCompanyId() {
        ResourceMaintenanceUpsertRequest request = createRequest();
        request.setCompanyId(null);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(request, "k"));

        assertTrue(ex.getMessage().contains("缺少公司ID"));
    }

    @Test
    void create_rejectsMissingResourceId() {
        ResourceMaintenanceUpsertRequest request = createRequest();
        request.setResourceId(null);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(request, "k"));

        assertTrue(ex.getMessage().contains("维护资源ID不能为空"));
    }

    @Test
    void create_rejectsUnknownMaintenanceType() {
        ResourceMaintenanceUpsertRequest request = createRequest();
        request.setMaintenanceType("UNKNOWN");

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(request, "k"));

        assertTrue(ex.getMessage().contains("维护类型不正确：UNKNOWN"));
    }

    @Test
    void create_rejectsUnknownSourceType() {
        ResourceMaintenanceUpsertRequest request = createRequest();
        request.setSourceType(" ");

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(request, "k"));

        assertTrue(ex.getMessage().contains("来源类型不能为空"));
    }

    @Test
    void create_rejectsInvalidPlanWindow() {
        ResourceMaintenanceUpsertRequest request = createRequest();
        LocalDateTime same = LocalDateTime.of(2026, 12, 20, 9, 0);
        request.setPlanStartAt(same);
        request.setPlanEndAt(same);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(request, "k"));

        assertTrue(ex.getMessage().contains("计划结束时间必须晚于计划开始时间"));
    }

    @Test
    void create_rejectsNegativeCost() {
        ResourceMaintenanceUpsertRequest request = createRequest();
        request.setCostAmount(new BigDecimal("-0.01"));

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(request, "k"));

        assertTrue(ex.getMessage().contains("维护费用不能为负数"));
    }

    @Test
    void create_rejectsBlankItemCode() {
        ResourceMaintenanceUpsertRequest request = createRequest();
        request.setLines(List.of(lineRequest(" ", "滤芯", null, null, null, null, null)));

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(request, "k"));

        assertTrue(ex.getMessage().contains("维护项目编码不能为空"));
    }

    @Test
    void create_rejectsInvalidLineResultStatus() {
        ResourceMaintenanceUpsertRequest request = createRequest();
        request.setLines(List.of(lineRequest("FILTER", "滤芯", null, null, "DONE", null, null)));

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(request, "k"));

        assertTrue(ex.getMessage().contains("项目结果不正确：DONE"));
    }

    @Test
    void create_rejectsNegativeLineCost() {
        ResourceMaintenanceUpsertRequest request = createRequest();
        request.setLines(List.of(lineRequest("FILTER", "滤芯", null, null, null, new BigDecimal("-1"), null)));

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(request, "k"));

        assertTrue(ex.getMessage().contains("项目费用不能为负数"));
    }

    @Test
    void create_rejectsMissingResource() {
        when(archiveMapper.selectById(10L)).thenReturn(null);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(createRequest(), "k"));

        assertTrue(ex.getMessage().contains("维护资源不存在或无权访问"));
        verify(txService, never()).create(any(), any(), any(), anyString(), anyString());
    }

    @Test
    void create_rejectsBlockedResource() {
        when(archiveMapper.selectById(10L)).thenReturn(
                resource(10L, 1L, ResourceArchiveConstants.STATUS_CLOSED));

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(createRequest(), "k"));

        assertTrue(ex.getMessage().contains("资源当前状态不允许维护：CLOSED"));
    }

    @Test
    void create_rejectsFailedNumberGeneration() {
        when(archiveMapper.selectById(10L)).thenReturn(
                resource(10L, 1L, ResourceArchiveConstants.STATUS_AVAILABLE));
        when(numberGenerator.next(UsageConstants.NUMBER_MAINTENANCE, null)).thenReturn(" ");

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(createRequest(), "k"));

        assertTrue(ex.getMessage().contains("维护单号生成失败"));
        verify(txService, never()).create(any(), any(), any(), anyString(), anyString());
    }

    @Test
    void create_generatesNumberAndPersistsDraft() {
        when(archiveMapper.selectById(10L)).thenReturn(
                resource(10L, 1L, ResourceArchiveConstants.STATUS_AVAILABLE));
        when(numberGenerator.next(UsageConstants.NUMBER_MAINTENANCE, null)).thenReturn("GAD-RM-000001");
        when(txService.create(any(), any(), any(), anyString(), anyString())).thenReturn(500L);

        String id = service.create(createRequest(), "k");

        assertEquals("500", id);
        ArgumentCaptor<ResourceMaintenance> maintenanceCaptor =
                ArgumentCaptor.forClass(ResourceMaintenance.class);
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<ResourceMaintenanceLine>> linesCaptor = ArgumentCaptor.forClass(List.class);
        verify(txService).create(maintenanceCaptor.capture(), linesCaptor.capture(), eq(operator), eq("k"),
                anyString());
        ResourceMaintenance saved = maintenanceCaptor.getValue();
        assertNull(saved.getId());
        assertEquals(1L, saved.getCompanyId());
        assertEquals("GAD-RM-000001", saved.getMaintenanceNo());
        assertEquals(10L, saved.getResourceId());
        assertEquals("REPAIR", saved.getMaintenanceType());
        assertEquals("FAULT", saved.getSourceType());
        assertEquals("更换滤芯", saved.getMaintenanceContent());
        assertEquals(0, new BigDecimal("120.50").compareTo(saved.getCostAmount()));
        assertEquals("CNY", saved.getCurrencyCode());
        assertEquals(20L, saved.getProviderId());
        assertEquals(21L, saved.getResponsibleId());
        assertEquals(1, saved.getRuleVersion());
        assertEquals(2L, saved.getCreatedBy());
        assertEquals(UsageConstants.MAINTENANCE_STATUS_DRAFT, saved.getStatus());
        List<ResourceMaintenanceLine> lines = linesCaptor.getValue();
        assertEquals(1, lines.size());
        ResourceMaintenanceLine line = lines.get(0);
        assertEquals(1, line.getLineNo());
        assertEquals("FILTER", line.getItemCode());
        assertEquals("滤芯", line.getItemName());
        assertEquals("规格A", line.getStandardDesc());
        assertEquals("已更换", line.getResultDesc());
        assertEquals("PASS", line.getResultStatus());
        assertEquals(0, new BigDecimal("80.00").compareTo(line.getCostAmount()));
        assertEquals("备注", line.getRemark());
    }

    @Test
    void create_replaysIdempotentResult() {
        when(idempotencyGuard.findReplayResult(eq(BIZ), eq("k"), anyString())).thenReturn(500L);

        String id = service.create(createRequest(), "k");

        assertEquals("500", id);
        verify(archiveMapper, never()).selectById(any());
        verify(numberGenerator, never()).next(anyString(), any());
        verify(txService, never()).create(any(), any(), any(), anyString(), anyString());
    }

    // ------------------------------------------------------------ 修改 / 明细替换

    @Test
    void update_rejectsNonDraftStatus() {
        when(maintenanceMapper.selectById(500L)).thenReturn(
                maintenance(500L, 1L, UsageConstants.MAINTENANCE_STATUS_PLANNED));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.update(500L, createRequest(), "k"));

        assertTrue(ex.getMessage().contains("仅草稿状态的维护任务允许修改，当前状态：PLANNED"));
        verify(txService, never()).update(any(), any(), any(), anyString(), anyString());
    }

    @Test
    void update_rejectsBlockedResource() {
        when(maintenanceMapper.selectById(500L)).thenReturn(
                maintenance(500L, 1L, UsageConstants.MAINTENANCE_STATUS_DRAFT));
        when(archiveMapper.selectById(10L)).thenReturn(
                resource(10L, 1L, ResourceArchiveConstants.STATUS_SCRAPPED));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.update(500L, createRequest(), "k"));

        assertTrue(ex.getMessage().contains("资源当前状态不允许维护：SCRAPPED"));
        verify(txService, never()).update(any(), any(), any(), anyString(), anyString());
    }

    @Test
    void update_succeedsForDraft() {
        ResourceMaintenance current = maintenance(500L, 1L, UsageConstants.MAINTENANCE_STATUS_DRAFT);
        when(maintenanceMapper.selectById(500L)).thenReturn(current);
        when(archiveMapper.selectById(10L)).thenReturn(
                resource(10L, 1L, ResourceArchiveConstants.STATUS_AVAILABLE));
        ResourceMaintenanceUpsertRequest request = createRequest();
        request.setMaintenanceContent(" 新维护内容 ");

        service.update(500L, request, "k");

        ArgumentCaptor<ResourceMaintenance> patchCaptor = ArgumentCaptor.forClass(ResourceMaintenance.class);
        verify(txService).update(eq(current), patchCaptor.capture(), eq(operator), eq("k"), anyString());
        assertEquals(500L, patchCaptor.getValue().getId());
        assertEquals("新维护内容", patchCaptor.getValue().getMaintenanceContent());
    }

    @Test
    void update_replaysIdempotentResult() {
        when(idempotencyGuard.findReplayResult(eq(BIZ), eq("k"), anyString())).thenReturn(500L);

        service.update(500L, createRequest(), "k");

        verify(maintenanceMapper, never()).selectById(any());
        verify(txService, never()).update(any(), any(), any(), anyString(), anyString());
    }

    @Test
    void replaceLines_rejectsNullRequest() {
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.replaceLines(1L, 500L, null, "k"));
        assertTrue(ex.getMessage().contains("请求体不能为空"));
    }

    @Test
    void replaceLines_rejectsNullLines() {
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.replaceLines(1L, 500L, new ResourceMaintenanceLinesRequest(), "k"));
        assertTrue(ex.getMessage().contains("维护项目明细不能为空"));
    }

    @Test
    void replaceLines_rejectsNonEditableStatus() {
        when(maintenanceMapper.selectById(500L)).thenReturn(
                maintenance(500L, 1L, UsageConstants.MAINTENANCE_STATUS_PROCESSING));
        ResourceMaintenanceLinesRequest request = new ResourceMaintenanceLinesRequest();
        request.setLines(List.of(lineRequest("FILTER", "滤芯", null, null, null, null, null)));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.replaceLines(1L, 500L, request, "k"));

        assertTrue(ex.getMessage().contains("仅草稿或已计划状态的维护任务允许维护明细，当前状态：PROCESSING"));
        verify(txService, never()).replaceLines(any(), any(), any(), anyString(), anyString());
    }

    @Test
    void replaceLines_succeedsForPlanned() {
        ResourceMaintenance current = maintenance(500L, 1L, UsageConstants.MAINTENANCE_STATUS_PLANNED);
        when(maintenanceMapper.selectById(500L)).thenReturn(current);
        ResourceMaintenanceLinesRequest request = new ResourceMaintenanceLinesRequest();
        request.setLines(List.of(lineRequest("FILTER", "滤芯", null, null, null, null, null)));

        service.replaceLines(1L, 500L, request, "k");

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<ResourceMaintenanceLine>> linesCaptor = ArgumentCaptor.forClass(List.class);
        verify(txService).replaceLines(eq(current), linesCaptor.capture(), eq(operator), eq("k"), anyString());
        assertEquals(1, linesCaptor.getValue().size());
        assertEquals("FILTER", linesCaptor.getValue().get(0).getItemCode());
        assertEquals(1, linesCaptor.getValue().get(0).getLineNo());
    }

    @Test
    void replaceLines_replaysIdempotentResult() {
        when(idempotencyGuard.findReplayResult(eq(BIZ), eq("k"), anyString())).thenReturn(500L);
        ResourceMaintenanceLinesRequest request = new ResourceMaintenanceLinesRequest();
        request.setLines(List.of());

        service.replaceLines(1L, 500L, request, "k");

        verify(maintenanceMapper, never()).selectById(any());
        verify(txService, never()).replaceLines(any(), any(), any(), anyString(), anyString());
    }

    // ------------------------------------------------------------ 计划 / 开始

    @Test
    void plan_rejectsNonDraftStatus() {
        when(maintenanceMapper.selectById(500L)).thenReturn(
                maintenance(500L, 1L, UsageConstants.MAINTENANCE_STATUS_PLANNED));

        ServiceException ex = assertThrows(ServiceException.class, () -> service.plan(1L, 500L, "k"));

        assertTrue(ex.getMessage().contains("仅草稿状态的维护任务允许计划，当前状态：PLANNED"));
        verify(txService, never()).plan(any(), any(), anyString(), anyString());
    }

    @Test
    void plan_succeeds() {
        ResourceMaintenance current = maintenance(500L, 1L, UsageConstants.MAINTENANCE_STATUS_DRAFT);
        when(maintenanceMapper.selectById(500L)).thenReturn(current);

        service.plan(1L, 500L, "k");

        verify(txService).plan(eq(current), eq(operator), eq("k"), anyString());
    }

    @Test
    void plan_replaysIdempotentResult() {
        when(idempotencyGuard.findReplayResult(eq(BIZ), eq("k"), anyString())).thenReturn(500L);

        service.plan(1L, 500L, "k");

        verify(maintenanceMapper, never()).selectById(any());
        verify(txService, never()).plan(any(), any(), anyString(), anyString());
    }

    @Test
    void start_rejectsNonPlannedStatus() {
        when(maintenanceMapper.selectById(500L)).thenReturn(
                maintenance(500L, 1L, UsageConstants.MAINTENANCE_STATUS_DRAFT));

        ServiceException ex = assertThrows(ServiceException.class, () -> service.start(1L, 500L, "k"));

        assertTrue(ex.getMessage().contains("仅已计划状态的维护任务允许开始，当前状态：DRAFT"));
        verify(archiveMapper, never()).selectById(any());
    }

    @Test
    void start_rejectsMissingResource() {
        when(maintenanceMapper.selectById(500L)).thenReturn(
                maintenance(500L, 1L, UsageConstants.MAINTENANCE_STATUS_PLANNED));
        when(archiveMapper.selectById(10L)).thenReturn(null);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.start(1L, 500L, "k"));

        assertTrue(ex.getMessage().contains("维护资源不存在或无权访问"));
        verify(txService, never()).start(any(), any(), any(), anyString(), anyString());
    }

    @Test
    void start_succeeds() {
        ResourceMaintenance current = maintenance(500L, 1L, UsageConstants.MAINTENANCE_STATUS_PLANNED);
        when(maintenanceMapper.selectById(500L)).thenReturn(current);
        ResourceArchive archive = resource(10L, 1L, ResourceArchiveConstants.STATUS_AVAILABLE);
        when(archiveMapper.selectById(10L)).thenReturn(archive);

        service.start(1L, 500L, "k");

        verify(txService).start(eq(current), eq(archive), eq(operator), eq("k"), anyString());
    }

    @Test
    void start_replaysIdempotentResult() {
        when(idempotencyGuard.findReplayResult(eq(BIZ), eq("k"), anyString())).thenReturn(500L);

        service.start(1L, 500L, "k");

        verify(maintenanceMapper, never()).selectById(any());
        verify(txService, never()).start(any(), any(), any(), anyString(), anyString());
    }

    // ------------------------------------------------------------ 完成 / 验收 / 取消

    @Test
    void finish_rejectsNullRequest() {
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.finish(1L, 500L, null, "k"));
        assertTrue(ex.getMessage().contains("请求体不能为空"));
    }

    @Test
    void finish_rejectsBlankResultDescription() {
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.finish(1L, 500L, finishRequest(" "), "k"));
        assertTrue(ex.getMessage().contains("维护结果不能为空"));
    }

    @Test
    void finish_rejectsNonProcessingStatus() {
        when(maintenanceMapper.selectById(500L)).thenReturn(
                maintenance(500L, 1L, UsageConstants.MAINTENANCE_STATUS_PLANNED));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.finish(1L, 500L, finishRequest("已修复"), "k"));

        assertTrue(ex.getMessage().contains("仅处理中状态的维护任务允许完成，当前状态：PLANNED"));
        verify(txService, never()).finish(any(), any(), any(), anyString(), anyString());
    }

    @Test
    void finish_succeeds() {
        ResourceMaintenance current = maintenance(500L, 1L, UsageConstants.MAINTENANCE_STATUS_PROCESSING);
        when(maintenanceMapper.selectById(500L)).thenReturn(current);

        service.finish(1L, 500L, finishRequest(" 已修复 "), "k");

        verify(txService).finish(eq(current), eq("已修复"), eq(operator), eq("k"), anyString());
    }

    @Test
    void finish_replaysIdempotentResult() {
        when(idempotencyGuard.findReplayResult(eq(BIZ), eq("k"), anyString())).thenReturn(500L);

        service.finish(1L, 500L, finishRequest("已修复"), "k");

        verify(maintenanceMapper, never()).selectById(any());
        verify(txService, never()).finish(any(), any(), any(), anyString(), anyString());
    }

    @Test
    void accept_rejectsNonWaitAcceptanceStatus() {
        when(maintenanceMapper.selectById(500L)).thenReturn(
                maintenance(500L, 1L, UsageConstants.MAINTENANCE_STATUS_PROCESSING));

        ServiceException ex = assertThrows(ServiceException.class, () -> service.accept(1L, 500L, "k"));

        assertTrue(ex.getMessage().contains("仅待验收状态的维护任务允许验收，当前状态：PROCESSING"));
        verify(txService, never()).accept(any(), any(), anyString(), anyString());
    }

    @Test
    void accept_rejectsCreatorSelfAccept() {
        ResourceMaintenance current = maintenance(500L, 1L, UsageConstants.MAINTENANCE_STATUS_WAIT_ACCEPTANCE);
        current.setCreatedBy(2L);
        when(maintenanceMapper.selectById(500L)).thenReturn(current);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.accept(1L, 500L, "k"));

        assertTrue(ex.getMessage().contains("验收人不得为制单人"));
        verify(txService, never()).accept(any(), any(), anyString(), anyString());
    }

    @Test
    void accept_succeedsForOtherOperator() {
        ResourceMaintenance current = maintenance(500L, 1L, UsageConstants.MAINTENANCE_STATUS_WAIT_ACCEPTANCE);
        when(maintenanceMapper.selectById(500L)).thenReturn(current);

        service.accept(1L, 500L, "k");

        verify(txService).accept(eq(current), eq(operator), eq("k"), anyString());
    }

    @Test
    void accept_replaysIdempotentResult() {
        when(idempotencyGuard.findReplayResult(eq(BIZ), eq("k"), anyString())).thenReturn(500L);

        service.accept(1L, 500L, "k");

        verify(maintenanceMapper, never()).selectById(any());
        verify(txService, never()).accept(any(), any(), anyString(), anyString());
    }

    @Test
    void cancel_rejectsNullRequest() {
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.cancel(1L, 500L, null, "k"));
        assertTrue(ex.getMessage().contains("请求体不能为空"));
    }

    @Test
    void cancel_rejectsBlankReason() {
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.cancel(1L, 500L, actionRequest(" "), "k"));
        assertTrue(ex.getMessage().contains("取消原因不能为空"));
    }

    @Test
    void cancel_rejectsNonCancellableStatus() {
        when(maintenanceMapper.selectById(500L)).thenReturn(
                maintenance(500L, 1L, UsageConstants.MAINTENANCE_STATUS_COMPLETED));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.cancel(1L, 500L, actionRequest("计划变更"), "k"));

        assertTrue(ex.getMessage().contains("当前状态不允许取消维护任务：COMPLETED"));
        verify(txService, never()).cancel(any(), any(), any(), anyString(), anyString());
    }

    @Test
    void cancel_succeedsForProcessing() {
        ResourceMaintenance current = maintenance(500L, 1L, UsageConstants.MAINTENANCE_STATUS_PROCESSING);
        when(maintenanceMapper.selectById(500L)).thenReturn(current);

        service.cancel(1L, 500L, actionRequest(" 计划变更 "), "k");

        verify(txService).cancel(eq(current), eq("计划变更"), eq(operator), eq("k"), anyString());
    }

    @Test
    void cancel_replaysIdempotentResult() {
        when(idempotencyGuard.findReplayResult(eq(BIZ), eq("k"), anyString())).thenReturn(500L);

        service.cancel(1L, 500L, actionRequest("计划变更"), "k");

        verify(maintenanceMapper, never()).selectById(any());
        verify(txService, never()).cancel(any(), any(), any(), anyString(), anyString());
    }
}
