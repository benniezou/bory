package com.bory.gad.canteen.base;

import com.bory.common.exception.ServiceException;
import com.bory.gad.canteen.base.constants.CanteenBaseConstants;
import com.bory.gad.canteen.base.domain.CanteenDish;
import com.bory.gad.canteen.base.domain.CanteenMealPeriod;
import com.bory.gad.canteen.base.domain.CanteenMenu;
import com.bory.gad.canteen.base.domain.CanteenMenuLine;
import com.bory.gad.canteen.base.dto.CanteenMenuLineQuery;
import com.bory.gad.canteen.base.dto.CanteenMenuLineUpsertRequest;
import com.bory.gad.canteen.base.dto.CanteenStatusRequest;
import com.bory.gad.canteen.base.mapper.CanteenDishMapper;
import com.bory.gad.canteen.base.mapper.CanteenMealPeriodMapper;
import com.bory.gad.canteen.base.mapper.CanteenMenuLineMapper;
import com.bory.gad.canteen.base.mapper.CanteenMenuMapper;
import com.bory.gad.canteen.base.service.impl.CanteenMenuLineServiceImpl;
import com.bory.gad.canteen.base.service.impl.CanteenMenuLineTxService;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** 菜单明细守卫：仅草稿菜单可维护、餐次/菜品/日期范围校验、同日同餐同菜唯一、状态矩阵与取消语义。 */
class CanteenMenuLineGuardTest extends CanteenBaseGuardTestBase {

    private CanteenMenuLineTxService txService;

    private CanteenMenuLineMapper lineMapper;

    private CanteenMenuMapper menuMapper;

    private CanteenMealPeriodMapper mealPeriodMapper;

    private CanteenDishMapper dishMapper;

    private IdempotencyGuard idempotencyGuard;

    private CompanyScopeResolver companyScopeResolver;

    private CanteenMenuLineServiceImpl service;

