package com.bory.gad.canteen.base;

import com.bory.common.exception.ServiceException;
import com.bory.gad.canteen.base.constants.CanteenBaseConstants;
import com.bory.gad.canteen.base.domain.Canteen;
import com.bory.gad.canteen.base.domain.CanteenMealPeriod;
import com.bory.gad.canteen.base.domain.CanteenMenu;
import com.bory.gad.canteen.base.domain.CanteenServicePlan;
import com.bory.gad.canteen.base.dto.CanteenActionRequest;
import com.bory.gad.canteen.base.dto.CanteenServicePlanQuery;
import com.bory.gad.canteen.base.dto.CanteenServicePlanUpsertRequest;
import com.bory.gad.canteen.base.mapper.CanteenMapper;
import com.bory.gad.canteen.base.mapper.CanteenMealPeriodMapper;
import com.bory.gad.canteen.base.mapper.CanteenMenuMapper;
import com.bory.gad.canteen.base.mapper.CanteenServicePlanMapper;
import com.bory.gad.canteen.base.service.impl.CanteenServicePlanServiceImpl;
import com.bory.gad.canteen.base.service.impl.CanteenServicePlanTxService;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** 供餐计划守卫：仅启用餐厅可建、菜单须同餐厅已发布、唯一时段、生命周期动作与实供不超计划。 */
class CanteenServicePlanGuardTest extends CanteenBaseGuardTestBase {

    private CanteenServicePlanTxService txService;

    private CanteenServicePlanMapper planMapper;

    private CanteenMapper canteenMapper;

    private CanteenMealPeriodMapper mealPeriodMapper;

    private CanteenMenuMapper menuMapper;

    private IdempotencyGuard idempotencyGuard;

    private CompanyScopeResolver companyScopeResolver;

    private CanteenServicePlanServiceImpl service;

    @BeforeEach
    void setUp() {
        txService = mock(CanteenServicePlanTxService.class);
        planMapper = mock(CanteenServicePlanMapper.class);
        canteenMapper = mock(CanteenMapper.class);
        mealPeriodMapper = mock(CanteenMealPeriodMapper.class);
        menuMapper = mock(CanteenMenuMapper.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        companyScopeResolver = mock(CompanyScopeResolver.class);
        service = new CanteenServicePlanServiceImpl(txService, planMapper, canteenMapper,
                mealPeriodMapper, menuMapper, idempotencyGuard, companyScopeResolver);
        when(idempotencyGuard.requireKey("k")).thenReturn("k");
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);
    }

    private Canteen canteen(long id, long companyId, String status) {
        Canteen canteen = new Canteen();
        canteen.setId(id);
        canteen.setCompanyId(companyId);
        canteen.setCanteenCode("C-01");
        canteen.setCanteenName("一食堂");
        canteen.setCapacity(200);
        canteen.setStatus(status);
        return canteen;
    }

    private CanteenMealPeriod period(long id, long companyId, long canteenId) {
        CanteenMealPeriod period = new CanteenMealPeriod();
        period.setId(id);
        period.setCompanyId(companyId);
        period.setCanteenId(canteenId);
        period.setMealCode("LUNCH");
        period.setMealName("午餐");
        period.setMealType(CanteenBaseConstants.MEAL_TYPE_LUNCH);
        period.setStatus(CanteenBaseConstants.STATUS_ACTIVE);
        return period;
    }

    private CanteenMenu menu(long id, long companyId, long canteenId, String status) {
        CanteenMenu menu = new CanteenMenu();
        menu.setId(id);
        menu.setCompanyId(companyId);
        menu.setCanteenId(canteenId);
        menu.setMenuCode("M-01");
        menu.setMenuName("周菜单");
        menu.setMenuType(CanteenBaseConstants.MENU_TYPE_DAILY);
        menu.setEffectiveFrom(LocalDate.of(2026, 3, 1));
        menu.setEffectiveTo(LocalDate.of(2026, 3, 7));
        menu.setStatus(status);
        return menu;
    }

