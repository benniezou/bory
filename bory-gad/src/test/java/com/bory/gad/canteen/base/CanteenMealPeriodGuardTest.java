package com.bory.gad.canteen.base;

import com.bory.common.exception.ServiceException;
import com.bory.gad.canteen.base.constants.CanteenBaseConstants;
import com.bory.gad.canteen.base.domain.Canteen;
import com.bory.gad.canteen.base.domain.CanteenMealPeriod;
import com.bory.gad.canteen.base.dto.CanteenMealPeriodQuery;
import com.bory.gad.canteen.base.dto.CanteenMealPeriodUpsertRequest;
import com.bory.gad.canteen.base.dto.CanteenStatusRequest;
import com.bory.gad.canteen.base.mapper.CanteenMapper;
import com.bory.gad.canteen.base.mapper.CanteenMealPeriodMapper;
import com.bory.gad.canteen.base.service.impl.CanteenMealPeriodServiceImpl;
import com.bory.gad.canteen.base.service.impl.CanteenMealPeriodTxService;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.time.LocalTime;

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

/** 餐次定义守卫：时段先后、预约标记、餐厅关闭禁维护、编码不可改与启停矩阵。 */
class CanteenMealPeriodGuardTest extends CanteenBaseGuardTestBase {

    private CanteenMealPeriodTxService txService;

    private CanteenMealPeriodMapper mealPeriodMapper;

    private CanteenMapper canteenMapper;

    private IdempotencyGuard idempotencyGuard;

    private CompanyScopeResolver companyScopeResolver;

    private CanteenMealPeriodServiceImpl service;