    @BeforeEach
    void setUp() {
        txService = mock(CanteenMenuLineTxService.class);
        lineMapper = mock(CanteenMenuLineMapper.class);
        menuMapper = mock(CanteenMenuMapper.class);
        mealPeriodMapper = mock(CanteenMealPeriodMapper.class);
        dishMapper = mock(CanteenDishMapper.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        companyScopeResolver = mock(CompanyScopeResolver.class);
        service = new CanteenMenuLineServiceImpl(txService, lineMapper, menuMapper, mealPeriodMapper,
                dishMapper, idempotencyGuard, companyScopeResolver);
        when(idempotencyGuard.requireKey("k")).thenReturn("k");
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);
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

    private CanteenDish dish(long id, long companyId, String status) {
        CanteenDish dish = new CanteenDish();
        dish.setId(id);
        dish.setCompanyId(companyId);
        dish.setDishCode("D-01");
        dish.setDishName("红烧肉");
        dish.setStatus(status);
        return dish;
    }

    private CanteenMenuLine line(long id, long menuId) {
        CanteenMenuLine line = new CanteenMenuLine();
        line.setId(id);
        line.setMenuId(menuId);
        line.setCanteenId(10L);
        line.setMealPeriodId(2L);
        line.setDishId(3L);
        line.setServiceDate(LocalDate.of(2026, 3, 2));
        line.setPlannedQuantity(new BigDecimal("100"));
        line.setSalePrice(new BigDecimal("15.00"));
        line.setAvailableQuantity(new BigDecimal("100"));
        line.setSoldQuantity(BigDecimal.ZERO);
        line.setLineStatus(CanteenBaseConstants.LINE_STATUS_PLANNED);
        line.setSortOrder(1);
        return line;
    }

    private CanteenMenuLineUpsertRequest createRequest() {
        CanteenMenuLineUpsertRequest request = new CanteenMenuLineUpsertRequest();
        request.setCompanyId(1L);
        request.setMenuId(20L);
        request.setMealPeriodId(2L);
        request.setDishId(3L);
        request.setServiceDate(LocalDate.of(2026, 3, 2));
        request.setPlannedQuantity(new BigDecimal("100"));
        request.setSalePrice(new BigDecimal("15.00"));
        request.setCurrencyCode("CNY");
        request.setAvailableQuantity(new BigDecimal("100"));
        return request;
    }

    private CanteenStatusRequest statusRequest(String targetStatus) {
        CanteenStatusRequest request = new CanteenStatusRequest();
        request.setTargetStatus(targetStatus);
        return request;
    }

    @Test
    void create_forcesPlannedZeroSoldAndPassesSnapshot() {
        when(menuMapper.selectById(20L)).thenReturn(
                menu(20L, 1L, 10L, CanteenBaseConstants.MENU_STATUS_DRAFT));
        when(mealPeriodMapper.selectById(2L)).thenReturn(period(2L, 1L, 10L));
        when(dishMapper.selectById(3L)).thenReturn(dish(3L, 1L, CanteenBaseConstants.STATUS_ACTIVE));
        when(lineMapper.selectCount(any())).thenReturn(0L);
        when(txService.create(eq(1L), any(CanteenMenuLine.class), anyString(), anyString(), eq(operator),
                eq("k"), anyString())).thenReturn(101L);

        assertEquals("101", service.create(createRequest(), "k"));

        verify(companyScopeResolver).assertWritable(2L, 1L);
        ArgumentCaptor<CanteenMenuLine> captor = ArgumentCaptor.forClass(CanteenMenuLine.class);
        ArgumentCaptor<String> jsonCaptor = ArgumentCaptor.forClass(String.class);
        verify(txService).create(eq(1L), captor.capture(), jsonCaptor.capture(), anyString(), eq(operator),
                eq("k"), anyString());
        CanteenMenuLine saved = captor.getValue();
        assertEquals(20L, saved.getMenuId());
        assertEquals(10L, saved.getCanteenId());
        assertEquals(2L, saved.getMealPeriodId());
        assertEquals(3L, saved.getDishId());
        assertEquals(LocalDate.of(2026, 3, 2), saved.getServiceDate());
        assertEquals(BigDecimal.ZERO, saved.getSoldQuantity());
        assertEquals(CanteenBaseConstants.LINE_STATUS_PLANNED, saved.getLineStatus());
        assertEquals(0, saved.getSortOrder());
        assertTrue(jsonCaptor.getValue().contains("\"lineStatus\":\"PLANNED\""));
        assertTrue(jsonCaptor.getValue().contains("\"serviceDate\":\"2026-03-02\""));
    }

    @Test
    void create_rejectsMissingFieldsInvalidQuantitiesAndLineStatus() {
        assertEquals("请求体不能为空", assertThrows(ServiceException.class,
                () -> service.create(null, "k")).getMessage());

        CanteenMenuLineUpsertRequest noMenu = createRequest();
        noMenu.setMenuId(null);
        assertEquals("菜单ID不能为空", assertThrows(ServiceException.class,
                () -> service.create(noMenu, "k")).getMessage());

        CanteenMenuLineUpsertRequest noMeal = createRequest();
        noMeal.setMealPeriodId(null);
        assertEquals("餐次ID不能为空", assertThrows(ServiceException.class,
                () -> service.create(noMeal, "k")).getMessage());

        CanteenMenuLineUpsertRequest noDish = createRequest();
        noDish.setDishId(null);
        assertEquals("菜品ID不能为空", assertThrows(ServiceException.class,
                () -> service.create(noDish, "k")).getMessage());

        CanteenMenuLineUpsertRequest noDate = createRequest();
        noDate.setServiceDate(null);
        assertEquals("供餐日期不能为空", assertThrows(ServiceException.class,
                () -> service.create(noDate, "k")).getMessage());

        CanteenMenuLineUpsertRequest negativePlanned = createRequest();
        negativePlanned.setPlannedQuantity(new BigDecimal("-1"));
        assertEquals("计划供应数量不能为负数", assertThrows(ServiceException.class,
                () -> service.create(negativePlanned, "k")).getMessage());

        CanteenMenuLineUpsertRequest negativeAvailable = createRequest();
        negativeAvailable.setAvailableQuantity(new BigDecimal("-1"));
        assertEquals("可供应数量不能为负数", assertThrows(ServiceException.class,
                () -> service.create(negativeAvailable, "k")).getMessage());

        CanteenMenuLineUpsertRequest overAvailable = createRequest();
        overAvailable.setAvailableQuantity(new BigDecimal("101"));
        assertEquals("可供应数量不能超过计划供应数量", assertThrows(ServiceException.class,
                () -> service.create(overAvailable, "k")).getMessage());

        CanteenMenuLineUpsertRequest nonPlanned = createRequest();
        nonPlanned.setLineStatus("AVAILABLE");
        assertEquals("新建明细状态仅支持 PLANNED", assertThrows(ServiceException.class,
                () -> service.create(nonPlanned, "k")).getMessage());

        CanteenMenuLineUpsertRequest badStatus = createRequest();
        badStatus.setLineStatus("BAD");
        assertEquals("明细状态不正确：BAD", assertThrows(ServiceException.class,
                () -> service.create(badStatus, "k")).getMessage());

        CanteenMenuLineUpsertRequest badSort = createRequest();
        badSort.setSortOrder(-1);
        assertEquals("排序号不能为负数", assertThrows(ServiceException.class,
                () -> service.create(badSort, "k")).getMessage());
        verify(txService, never()).create(any(), any(), anyString(), anyString(), any(), anyString(),
                anyString());
    }

    @Test
    void create_rejectsMenuMealDishDateAndUniquenessGuards() {
        assertEquals("菜单不存在或无权访问", assertThrows(ServiceException.class,
                () -> service.create(createRequest(), "k")).getMessage());

        when(menuMapper.selectById(20L)).thenReturn(
                menu(20L, 1L, 10L, CanteenBaseConstants.MENU_STATUS_PUBLISHED));
        assertEquals("仅草稿菜单可维护明细", assertThrows(ServiceException.class,
                () -> service.create(createRequest(), "k")).getMessage());

        when(menuMapper.selectById(20L)).thenReturn(
                menu(20L, 1L, 10L, CanteenBaseConstants.MENU_STATUS_DRAFT));
        assertEquals("餐次不存在或无权访问", assertThrows(ServiceException.class,
                () -> service.create(createRequest(), "k")).getMessage());

        when(mealPeriodMapper.selectById(2L)).thenReturn(period(2L, 1L, 11L));
        assertEquals("餐次与菜单餐厅不一致", assertThrows(ServiceException.class,
                () -> service.create(createRequest(), "k")).getMessage());

        when(mealPeriodMapper.selectById(2L)).thenReturn(period(2L, 1L, 10L));
        assertEquals("菜品不存在或无权访问", assertThrows(ServiceException.class,
                () -> service.create(createRequest(), "k")).getMessage());

        when(dishMapper.selectById(3L)).thenReturn(dish(3L, 1L, CanteenBaseConstants.STATUS_INACTIVE));
        assertEquals("菜品未启用", assertThrows(ServiceException.class,
                () -> service.create(createRequest(), "k")).getMessage());

        when(dishMapper.selectById(3L)).thenReturn(dish(3L, 1L, CanteenBaseConstants.STATUS_ACTIVE));
        CanteenMenuLineUpsertRequest outOfRange = createRequest();
        outOfRange.setServiceDate(LocalDate.of(2026, 3, 8));
        assertEquals("供餐日期不在菜单生效日期范围内", assertThrows(ServiceException.class,
                () -> service.create(outOfRange, "k")).getMessage());

        when(lineMapper.selectCount(any())).thenReturn(1L);
        assertEquals("同一菜单同餐次同日期菜品明细已存在", assertThrows(ServiceException.class,
                () -> service.create(createRequest(), "k")).getMessage());
        verify(txService, never()).create(any(), any(), anyString(), anyString(), any(), anyString(),
                anyString());
    }

    @Test
    void create_replaysIdempotentResultWithoutLookups() {
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(101L);

        assertEquals("101", service.create(createRequest(), "k"));

        verify(menuMapper, never()).selectById(any());
        verify(txService, never()).create(any(), any(), anyString(), anyString(), any(), anyString(),
                anyString());
    }

    @Test
    void update_rejectsNonDraftMenuMenuChangeStatusChangeAndInvalidRefs() {
        CanteenMenuLine current = line(30L, 20L);
        when(lineMapper.selectById(30L)).thenReturn(current);
        CanteenMenu menu = menu(20L, 1L, 10L, CanteenBaseConstants.MENU_STATUS_PUBLISHED);
        when(menuMapper.selectById(20L)).thenReturn(menu);
        when(mealPeriodMapper.selectById(2L)).thenReturn(period(2L, 1L, 10L));
        when(dishMapper.selectById(3L)).thenReturn(dish(3L, 1L, CanteenBaseConstants.STATUS_ACTIVE));
        CanteenMenuLineUpsertRequest request = createRequest();
        request.setId(30L);

        assertEquals("仅草稿菜单可维护明细", assertThrows(ServiceException.class,
                () -> service.update(request, "k")).getMessage());

        menu.setStatus(CanteenBaseConstants.MENU_STATUS_DRAFT);
        CanteenMenuLineUpsertRequest moveMenu = createRequest();
        moveMenu.setId(30L);
        moveMenu.setMenuId(21L);
        assertEquals("明细所属菜单不允许修改", assertThrows(ServiceException.class,
                () -> service.update(moveMenu, "k")).getMessage());

        CanteenMenuLineUpsertRequest statusChange = createRequest();
        statusChange.setId(30L);
        statusChange.setLineStatus("AVAILABLE");
        assertEquals("明细状态请通过状态变更接口维护", assertThrows(ServiceException.class,
                () -> service.update(statusChange, "k")).getMessage());

        when(mealPeriodMapper.selectById(2L)).thenReturn(period(2L, 1L, 11L));
        CanteenMenuLineUpsertRequest wrongPeriod = createRequest();
        wrongPeriod.setId(30L);
        assertEquals("餐次与菜单餐厅不一致", assertThrows(ServiceException.class,
                () -> service.update(wrongPeriod, "k")).getMessage());

        when(mealPeriodMapper.selectById(2L)).thenReturn(period(2L, 1L, 10L));
        when(dishMapper.selectById(3L)).thenReturn(dish(3L, 1L, CanteenBaseConstants.STATUS_INACTIVE));
        CanteenMenuLineUpsertRequest inactiveDish = createRequest();
        inactiveDish.setId(30L);
        assertEquals("菜品未启用", assertThrows(ServiceException.class,
                () -> service.update(inactiveDish, "k")).getMessage());
        verify(txService, never()).update(any(), any(), any(), anyString(), anyString(), anyString(), any(),
                anyString(), anyString());
    }

    @Test
    void update_passesPatchedLineAndSnapshotsToTx() {
        CanteenMenuLine current = line(30L, 20L);
        when(lineMapper.selectById(30L)).thenReturn(current);
        when(menuMapper.selectById(20L)).thenReturn(
                menu(20L, 1L, 10L, CanteenBaseConstants.MENU_STATUS_DRAFT));
        when(mealPeriodMapper.selectById(2L)).thenReturn(period(2L, 1L, 10L));
        when(dishMapper.selectById(3L)).thenReturn(dish(3L, 1L, CanteenBaseConstants.STATUS_ACTIVE));
        when(lineMapper.selectCount(any())).thenReturn(0L);
        CanteenMenuLineUpsertRequest request = createRequest();
        request.setId(30L);
        request.setPlannedQuantity(new BigDecimal("120"));
        request.setSortOrder(2);

        service.update(request, "k");

        ArgumentCaptor<CanteenMenuLine> patchCaptor = ArgumentCaptor.forClass(CanteenMenuLine.class);
        ArgumentCaptor<String> beforeCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> afterCaptor = ArgumentCaptor.forClass(String.class);
        verify(txService).update(eq(1L), eq(current), patchCaptor.capture(), beforeCaptor.capture(),
                afterCaptor.capture(), eq(CanteenBaseConstants.DEFAULT_UPDATE_REASON), eq(operator), eq("k"),
                anyString());
        assertEquals(new BigDecimal("120"), patchCaptor.getValue().getPlannedQuantity());
        assertEquals(2, patchCaptor.getValue().getSortOrder());
        assertTrue(beforeCaptor.getValue().contains("\"plannedQuantity\":\"100\""));
        assertTrue(afterCaptor.getValue().contains("\"plannedQuantity\":\"120\""));
    }

    @Test
    void changeStatus_appliesLineMatrixAndMapsCancelledChangeType() {
        CanteenMenuLine current = line(30L, 20L);
        when(lineMapper.selectById(30L)).thenReturn(current);
        when(menuMapper.selectById(20L)).thenReturn(
                menu(20L, 1L, 10L, CanteenBaseConstants.MENU_STATUS_DRAFT));

        service.changeStatus(1L, 30L, statusRequest("AVAILABLE"), "k");
        verify(txService).transition(eq(1L), eq(current), eq(CanteenBaseConstants.LINE_STATUS_AVAILABLE),
                eq(CanteenBaseConstants.HISTORY_CHANGE_STATUS), anyString(), anyString(),
                eq(CanteenBaseConstants.DEFAULT_STATUS_REASON), eq(operator), eq("k"), anyString());

        service.changeStatus(1L, 30L, statusRequest("CANCELLED"), "k");
        verify(txService).transition(eq(1L), eq(current), eq(CanteenBaseConstants.LINE_STATUS_CANCELLED),
                eq(CanteenBaseConstants.HISTORY_CHANGE_CANCEL), anyString(), anyString(),
                eq(CanteenBaseConstants.DEFAULT_STATUS_REASON), eq(operator), eq("k"), anyString());

        assertEquals("明细状态不能从 PLANNED 变更为 PLANNED", assertThrows(ServiceException.class,
                () -> service.changeStatus(1L, 30L, statusRequest("PLANNED"), "k")).getMessage());
        assertEquals("目标状态不正确：BAD", assertThrows(ServiceException.class,
                () -> service.changeStatus(1L, 30L, statusRequest("BAD"), "k")).getMessage());
        assertEquals("目标状态不能为空", assertThrows(ServiceException.class,
                () -> service.changeStatus(1L, 30L, statusRequest(null), "k")).getMessage());

        current.setLineStatus(CanteenBaseConstants.LINE_STATUS_AVAILABLE);
        assertEquals("明细状态不允许从 AVAILABLE 变更为 PLANNED", assertThrows(ServiceException.class,
                () -> service.changeStatus(1L, 30L, statusRequest("PLANNED"), "k")).getMessage());

        current.setLineStatus(CanteenBaseConstants.LINE_STATUS_PLANNED);
        when(menuMapper.selectById(20L)).thenReturn(
                menu(20L, 1L, 10L, CanteenBaseConstants.MENU_STATUS_EXPIRED));
        assertEquals("仅草稿或已发布菜单可变更明细状态", assertThrows(ServiceException.class,
                () -> service.changeStatus(1L, 30L, statusRequest("AVAILABLE"), "k")).getMessage());
    }

    @Test
    void pageAndDetailGuardsEnforceCompanyMenuScope() {
        assertEquals("查询条件不能为空", assertThrows(ServiceException.class,
                () -> service.page(null)).getMessage());
        assertEquals("缺少公司ID", assertThrows(ServiceException.class,
                () -> service.page(new CanteenMenuLineQuery())).getMessage());

        CanteenMenuLineQuery noMenu = new CanteenMenuLineQuery();
        noMenu.setCompanyId(1L);
        assertEquals("菜单ID不能为空", assertThrows(ServiceException.class,
                () -> service.page(noMenu)).getMessage());

        CanteenMenuLineQuery unknownMenu = new CanteenMenuLineQuery();
        unknownMenu.setCompanyId(1L);
        unknownMenu.setMenuId(20L);
        assertEquals("菜单不存在或无权访问", assertThrows(ServiceException.class,
                () -> service.page(unknownMenu)).getMessage());

        assertEquals("缺少公司ID", assertThrows(ServiceException.class,
                () -> service.detail(null, 30L)).getMessage());
        assertEquals("明细ID不能为空", assertThrows(ServiceException.class,
                () -> service.detail(1L, null)).getMessage());
        assertEquals("菜单明细不存在或无权访问", assertThrows(ServiceException.class,
                () -> service.detail(1L, 30L)).getMessage());
    }
}