    private CanteenServicePlan plan(long id, long companyId, long canteenId, String status) {
        CanteenServicePlan plan = new CanteenServicePlan();
        plan.setId(id);
        plan.setCompanyId(companyId);
        plan.setCanteenId(canteenId);
        plan.setPlanNo("GAD-CSP000001");
        plan.setPlanName("午餐供餐");
        plan.setServiceDate(LocalDate.of(2026, 3, 2));
        plan.setMealPeriodId(2L);
        plan.setExpectedPeople(100);
        plan.setPlannedPortions(new BigDecimal("120"));
        plan.setActualPortions(BigDecimal.ZERO);
        plan.setServiceStatus(status);
        return plan;
    }

    private CanteenServicePlanUpsertRequest createRequest() {
        CanteenServicePlanUpsertRequest request = new CanteenServicePlanUpsertRequest();
        request.setCompanyId(1L);
        request.setCanteenId(10L);
        request.setPlanName(" 午餐供餐 ");
        request.setServiceDate(LocalDate.of(2026, 3, 2));
        request.setMealPeriodId(2L);
        request.setExpectedPeople(100);
        request.setPlannedPortions(new BigDecimal("120"));
        return request;
    }

    private CanteenActionRequest actionRequest(String reason) {
        CanteenActionRequest request = new CanteenActionRequest();
        request.setReason(reason);
        return request;
    }

    @Test
    void create_forcesPlannedZeroActualAndPassesPlanToTx() {
        when(canteenMapper.selectById(10L)).thenReturn(
                canteen(10L, 1L, CanteenBaseConstants.CANTEEN_STATUS_ACTIVE));
        when(mealPeriodMapper.selectById(2L)).thenReturn(period(2L, 1L, 10L));
        when(planMapper.selectCount(any())).thenReturn(0L);
        when(txService.create(any(CanteenServicePlan.class), anyString(), eq(operator), eq("k"),
                anyString())).thenReturn(201L);

        assertEquals("201", service.create(createRequest(), "k"));

        verify(companyScopeResolver).assertWritable(2L, 1L);
        ArgumentCaptor<CanteenServicePlan> captor = ArgumentCaptor.forClass(CanteenServicePlan.class);
        verify(txService).create(captor.capture(), eq(CanteenBaseConstants.DEFAULT_CREATE_REASON),
                eq(operator), eq("k"), anyString());
        CanteenServicePlan saved = captor.getValue();
        assertEquals(1L, saved.getCompanyId());
        assertEquals(10L, saved.getCanteenId());
        assertEquals("午餐供餐", saved.getPlanName());
        assertEquals(LocalDate.of(2026, 3, 2), saved.getServiceDate());
        assertEquals(2L, saved.getMealPeriodId());
        assertEquals(100, saved.getExpectedPeople());
        assertEquals(new BigDecimal("120"), saved.getPlannedPortions());
        assertEquals(BigDecimal.ZERO, saved.getActualPortions());
        assertEquals(CanteenBaseConstants.PLAN_STATUS_PLANNED, saved.getServiceStatus());
        assertEquals(2L, saved.getCreatedBy());
    }

