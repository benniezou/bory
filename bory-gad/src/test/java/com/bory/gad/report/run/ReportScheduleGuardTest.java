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
import com.bory.gad.report.run.domain.ReportSchedule;
import com.bory.gad.report.run.dto.ReportScheduleQuery;
import com.bory.gad.report.run.dto.ReportScheduleStatusRequest;
import com.bory.gad.report.run.dto.ReportScheduleUpsertRequest;
import com.bory.gad.report.run.mapper.ReportScheduleMapper;
import com.bory.gad.report.run.service.impl.ReportScheduleServiceImpl;
import com.bory.gad.report.run.service.impl.ReportScheduleTxService;
import com.bory.gad.report.run.vo.ReportScheduleVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DuplicateKeyException;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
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
 * 报表定时运行计划守卫（GAD-11 批次9B）：
 * schedule_code 同公司唯一且创建后不可修改；报表须同公司且未归档；CRON 必须 5~7 段合法表达式；
 * 时区缺省 Asia/Shanghai 且须合法 IANA；状态机 ACTIVE↔PAUSED、ACTIVE/PAUSED→INACTIVE、INACTIVE→ACTIVE；
 * 仅 ACTIVE/PAUSED 可编辑；行锁+CAS+审计+幂等；不物理删除。
 */
class ReportScheduleGuardTest extends ReportRunGuardTestBase {

    private static final String BIZ = ReportRunConstants.BIZ_SCHEDULE;

    private ReportScheduleMapper scheduleMapper;
    private ReportDefinitionMapper definitionMapper;
    private AuditTrail auditTrail;
    private IdempotencyGuard idempotencyGuard;
    private CompanyScopeResolver companyScopeResolver;
    private ReportScheduleServiceImpl service;