    @BeforeEach
    void setUp() {
        txService = mock(CanteenMealPeriodTxService.class);
        mealPeriodMapper = mock(CanteenMealPeriodMapper.class);
        canteenMapper = mock(CanteenMapper.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        companyScopeResolver = mock(CompanyScopeResolver.class);
        service = new CanteenMealPeriodServiceImpl(txService, mealPeriodMapper, canteenMapper,
                idempotencyGuard, companyScopeResolver);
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

    private CanteenMealPeriodUpsertRequest createRequest() {
        CanteenMealPeriodUpsertRequest request = new CanteenMealPeriodUpsertRequest();
        request.setCompanyId(1L);
        request.setCanteenId(10L);
        request.setMealCode(" LUNCH ");
        request.setMealName(" 午餐 ");
        request.setMealType("lunch");
        request.setServiceStartTime(LocalTime.of(11, 30));
        request.setServiceEndTime(LocalTime.of(13, 0));
        request.setDefaultPrice(new BigDecimal("15.50"));
        request.setCurrencyCode("CNY");
        return request;
    }

    private CanteenMealPeriod period(long id, long companyId, long canteenId, String status) {
        CanteenMealPeriod period = new CanteenMealPeriod();
        period.setId(id);
        period.setCompanyId(companyId);
        period.setCanteenId(canteenId);
        period.setMealCode("LUNCH");
        period.setMealName("午餐");
        period.setMealType(CanteenBaseConstants.MEAL_TYPE_LUNCH);
        period.setServiceStartTime(LocalTime.of(11, 30));
        period.setServiceEndTime(LocalTime.of(13, 0));
        period.setBookingRequired(0);
        period.setBookingCutoffMinutes(0);
        period.setSortOrder(0);
        period.setStatus(status);
        return period;
    }

    private CanteenStatusRequest statusRequest(String targetStatus) {
        CanteenStatusRequest request = new CanteenStatusRequest();
        request.setTargetStatus(targetStatus);
        return request;
    }

    @Test
    void create_normalizesDefaultsAndPassesSnapshot() {
        when(canteenMapper.selectById(10L)).thenReturn(
                canteen(10L, 1L, CanteenBaseConstants.CANTEEN_STATUS_ACTIVE));
        when(txService.create(any(CanteenMealPeriod.class), anyString(), anyString(), eq(operator), eq("k"),
                anyString())).thenReturn(41L);

        assertEquals("41", service.create(createRequest(), "k"));

        verify(companyScopeResolver).assertWritable(2L, 1L);
        ArgumentCaptor<CanteenMealPeriod> captor = ArgumentCaptor.forClass(CanteenMealPeriod.class);
        ArgumentCaptor<String> jsonCaptor = ArgumentCaptor.forClass(String.class);
        verify(txService).create(captor.capture(), jsonCaptor.capture(), anyString(), eq(operator), eq("k"),
                anyString());
        CanteenMealPeriod saved = captor.getValue();
        assertEquals(1L, saved.getCompanyId());
        assertEquals(10L, saved.getCanteenId());
        assertEquals("LUNCH", saved.getMealCode());
        assertEquals("午餐", saved.getMealName());
        assertEquals(CanteenBaseConstants.MEAL_TYPE_LUNCH, saved.getMealType());
        assertEquals(LocalTime.of(11, 30), saved.getServiceStartTime());
        assertEquals(0, saved.getBookingRequired());
        assertEquals(0, saved.getBookingCutoffMinutes());
        assertEquals(0, saved.getSortOrder());
        assertEquals(CanteenBaseConstants.STATUS_ACTIVE, saved.getStatus());
        assertTrue(jsonCaptor.getValue().contains("\"mealCode\":\"LUNCH\""));
        assertTrue(jsonCaptor.getValue().contains("\"serviceStartTime\":\"11:30:00\""));
        assertTrue(jsonCaptor.getValue().contains("\"defaultPrice\":\"15.50\""));
    }

    @Test
    void create_rejectsMissingCanteenClosedCanteenAndInvalidFields() {
        CanteenMealPeriodUpsertRequest noCanteen = createRequest();
        noCanteen.setCanteenId(null);
        assertEquals("餐厅ID不能为空", assertThrows(ServiceException.class,
                () -> service.create(noCanteen, "k")).getMessage());
        assertEquals("餐厅不存在或无权访问", assertThrows(ServiceException.class,
                () -> service.create(createRequest(), "k")).getMessage());

        when(canteenMapper.selectById(10L)).thenReturn(
                canteen(10L, 1L, CanteenBaseConstants.CANTEEN_STATUS_CLOSED));
        assertEquals("已关闭餐厅不允许维护餐次", assertThrows(ServiceException.class,
                () -> service.create(createRequest(), "k")).getMessage());

        when(canteenMapper.selectById(10L)).thenReturn(
                canteen(10L, 1L, CanteenBaseConstants.CANTEEN_STATUS_ACTIVE));
        CanteenMealPeriodUpsertRequest blankCode = createRequest();
        blankCode.setMealCode(" ");
        assertEquals("餐次编码不能为空", assertThrows(ServiceException.class,
                () -> service.create(blankCode, "k")).getMessage());

        CanteenMealPeriodUpsertRequest blankName = createRequest();
        blankName.setMealName(" ");
        assertEquals("餐次名称不能为空", assertThrows(ServiceException.class,
                () -> service.create(blankName, "k")).getMessage());

        CanteenMealPeriodUpsertRequest missingType = createRequest();
        missingType.setMealType(null);
        assertEquals("餐次类型不能为空", assertThrows(ServiceException.class,
                () -> service.create(missingType, "k")).getMessage());

        CanteenMealPeriodUpsertRequest badType = createRequest();
        badType.setMealType("SNACK");
        assertEquals("餐次类型不正确：SNACK", assertThrows(ServiceException.class,
                () -> service.create(badType, "k")).getMessage());

        CanteenMealPeriodUpsertRequest missingStart = createRequest();
        missingStart.setServiceStartTime(null);
        assertEquals("供餐开始时间不能为空", assertThrows(ServiceException.class,
                () -> service.create(missingStart, "k")).getMessage());

        CanteenMealPeriodUpsertRequest missingEnd = createRequest();
        missingEnd.setServiceEndTime(null);
        assertEquals("供餐结束时间不能为空", assertThrows(ServiceException.class,
                () -> service.create(missingEnd, "k")).getMessage());

        CanteenMealPeriodUpsertRequest badRange = createRequest();
        badRange.setServiceStartTime(LocalTime.of(13, 0));
        badRange.setServiceEndTime(LocalTime.of(13, 0));
        assertEquals("供餐开始时间必须早于结束时间", assertThrows(ServiceException.class,
                () -> service.create(badRange, "k")).getMessage());

        CanteenMealPeriodUpsertRequest badBooking = createRequest();
        badBooking.setBookingRequired(2);
        assertEquals("是否需要预约仅支持 0 或 1", assertThrows(ServiceException.class,
                () -> service.create(badBooking, "k")).getMessage());

        CanteenMealPeriodUpsertRequest negativePrice = createRequest();
        negativePrice.setDefaultPrice(new BigDecimal("-1"));
        assertEquals("默认餐价不能为负数", assertThrows(ServiceException.class,
                () -> service.create(negativePrice, "k")).getMessage());

        CanteenMealPeriodUpsertRequest negativeCutoff = createRequest();
        negativeCutoff.setBookingCutoffMinutes(-5);
        assertEquals("预约截止提前分钟数不能为负数", assertThrows(ServiceException.class,
                () -> service.create(negativeCutoff, "k")).getMessage());
        verify(txService, never()).create(any(), anyString(), anyString(), any(), anyString(), anyString());
    }

    @Test
    void create_rejectsDuplicateCodeAndReplaysIdempotentResult() {
        when(canteenMapper.selectById(10L)).thenReturn(
                canteen(10L, 1L, CanteenBaseConstants.CANTEEN_STATUS_ACTIVE));
        when(mealPeriodMapper.selectCount(any())).thenReturn(1L);
        assertEquals("餐次编码已存在", assertThrows(ServiceException.class,
                () -> service.create(createRequest(), "k")).getMessage());

        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(55L);
        assertEquals("55", service.create(createRequest(), "k"));
        verify(txService, never()).create(any(), anyString(), anyString(), any(), anyString(), anyString());
    }

    @Test
    void update_rejectsCanteenChangeClosedCanteenCodeChangeAndStatusChange() {
        when(canteenMapper.selectById(10L)).thenReturn(
                canteen(10L, 1L, CanteenBaseConstants.CANTEEN_STATUS_ACTIVE));
        CanteenMealPeriod current = period(30L, 1L, 10L, CanteenBaseConstants.STATUS_ACTIVE);
        when(mealPeriodMapper.selectById(30L)).thenReturn(current);

        CanteenMealPeriodUpsertRequest moveCanteen = createRequest();
        moveCanteen.setId(30L);
        moveCanteen.setCanteenId(11L);
        assertEquals("餐次所属餐厅不允许修改", assertThrows(ServiceException.class,
                () -> service.update(moveCanteen, "k")).getMessage());

        when(canteenMapper.selectById(10L)).thenReturn(
                canteen(10L, 1L, CanteenBaseConstants.CANTEEN_STATUS_CLOSED));
        CanteenMealPeriodUpsertRequest closedCanteen = createRequest();
        closedCanteen.setId(30L);
        assertEquals("已关闭餐厅不允许维护餐次", assertThrows(ServiceException.class,
                () -> service.update(closedCanteen, "k")).getMessage());

        when(canteenMapper.selectById(10L)).thenReturn(
                canteen(10L, 1L, CanteenBaseConstants.CANTEEN_STATUS_ACTIVE));
        CanteenMealPeriodUpsertRequest codeChange = createRequest();
        codeChange.setId(30L);
        codeChange.setMealCode("DINNER");
        assertEquals("餐次编码不允许修改", assertThrows(ServiceException.class,
                () -> service.update(codeChange, "k")).getMessage());

        CanteenMealPeriodUpsertRequest statusChange = createRequest();
        statusChange.setId(30L);
        statusChange.setStatus("INACTIVE");
        assertEquals("餐次状态请通过状态变更接口维护", assertThrows(ServiceException.class,
                () -> service.update(statusChange, "k")).getMessage());
        verify(txService, never()).update(any(), any(), anyString(), anyString(), anyString(), any(),
                anyString(), anyString());
    }

    @Test
    void update_passesPatchedPeriodAndSnapshotsToTx() {
        when(canteenMapper.selectById(10L)).thenReturn(
                canteen(10L, 1L, CanteenBaseConstants.CANTEEN_STATUS_ACTIVE));
        CanteenMealPeriod current = period(30L, 1L, 10L, CanteenBaseConstants.STATUS_ACTIVE);
        when(mealPeriodMapper.selectById(30L)).thenReturn(current);
        CanteenMealPeriodUpsertRequest request = createRequest();
        request.setId(30L);
        request.setMealName("午餐（新）");

        service.update(request, "k");

        ArgumentCaptor<CanteenMealPeriod> patchCaptor = ArgumentCaptor.forClass(CanteenMealPeriod.class);
        ArgumentCaptor<String> beforeCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> afterCaptor = ArgumentCaptor.forClass(String.class);
        verify(txService).update(eq(current), patchCaptor.capture(), beforeCaptor.capture(),
                afterCaptor.capture(), eq(CanteenBaseConstants.DEFAULT_UPDATE_REASON), eq(operator), eq("k"),
                anyString());
        assertEquals("午餐（新）", patchCaptor.getValue().getMealName());
        assertTrue(beforeCaptor.getValue().contains("\"mealName\":\"午餐\""));
        assertTrue(afterCaptor.getValue().contains("\"mealName\":\"午餐（新）\""));
    }

    @Test
    void changeStatus_appliesActiveInactiveMatrixAndRejectsInvalid() {
        CanteenMealPeriod current = period(30L, 1L, 10L, CanteenBaseConstants.STATUS_ACTIVE);
        when(mealPeriodMapper.selectById(30L)).thenReturn(current);

        service.changeStatus(1L, 30L, statusRequest("INACTIVE"), "k");
        verify(txService).transition(eq(current), eq(CanteenBaseConstants.STATUS_INACTIVE), anyString(),
                anyString(), eq(CanteenBaseConstants.DEFAULT_STATUS_REASON), eq(operator), eq("k"), anyString());

        assertEquals("餐次状态不能从 ACTIVE 变更为 ACTIVE", assertThrows(ServiceException.class,
                () -> service.changeStatus(1L, 30L, statusRequest("ACTIVE"), "k")).getMessage());
        assertEquals("目标状态不正确：BAD", assertThrows(ServiceException.class,
                () -> service.changeStatus(1L, 30L, statusRequest("BAD"), "k")).getMessage());
        assertEquals("目标状态不能为空", assertThrows(ServiceException.class,
                () -> service.changeStatus(1L, 30L, statusRequest(null), "k")).getMessage());

        current.setStatus("CLOSED");
        assertEquals("餐次状态不允许从 CLOSED 变更为 ACTIVE", assertThrows(ServiceException.class,
                () -> service.changeStatus(1L, 30L, statusRequest("ACTIVE"), "k")).getMessage());
    }

    @Test
    void pageAndDetailGuardsEnforceCompanyScope() {
        assertEquals("查询条件不能为空", assertThrows(ServiceException.class,
                () -> service.page(null)).getMessage());
        assertEquals("缺少公司ID", assertThrows(ServiceException.class,
                () -> service.page(new CanteenMealPeriodQuery())).getMessage());
        assertEquals("缺少公司ID", assertThrows(ServiceException.class,
                () -> service.detail(null, 30L)).getMessage());
        assertEquals("餐次ID不能为空", assertThrows(ServiceException.class,
                () -> service.detail(1L, null)).getMessage());
        assertEquals("餐次不存在或无权访问", assertThrows(ServiceException.class,
                () -> service.detail(1L, 30L)).getMessage());
    }
}