    @Test
    void create_rejectsMissingFieldsInvalidEnumsAndNonZeroActualPortions() {
        assertEquals("请求体不能为空", assertThrows(ServiceException.class,
                () -> service.create(null, "k")).getMessage());

        CanteenServicePlanUpsertRequest noCompany = createRequest();
        noCompany.setCompanyId(null);
        assertEquals("缺少公司ID", assertThrows(ServiceException.class,
                () -> service.create(noCompany, "k")).getMessage());

        CanteenServicePlanUpsertRequest noCanteen = createRequest();
        noCanteen.setCanteenId(null);
        assertEquals("餐厅ID不能为空", assertThrows(ServiceException.class,
                () -> service.create(noCanteen, "k")).getMessage());

        CanteenServicePlanUpsertRequest blankName = createRequest();
        blankName.setPlanName(" ");
        assertEquals("计划名称不能为空", assertThrows(ServiceException.class,
                () -> service.create(blankName, "k")).getMessage());

        CanteenServicePlanUpsertRequest noDate = createRequest();
        noDate.setServiceDate(null);
        assertEquals("供餐日期不能为空", assertThrows(ServiceException.class,
                () -> service.create(noDate, "k")).getMessage());

        CanteenServicePlanUpsertRequest noMeal = createRequest();
        noMeal.setMealPeriodId(null);
        assertEquals("餐次ID不能为空", assertThrows(ServiceException.class,
                () -> service.create(noMeal, "k")).getMessage());

        CanteenServicePlanUpsertRequest negativePeople = createRequest();
        negativePeople.setExpectedPeople(-1);
        assertEquals("预计就餐人数不能为负数", assertThrows(ServiceException.class,
                () -> service.create(negativePeople, "k")).getMessage());

        CanteenServicePlanUpsertRequest negativePlanned = createRequest();
        negativePlanned.setPlannedPortions(new BigDecimal("-1"));
        assertEquals("计划供餐份数不能为负数", assertThrows(ServiceException.class,
                () -> service.create(negativePlanned, "k")).getMessage());

        CanteenServicePlanUpsertRequest negativeActual = createRequest();
        negativeActual.setActualPortions(new BigDecimal("-1"));
        assertEquals("实际供餐份数不能为负数", assertThrows(ServiceException.class,
                () -> service.create(negativeActual, "k")).getMessage());

        CanteenServicePlanUpsertRequest badStatus = createRequest();
        badStatus.setServiceStatus("BAD");
        assertEquals("供餐计划状态不正确：BAD", assertThrows(ServiceException.class,
                () -> service.create(badStatus, "k")).getMessage());

        CanteenServicePlanUpsertRequest nonPlanned = createRequest();
        nonPlanned.setServiceStatus("READY");
        assertEquals("新建供餐计划状态仅支持 PLANNED", assertThrows(ServiceException.class,
                () -> service.create(nonPlanned, "k")).getMessage());

        CanteenServicePlanUpsertRequest nonZeroActual = createRequest();
        nonZeroActual.setActualPortions(new BigDecimal("5"));
        assertEquals("新建供餐计划实际供餐份数必须为 0", assertThrows(ServiceException.class,
                () -> service.create(nonZeroActual, "k")).getMessage());
        verify(txService, never()).create(any(), anyString(), any(), anyString(), anyString());
    }

    @Test
    void create_rejectsCanteenStatusMealMenuAndUniquenessGuards() {
        assertEquals("餐厅不存在或无权访问", assertThrows(ServiceException.class,
                () -> service.create(createRequest(), "k")).getMessage());

        when(canteenMapper.selectById(10L)).thenReturn(
                canteen(10L, 1L, CanteenBaseConstants.CANTEEN_STATUS_SUSPENDED));
        assertEquals("仅启用状态餐厅可创建供餐计划", assertThrows(ServiceException.class,
                () -> service.create(createRequest(), "k")).getMessage());

        when(canteenMapper.selectById(10L)).thenReturn(
                canteen(10L, 1L, CanteenBaseConstants.CANTEEN_STATUS_ACTIVE));
        assertEquals("餐次不存在或无权访问", assertThrows(ServiceException.class,
                () -> service.create(createRequest(), "k")).getMessage());

        when(mealPeriodMapper.selectById(2L)).thenReturn(period(2L, 1L, 11L));
        assertEquals("餐次与供餐计划餐厅不一致", assertThrows(ServiceException.class,
                () -> service.create(createRequest(), "k")).getMessage());

        when(mealPeriodMapper.selectById(2L)).thenReturn(period(2L, 1L, 10L));
        CanteenServicePlanUpsertRequest withMenu = createRequest();
        withMenu.setMenuId(40L);
        assertEquals("菜单不存在或无权访问", assertThrows(ServiceException.class,
                () -> service.create(withMenu, "k")).getMessage());

        when(menuMapper.selectById(40L)).thenReturn(
                menu(40L, 1L, 11L, CanteenBaseConstants.MENU_STATUS_PUBLISHED));
        assertEquals("关联菜单与供餐计划餐厅不一致", assertThrows(ServiceException.class,
                () -> service.create(withMenu, "k")).getMessage());

        when(menuMapper.selectById(40L)).thenReturn(
                menu(40L, 1L, 10L, CanteenBaseConstants.MENU_STATUS_DRAFT));
        assertEquals("关联菜单必须为已发布状态", assertThrows(ServiceException.class,
                () -> service.create(withMenu, "k")).getMessage());

        when(menuMapper.selectById(40L)).thenReturn(
                menu(40L, 1L, 10L, CanteenBaseConstants.MENU_STATUS_PUBLISHED));
        when(planMapper.selectCount(any())).thenReturn(1L);
        assertEquals("同餐厅同日期同餐次供餐计划已存在", assertThrows(ServiceException.class,
                () -> service.create(withMenu, "k")).getMessage());
        verify(txService, never()).create(any(), anyString(), any(), anyString(), anyString());
    }