    @BeforeEach
    void setUp() {
        scheduleMapper = mock(ReportScheduleMapper.class);
        definitionMapper = mock(ReportDefinitionMapper.class);
        auditTrail = mock(AuditTrail.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        companyScopeResolver = mock(CompanyScopeResolver.class);
        ReportScheduleTxService tx = new ReportScheduleTxService(scheduleMapper, auditTrail,
                idempotencyGuard);
        service = new ReportScheduleServiceImpl(tx, scheduleMapper, definitionMapper,
                idempotencyGuard, companyScopeResolver);
        when(idempotencyGuard.requireKey("k")).thenReturn("k");
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString()))
                .thenReturn(null);
        when(scheduleMapper.update(isNull(), any())).thenReturn(1);
        when(scheduleMapper.selectCount(any())).thenReturn(0L);
        when(definitionMapper.selectById(3001L)).thenReturn(definition(1L, "ACTIVE"));
    }

    private static void assertMessage(String expected, org.junit.jupiter.api.function.Executable call) {
        ServiceException ex = assertThrows(ServiceException.class, call);
        assertTrue(ex.getMessage().contains(expected), "实际消息：" + ex.getMessage());
    }

    private static ReportDefinition definition(long companyId, String status) {
        ReportDefinition definition = new ReportDefinition();
        definition.setId(3001L);
        definition.setCompanyId(companyId);
        definition.setVersion(1);
        definition.setReportStatus(status);
        return definition;
    }

    private static ReportScheduleUpsertRequest createRequest() {
        ReportScheduleUpsertRequest request = new ReportScheduleUpsertRequest();
        request.setCompanyId(1L);
        request.setScheduleCode("SCH-001");
        request.setScheduleName("每日销售日报");
        request.setReportId(3001L);
        request.setScheduleType("daily");
        request.setScheduleExpression("09:00");
        request.setParameterConfig("{\"month\":1}");
        request.setExportFormat("xlsx");
        request.setNextRunAt(LocalDateTime.of(2026, 2, 1, 9, 0));
        return request;
    }

    private static ReportSchedule schedule(long id, long companyId, String code, String status) {
        ReportSchedule schedule = new ReportSchedule();
        schedule.setId(id);
        schedule.setCompanyId(companyId);
        schedule.setScheduleCode(code);
        schedule.setScheduleName("计划-" + code);
        schedule.setReportId(3001L);
        schedule.setScheduleType("DAILY");
        schedule.setScheduleExpression("09:00");
        schedule.setTimezoneCode("Asia/Shanghai");
        schedule.setScheduleStatus(status);
        schedule.setCreatedBy(2L);
        schedule.setCreatedAt(LocalDateTime.of(2026, 1, 31, 9, 0));
        schedule.setUpdatedAt(LocalDateTime.of(2026, 1, 31, 10, 0));
        return schedule;
    }

    private static ReportScheduleStatusRequest statusRequest(String status) {
        ReportScheduleStatusRequest request = new ReportScheduleStatusRequest();
        request.setCompanyId(1L);
        request.setStatus(status);
        return request;
    }

    @Test
    void create_defaultsActiveTimezoneAndCreatorWithAudit() {
        when(scheduleMapper.insert(any(ReportSchedule.class))).thenAnswer(invocation -> {
            ReportSchedule entity = invocation.getArgument(0);
            entity.setId(9401L);
            return 1;
        });
        String id = service.create(createRequest(), "k");
        assertEquals("9401", id);
        ArgumentCaptor<ReportSchedule> captor = ArgumentCaptor.forClass(ReportSchedule.class);
        verify(scheduleMapper).insert(captor.capture());
        ReportSchedule saved = captor.getValue();
        assertEquals(1L, saved.getCompanyId());
        assertEquals("SCH-001", saved.getScheduleCode());
        assertEquals("DAILY", saved.getScheduleType());
        assertEquals("09:00", saved.getScheduleExpression());
        assertEquals("Asia/Shanghai", saved.getTimezoneCode());
        assertEquals("XLSX", saved.getExportFormat());
        assertEquals("ACTIVE", saved.getScheduleStatus());
        assertEquals(2L, saved.getCreatedBy());
        assertNotNull(saved.getCreatedAt());
        assertNotNull(saved.getUpdatedAt());
        verify(companyScopeResolver).assertWritable(2L, 1L);
        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(9401L), eq(StatusLog.DIM_BUSINESS),
                isNull(), eq("ACTIVE"), eq(ReportRunConstants.ACTION_CREATE), eq(operator),
                anyString());
        verify(idempotencyGuard).record(eq(BIZ), eq("k"), anyString(), eq(9401L), eq(1L), eq(2L));
    }

    @Test
    void create_rejectsMissingForeignOrArchivedReport() {
        when(definitionMapper.selectById(3001L)).thenReturn(null);
        assertMessage("报表定义不存在或无权访问", () -> service.create(createRequest(), "k"));
        when(definitionMapper.selectById(3001L)).thenReturn(definition(2L, "ACTIVE"));
        assertMessage("报表定义不存在或无权访问", () -> service.create(createRequest(), "k"));
        when(definitionMapper.selectById(3001L)).thenReturn(definition(1L, "ARCHIVED"));
        assertMessage("已归档(ARCHIVED)的报表不允许配置定时计划",
                () -> service.create(createRequest(), "k"));
        verify(scheduleMapper, never()).insert(any(ReportSchedule.class));
    }

    @Test
    void create_validatesCronExpressionForCronType() {
        ReportScheduleUpsertRequest missing = createRequest();
        missing.setScheduleType("CRON");
        missing.setScheduleExpression(" ");
        assertMessage("Cron 表达式不能为空", () -> service.create(missing, "k"));

        ReportScheduleUpsertRequest tooFew = createRequest();
        tooFew.setScheduleType("cron");
        tooFew.setScheduleExpression("0 0 2 *");
        assertMessage("Cron 表达式必须为 5 至 7 段（秒 分 时 日 月 周 年）",
                () -> service.create(tooFew, "k"));

        ReportScheduleUpsertRequest badChar = createRequest();
        badChar.setScheduleType("CRON");
        badChar.setScheduleExpression("0 0 2 * * @daily");
        assertMessage("Cron 表达式包含非法字符：@daily", () -> service.create(badChar, "k"));

        when(scheduleMapper.insert(any(ReportSchedule.class))).thenAnswer(invocation -> {
            ReportSchedule entity = invocation.getArgument(0);
            entity.setId(9402L);
            return 1;
        });
        ReportScheduleUpsertRequest valid = createRequest();
        valid.setScheduleType("CRON");
        valid.setScheduleExpression(" 0 0 2 * * ? ");
        service.create(valid, "k");
        ArgumentCaptor<ReportSchedule> captor = ArgumentCaptor.forClass(ReportSchedule.class);
        verify(scheduleMapper).insert(captor.capture());
        assertEquals("CRON", captor.getValue().getScheduleType());
        assertEquals("0 0 2 * * ?", captor.getValue().getScheduleExpression());
    }

    @Test
    void create_validatesTimezoneTypeJsonFormatAndNames() {
        ReportScheduleUpsertRequest badZone = createRequest();
        badZone.setTimezoneCode("Bad/Zone");
        assertMessage("时区编码不正确：Bad/Zone", () -> service.create(badZone, "k"));

        ReportScheduleUpsertRequest badType = createRequest();
        badType.setScheduleType("HOURLY");
        assertMessage("计划类型不正确：HOURLY", () -> service.create(badType, "k"));

        ReportScheduleUpsertRequest badJson = createRequest();
        badJson.setParameterConfig("{bad");
        assertMessage("运行参数必须是合法的 JSON", () -> service.create(badJson, "k"));

        ReportScheduleUpsertRequest badFormat = createRequest();
        badFormat.setExportFormat("DOC");
        assertMessage("导出格式不正确：DOC", () -> service.create(badFormat, "k"));

        ReportScheduleUpsertRequest missingCode = createRequest();
        missingCode.setScheduleCode(" ");
        assertMessage("计划编码不能为空", () -> service.create(missingCode, "k"));

        ReportScheduleUpsertRequest missingName = createRequest();
        missingName.setScheduleName(" ");
        assertMessage("计划名称不能为空", () -> service.create(missingName, "k"));
        verify(scheduleMapper, never()).insert(any(ReportSchedule.class));
    }

    @Test
    void create_rejectsDuplicateCodeAndDuplicateKey() {
        when(scheduleMapper.selectCount(any())).thenReturn(1L);
        assertMessage("计划编码已存在", () -> service.create(createRequest(), "k"));
        verify(scheduleMapper, never()).insert(any(ReportSchedule.class));

        when(scheduleMapper.selectCount(any())).thenReturn(0L);
        when(scheduleMapper.insert(any(ReportSchedule.class)))
                .thenThrow(new DuplicateKeyException("dup"));
        assertMessage("计划编码已存在", () -> service.create(createRequest(), "k"));
        verify(auditTrail, never()).logStatus(any(), anyString(), any(), anyString(), any(), any(),
                anyString(), any(), anyString());
    }

    @Test
    void create_replaysExistingIdempotencyResult() {
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString()))
                .thenReturn(700L);
        assertEquals("700", service.create(createRequest(), "k"));
        verify(scheduleMapper, never()).selectCount(any());
        verify(scheduleMapper, never()).insert(any(ReportSchedule.class));
    }

    @Test
    void update_rejectsCodeChangeAndInactiveSchedule() {
        when(scheduleMapper.selectById(9401L))
                .thenReturn(schedule(9401L, 1L, "SCH-OLD", "ACTIVE"));
        ReportScheduleUpsertRequest codeChanged = createRequest();
        assertMessage("计划编码不允许修改", () -> service.update(9401L, codeChanged, "k"));

        when(scheduleMapper.selectById(9401L))
                .thenReturn(schedule(9401L, 1L, "SCH-001", "INACTIVE"));
        assertMessage("已停用(INACTIVE)的计划不允许编辑，请先启用",
                () -> service.update(9401L, createRequest(), "k"));
        verify(scheduleMapper, never()).update(isNull(), any());
    }

    @Test
    void update_allowsActiveAndPausedWithAuditAndCasGuard() {
        ReportSchedule active = schedule(9401L, 1L, "SCH-001", "ACTIVE");
        when(scheduleMapper.selectById(9401L)).thenReturn(active);
        when(scheduleMapper.lockById(9401L)).thenReturn(active);
        ReportScheduleUpsertRequest request = createRequest();
        request.setScheduleName("新计划名");
        request.setTimezoneCode("UTC");
        service.update(9401L, request, "k");
        verify(scheduleMapper).update(isNull(), any());
        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(9401L), eq(StatusLog.DIM_BUSINESS),
                eq("ACTIVE"), eq("ACTIVE"), eq(ReportRunConstants.ACTION_UPDATE), eq(operator),
                anyString());
        verify(idempotencyGuard).record(eq(BIZ), eq("k"), anyString(), eq(9401L), eq(1L), eq(2L));

        ReportSchedule paused = schedule(9402L, 1L, "SCH-001", "PAUSED");
        when(scheduleMapper.selectById(9402L)).thenReturn(paused);
        when(scheduleMapper.lockById(9402L)).thenReturn(paused);
        service.update(9402L, createRequest(), "k");

        when(scheduleMapper.lockById(9401L)).thenReturn(active);
        when(scheduleMapper.update(isNull(), any())).thenReturn(0);
        assertMessage("报表定时运行计划已被他人修改或删除，请刷新后重试",
                () -> service.update(9401L, createRequest(), "k"));
    }

    @Test
    void update_rejectsCrossCompanyArchivedReportAndDuplicateCode() {
        when(scheduleMapper.selectById(9401L))
                .thenReturn(schedule(9401L, 2L, "SCH-001", "ACTIVE"));
        assertMessage("报表定时运行计划不存在或无权访问",
                () -> service.update(9401L, createRequest(), "k"));

        when(definitionMapper.selectById(3001L)).thenReturn(definition(1L, "ARCHIVED"));
        assertMessage("已归档(ARCHIVED)的报表不允许配置定时计划",
                () -> service.update(9401L, createRequest(), "k"));

        when(definitionMapper.selectById(3001L)).thenReturn(definition(1L, "ACTIVE"));
        when(scheduleMapper.selectById(9401L))
                .thenReturn(schedule(9401L, 1L, "SCH-001", "ACTIVE"));
        when(scheduleMapper.selectCount(any())).thenReturn(1L);
        assertMessage("计划编码已存在", () -> service.update(9401L, createRequest(), "k"));
    }

    @Test
    void changeStatus_movesActivePausedInactiveWithAudit() {
        ReportSchedule active = schedule(9401L, 1L, "SCH-001", "ACTIVE");
        when(scheduleMapper.selectById(9401L)).thenReturn(active);
        when(scheduleMapper.lockById(9401L)).thenReturn(active);
        service.changeStatus(1L, 9401L, statusRequest("paused"), "k");
        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(9401L), eq(StatusLog.DIM_BUSINESS),
                eq("ACTIVE"), eq("PAUSED"), eq(ReportRunConstants.ACTION_STATUS), eq(operator),
                anyString());
        verify(idempotencyGuard).record(eq(BIZ), eq("k"), anyString(), eq(9401L), eq(1L), eq(2L));

        ReportSchedule paused = schedule(9402L, 1L, "SCH-001", "PAUSED");
        when(scheduleMapper.selectById(9402L)).thenReturn(paused);
        when(scheduleMapper.lockById(9402L)).thenReturn(paused);
        service.changeStatus(1L, 9402L, statusRequest("ACTIVE"), "k");
        service.changeStatus(1L, 9402L, statusRequest("INACTIVE"), "k");

        ReportSchedule inactive = schedule(9403L, 1L, "SCH-001", "INACTIVE");
        when(scheduleMapper.selectById(9403L)).thenReturn(inactive);
        when(scheduleMapper.lockById(9403L)).thenReturn(inactive);
        service.changeStatus(1L, 9403L, statusRequest("active"), "k");
    }

    @Test
    void changeStatus_rejectsSameStateIllegalTransitionsAndBadStatus() {
        when(scheduleMapper.selectById(9401L))
                .thenReturn(schedule(9401L, 1L, "SCH-001", "ACTIVE"));
        assertMessage("计划当前已处于 ACTIVE 状态，无需重复操作",
                () -> service.changeStatus(1L, 9401L, statusRequest("ACTIVE"), "k"));

        when(scheduleMapper.selectById(9401L))
                .thenReturn(schedule(9401L, 1L, "SCH-001", "INACTIVE"));
        assertMessage("计划状态不允许从 INACTIVE 变更为 PAUSED",
                () -> service.changeStatus(1L, 9401L, statusRequest("PAUSED"), "k"));

        assertMessage("目标状态不正确：STOPPED",
                () -> service.changeStatus(1L, 9401L, statusRequest("STOPPED"), "k"));
        verify(scheduleMapper, never()).update(isNull(), any());
    }

    @Test
    void changeStatus_casConflictThrowsConflictMessage() {
        ReportSchedule active = schedule(9401L, 1L, "SCH-001", "ACTIVE");
        when(scheduleMapper.selectById(9401L)).thenReturn(active);
        when(scheduleMapper.lockById(9401L)).thenReturn(active);
        when(scheduleMapper.update(isNull(), any())).thenReturn(0);
        assertMessage("报表定时运行计划已被他人修改或删除，请刷新后重试",
                () -> service.changeStatus(1L, 9401L, statusRequest("PAUSED"), "k"));
        verify(auditTrail, never()).logStatus(any(), anyString(), any(), anyString(), any(), any(),
                anyString(), any(), anyString());
    }

    @Test
    void detail_andPage_enforceCompanyIsolationValidateFiltersAndMap() {
        ReportSchedule schedule = schedule(9401L, 1L, "SCH-001", "ACTIVE");
        schedule.setParameterConfig("{\"month\":1}");
        schedule.setExportFormat("XLSX");
        when(scheduleMapper.selectById(9401L)).thenReturn(schedule);
        ReportScheduleVO vo = service.detail(1L, 9401L);
        assertEquals("9401", vo.getId());
        assertEquals("SCH-001", vo.getScheduleCode());
        assertEquals("DAILY", vo.getScheduleType());
        assertEquals("Asia/Shanghai", vo.getTimezoneCode());
        assertEquals("ACTIVE", vo.getScheduleStatus());
        assertEquals("2", vo.getCreatedBy());

        when(scheduleMapper.selectById(9402L)).thenReturn(schedule(9402L, 2L, "SCH-002", "ACTIVE"));
        assertMessage("报表定时运行计划不存在或无权访问", () -> service.detail(1L, 9402L));

        assertMessage("查询条件不能为空", () -> service.page(null));
        ReportScheduleQuery badType = new ReportScheduleQuery();
        badType.setCompanyId(1L);
        badType.setScheduleType("HOURLY");
        assertMessage("计划类型不正确：HOURLY", () -> service.page(badType));
        ReportScheduleQuery badStatus = new ReportScheduleQuery();
        badStatus.setCompanyId(1L);
        badStatus.setScheduleStatus("STOPPED");
        assertMessage("计划状态不正确：STOPPED", () -> service.page(badStatus));

        when(scheduleMapper.selectPage(any(), any())).thenReturn(null);
        ReportScheduleQuery empty = new ReportScheduleQuery();
        empty.setCompanyId(1L);
        assertEquals(0L, service.page(empty).getTotal());

        Page<ReportSchedule> page = new Page<>(1, 10, 1);
        page.setRecords(List.of(schedule(9401L, 1L, "SCH-001", "ACTIVE")));
        when(scheduleMapper.selectPage(any(), any())).thenReturn(page);
        ReportScheduleQuery query = new ReportScheduleQuery();
        query.setCompanyId(1L);
        query.setScheduleType("daily");
        query.setKeyword("SCH");
        var result = service.page(query);
        assertEquals(1, result.getRecords().size());
        assertEquals("9401", result.getRecords().get(0).getId());
    }

    @Test
    void actions_enforceCompanyResolutionWritableAndReplay() {
        ReportScheduleStatusRequest mismatch = statusRequest("PAUSED");
        mismatch.setCompanyId(2L);
        assertMessage("公司ID不一致", () -> service.changeStatus(1L, 9401L, mismatch, "k"));
        ReportScheduleStatusRequest noCompany = new ReportScheduleStatusRequest();
        noCompany.setStatus("PAUSED");
        assertMessage("缺少公司ID", () -> service.changeStatus(null, 9401L, noCompany, "k"));

        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString()))
                .thenReturn(1L);
        service.changeStatus(1L, 9401L, statusRequest("PAUSED"), "k");
        verify(scheduleMapper, never()).selectById(any());

        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString()))
                .thenReturn(null);
        ReportSchedule active = schedule(9401L, 1L, "SCH-001", "ACTIVE");
        when(scheduleMapper.selectById(9401L)).thenReturn(active);
        when(scheduleMapper.lockById(9401L)).thenReturn(active);
        org.mockito.Mockito.clearInvocations(companyScopeResolver);
        service.changeStatus(1L, 9401L, statusRequest("PAUSED"), "k");
        verify(companyScopeResolver).assertWritable(2L, 1L);
    }

    @Test
    void constants_scheduleTypesStatusesAndTransitions() {
        assertEquals(6, ReportRunConstants.SCHEDULE_TYPES.size());
        assertTrue(ReportRunConstants.SCHEDULE_TYPES.contains("CRON"));
        assertEquals(3, ReportRunConstants.SCHEDULE_STATUSES.size());
        assertTrue(ReportRunConstants.canScheduleTransit("ACTIVE", "PAUSED"));
        assertTrue(ReportRunConstants.canScheduleTransit("PAUSED", "ACTIVE"));
        assertTrue(ReportRunConstants.canScheduleTransit("INACTIVE", "ACTIVE"));
        assertFalse(ReportRunConstants.canScheduleTransit("INACTIVE", "PAUSED"));
        assertFalse(ReportRunConstants.canScheduleTransit("ACTIVE", "ACTIVE"));
    }
}