    @Test
    void create_replaysIdempotentResultWithoutLookups() {
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(201L);

        assertEquals("201", service.create(createRequest(), "k"));

        verify(canteenMapper, never()).selectById(any());
        verify(txService, never()).create(any(), anyString(), any(), anyString(), anyString());
    }

    @Test
    void update_rejectsActualPortionsNonPlannedCanteenChangeAndStatusChange() {
        CanteenServicePlan current = plan(50L, 1L, 10L, CanteenBaseConstants.PLAN_STATUS_PLANNED);
        when(planMapper.selectById(50L)).thenReturn(current);

        CanteenServicePlanUpsertRequest actual = createRequest();
        actual.setId(50L);
        actual.setActualPortions(new BigDecimal("5"));
        assertEquals("实际供餐份数请通过完成供餐接口维护", assertThrows(ServiceException.class,
                () -> service.update(actual, "k")).getMessage());

        current.setServiceStatus(CanteenBaseConstants.PLAN_STATUS_READY);
        CanteenServicePlanUpsertRequest request = createRequest();
        request.setId(50L);
        assertEquals("仅待供餐计划允许修改", assertThrows(ServiceException.class,
                () -> service.update(request, "k")).getMessage());

        current.setServiceStatus(CanteenBaseConstants.PLAN_STATUS_PLANNED);
        CanteenServicePlanUpsertRequest moveCanteen = createRequest();
        moveCanteen.setId(50L);
        moveCanteen.setCanteenId(11L);
        assertEquals("供餐计划所属餐厅不允许修改", assertThrows(ServiceException.class,
                () -> service.update(moveCanteen, "k")).getMessage());

        CanteenServicePlanUpsertRequest statusChange = createRequest();
        statusChange.setId(50L);
        statusChange.setServiceStatus("READY");
        assertEquals("供餐计划状态请通过状态变更接口维护", assertThrows(ServiceException.class,
                () -> service.update(statusChange, "k")).getMessage());
        verify(txService, never()).update(any(), any(), anyString(), anyString(), anyString(), any(),
                anyString(), anyString());
    }

    @Test
    void update_passesPatchedPlanAndSnapshotsToTx() {
        CanteenServicePlan current = plan(50L, 1L, 10L, CanteenBaseConstants.PLAN_STATUS_PLANNED);
        when(planMapper.selectById(50L)).thenReturn(current);
        when(canteenMapper.selectById(10L)).thenReturn(
                canteen(10L, 1L, CanteenBaseConstants.CANTEEN_STATUS_ACTIVE));
        when(mealPeriodMapper.selectById(2L)).thenReturn(period(2L, 1L, 10L));
        when(planMapper.selectCount(any())).thenReturn(0L);
        CanteenServicePlanUpsertRequest request = createRequest();
        request.setId(50L);
        request.setPlanName("午餐供餐（新）");
        request.setPlannedPortions(new BigDecimal("150"));

        service.update(request, "k");

        ArgumentCaptor<CanteenServicePlan> patchCaptor = ArgumentCaptor.forClass(CanteenServicePlan.class);
        ArgumentCaptor<String> beforeCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> afterCaptor = ArgumentCaptor.forClass(String.class);
        verify(txService).update(eq(current), patchCaptor.capture(), beforeCaptor.capture(),
                afterCaptor.capture(), eq(CanteenBaseConstants.DEFAULT_UPDATE_REASON), eq(operator), eq("k"),
                anyString());
        assertEquals("午餐供餐（新）", patchCaptor.getValue().getPlanName());
        assertEquals(new BigDecimal("150"), patchCaptor.getValue().getPlannedPortions());
        assertTrue(beforeCaptor.getValue().contains("\"planName\":\"午餐供餐\""));
        assertTrue(afterCaptor.getValue().contains("\"planName\":\"午餐供餐（新）\""));
    }

    @Test
    void ready_followsMatrixAndTracksConfirmActor() {
        CanteenServicePlan current = plan(50L, 1L, 10L, CanteenBaseConstants.PLAN_STATUS_PLANNED);
        when(planMapper.selectById(50L)).thenReturn(current);

        service.ready(1L, 50L, null, "k");

        ArgumentCaptor<CanteenServicePlan> patchCaptor = ArgumentCaptor.forClass(CanteenServicePlan.class);
        ArgumentCaptor<String> afterCaptor = ArgumentCaptor.forClass(String.class);
        verify(txService).transition(eq(current), patchCaptor.capture(),
                eq(CanteenBaseConstants.HISTORY_CHANGE_CONFIRM), eq(CanteenBaseConstants.ACTION_READY),
                anyString(), afterCaptor.capture(), eq(CanteenBaseConstants.DEFAULT_PLAN_READY_REASON),
                eq(operator), eq("k"), anyString());
        assertEquals(CanteenBaseConstants.PLAN_STATUS_READY, patchCaptor.getValue().getServiceStatus());
        assertEquals(2L, patchCaptor.getValue().getConfirmedBy());
        assertNotNull(patchCaptor.getValue().getConfirmedAt());
        assertTrue(afterCaptor.getValue().contains("\"serviceStatus\":\"READY\""));
    }

    @Test
    void serve_andComplete_followMatrixAndValidateActualPortions() {
        CanteenServicePlan current = plan(50L, 1L, 10L, CanteenBaseConstants.PLAN_STATUS_READY);
        when(planMapper.selectById(50L)).thenReturn(current);

        service.serve(1L, 50L, actionRequest(null), "k");
        ArgumentCaptor<CanteenServicePlan> serveCaptor = ArgumentCaptor.forClass(CanteenServicePlan.class);
        verify(txService).transition(eq(current), serveCaptor.capture(),
                eq(CanteenBaseConstants.HISTORY_CHANGE_STATUS), eq(CanteenBaseConstants.ACTION_SERVE),
                anyString(), anyString(), eq(CanteenBaseConstants.DEFAULT_PLAN_SERVE_REASON), eq(operator),
                eq("k"), anyString());
        assertEquals(CanteenBaseConstants.PLAN_STATUS_SERVING, serveCaptor.getValue().getServiceStatus());

        current.setServiceStatus(CanteenBaseConstants.PLAN_STATUS_SERVING);
        CanteenActionRequest tooMany = new CanteenActionRequest();
        tooMany.setActualPortions(new BigDecimal("130"));
        assertEquals("实际供餐份数不能超过计划供餐份数", assertThrows(ServiceException.class,
                () -> service.complete(1L, 50L, tooMany, "k")).getMessage());

        CanteenActionRequest negative = new CanteenActionRequest();
        negative.setActualPortions(new BigDecimal("-1"));
        assertEquals("实际供餐份数不能为负数", assertThrows(ServiceException.class,
                () -> service.complete(1L, 50L, negative, "k")).getMessage());

        CanteenActionRequest complete = new CanteenActionRequest();
        complete.setActualPortions(new BigDecimal("100"));
        service.complete(1L, 50L, complete, "k");
        ArgumentCaptor<CanteenServicePlan> completeCaptor = ArgumentCaptor.forClass(CanteenServicePlan.class);
        ArgumentCaptor<String> afterCaptor = ArgumentCaptor.forClass(String.class);
        verify(txService).transition(eq(current), completeCaptor.capture(),
                eq(CanteenBaseConstants.HISTORY_CHANGE_STATUS), eq(CanteenBaseConstants.ACTION_COMPLETE),
                anyString(), afterCaptor.capture(), eq(CanteenBaseConstants.DEFAULT_PLAN_COMPLETE_REASON),
                eq(operator), eq("k"), anyString());
        assertEquals(CanteenBaseConstants.PLAN_STATUS_COMPLETED,
                completeCaptor.getValue().getServiceStatus());
        assertEquals(new BigDecimal("100"), completeCaptor.getValue().getActualPortions());
        assertNotNull(completeCaptor.getValue().getCompletedAt());
        assertTrue(afterCaptor.getValue().contains("\"serviceStatus\":\"COMPLETED\""));
        assertTrue(afterCaptor.getValue().contains("\"actualPortions\":\"100\""));
    }

    @Test
    void actionsRejectInvalidOriginsAndCancelRequiresReason() {
        CanteenServicePlan current = plan(50L, 1L, 10L, CanteenBaseConstants.PLAN_STATUS_COMPLETED);
        when(planMapper.selectById(50L)).thenReturn(current);

        assertEquals("供餐计划状态不允许从 COMPLETED 变更为 READY", assertThrows(ServiceException.class,
                () -> service.ready(1L, 50L, null, "k")).getMessage());
        assertEquals("供餐计划状态不允许从 COMPLETED 变更为 SERVING", assertThrows(ServiceException.class,
                () -> service.serve(1L, 50L, null, "k")).getMessage());
        assertEquals("供餐计划状态不能从 COMPLETED 变更为 COMPLETED",
                assertThrows(ServiceException.class,
                        () -> service.complete(1L, 50L, null, "k")).getMessage());

        current.setServiceStatus(CanteenBaseConstants.PLAN_STATUS_PLANNED);
        assertEquals("取消原因不能为空", assertThrows(ServiceException.class,
                () -> service.cancel(1L, 50L, null, "k")).getMessage());
        CanteenActionRequest blankReason = new CanteenActionRequest();
        blankReason.setReason("  ");
        assertEquals("取消原因不能为空", assertThrows(ServiceException.class,
                () -> service.cancel(1L, 50L, blankReason, "k")).getMessage());

        CanteenActionRequest cancel = new CanteenActionRequest();
        cancel.setReason(" 天气原因 ");
        service.cancel(1L, 50L, cancel, "k");
        verify(txService).transition(eq(current), any(CanteenServicePlan.class),
                eq(CanteenBaseConstants.HISTORY_CHANGE_CANCEL), eq(CanteenBaseConstants.ACTION_CANCEL),
                anyString(), anyString(), eq("天气原因"), eq(operator), eq("k"), anyString());

        current.setServiceStatus(CanteenBaseConstants.PLAN_STATUS_CANCELLED);
        assertEquals("供餐计划状态不能从 CANCELLED 变更为 CANCELLED", assertThrows(ServiceException.class,
                () -> service.cancel(1L, 50L, cancel, "k")).getMessage());
        assertEquals("供餐计划状态不允许从 CANCELLED 变更为 READY", assertThrows(ServiceException.class,
                () -> service.ready(1L, 50L, null, "k")).getMessage());
    }

    @Test
    void actionsReplayIdempotentResultBeforeLoadingRecord() {
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(9L);
        CanteenActionRequest cancel = actionRequest("取消");

        service.ready(1L, 50L, null, "k");
        service.serve(1L, 50L, null, "k");
        service.complete(1L, 50L, null, "k");
        service.cancel(1L, 50L, cancel, "k");

        verify(planMapper, never()).selectById(any());
        verify(txService, never()).transition(any(), any(), anyString(), anyString(), anyString(), anyString(),
                anyString(), any(), anyString(), anyString());
    }

    @Test
    void pageAndDetailGuardsEnforceCompanyScope() {
        assertEquals("查询条件不能为空", assertThrows(ServiceException.class,
                () -> service.page(null)).getMessage());
        assertEquals("缺少公司ID", assertThrows(ServiceException.class,
                () -> service.page(new CanteenServicePlanQuery())).getMessage());
        assertEquals("缺少公司ID", assertThrows(ServiceException.class,
                () -> service.detail(null, 50L)).getMessage());
        assertEquals("供餐计划ID不能为空", assertThrows(ServiceException.class,
                () -> service.detail(1L, null)).getMessage());
        assertEquals("供餐计划不存在或无权访问", assertThrows(ServiceException.class,
                () -> service.detail(1L, 50L)).getMessage());
    }
}
