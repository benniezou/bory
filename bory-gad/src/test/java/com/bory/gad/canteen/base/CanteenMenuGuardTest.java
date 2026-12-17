package com.bory.gad.canteen.base;

import com.bory.common.exception.ServiceException;
import com.bory.gad.canteen.base.constants.CanteenBaseConstants;
import com.bory.gad.canteen.base.domain.Canteen;
import com.bory.gad.canteen.base.domain.CanteenMenu;
import com.bory.gad.canteen.base.domain.CanteenMenuLine;
import com.bory.gad.canteen.base.dto.CanteenActionRequest;
import com.bory.gad.canteen.base.dto.CanteenMenuQuery;
import com.bory.gad.canteen.base.dto.CanteenMenuUpsertRequest;
import com.bory.gad.canteen.base.mapper.CanteenMapper;
import com.bory.gad.canteen.base.mapper.CanteenMenuLineMapper;
import com.bory.gad.canteen.base.mapper.CanteenMenuMapper;
import com.bory.gad.canteen.base.service.impl.CanteenMenuServiceImpl;
import com.bory.gad.canteen.base.service.impl.CanteenMenuTxService;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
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

/** 菜单守卫：仅草稿可改、发布须有明细并落发布快照、到期/取消须按矩阵且取消必填原因。 */
class CanteenMenuGuardTest extends CanteenBaseGuardTestBase {

    private CanteenMenuTxService txService;

    private CanteenMenuMapper menuMapper;

    private CanteenMenuLineMapper menuLineMapper;

    private CanteenMapper canteenMapper;

    private IdempotencyGuard idempotencyGuard;

    private CompanyScopeResolver companyScopeResolver;

    private CanteenMenuServiceImpl service;

    @BeforeEach
    void setUp() {
        txService = mock(CanteenMenuTxService.class);
        menuMapper = mock(CanteenMenuMapper.class);
        menuLineMapper = mock(CanteenMenuLineMapper.class);
        canteenMapper = mock(CanteenMapper.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        companyScopeResolver = mock(CompanyScopeResolver.class);
        service = new CanteenMenuServiceImpl(txService, menuMapper, menuLineMapper, canteenMapper,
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

    private CanteenMenuUpsertRequest createRequest() {
        CanteenMenuUpsertRequest request = new CanteenMenuUpsertRequest();
        request.setCompanyId(1L);
        request.setCanteenId(10L);
        request.setMenuCode(" M-01 ");
        request.setMenuName(" 周菜单 ");
        request.setMenuType("daily");
        request.setEffectiveFrom(LocalDate.of(2026, 3, 1));
        request.setEffectiveTo(LocalDate.of(2026, 3, 7));
        return request;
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

    private CanteenMenuLine line(long id, long menuId) {
        CanteenMenuLine line = new CanteenMenuLine();
        line.setId(id);
        line.setMenuId(menuId);
        line.setCanteenId(10L);
        line.setMealPeriodId(2L);
        line.setDishId(3L);
        line.setServiceDate(LocalDate.of(2026, 3, 1));
        line.setPlannedQuantity(new BigDecimal("100"));
        line.setSalePrice(new BigDecimal("15.00"));
        line.setAvailableQuantity(new BigDecimal("100"));
        line.setSoldQuantity(BigDecimal.ZERO);
        line.setLineStatus(CanteenBaseConstants.LINE_STATUS_PLANNED);
        line.setSortOrder(1);
        return line;
    }

    @Test
    void create_forcesDraftCreatedByAndPassesSnapshot() {
        when(canteenMapper.selectById(10L)).thenReturn(
                canteen(10L, 1L, CanteenBaseConstants.CANTEEN_STATUS_ACTIVE));
        when(menuMapper.selectCount(any())).thenReturn(0L);
        when(txService.create(any(CanteenMenu.class), anyString(), anyString(), eq(operator), eq("k"),
                anyString())).thenReturn(71L);

        assertEquals("71", service.create(createRequest(), "k"));

        verify(companyScopeResolver).assertWritable(2L, 1L);
        ArgumentCaptor<CanteenMenu> captor = ArgumentCaptor.forClass(CanteenMenu.class);
        ArgumentCaptor<String> jsonCaptor = ArgumentCaptor.forClass(String.class);
        verify(txService).create(captor.capture(), jsonCaptor.capture(), anyString(), eq(operator), eq("k"),
                anyString());
        CanteenMenu saved = captor.getValue();
        assertEquals(1L, saved.getCompanyId());
        assertEquals(10L, saved.getCanteenId());
        assertEquals("M-01", saved.getMenuCode());
        assertEquals("周菜单", saved.getMenuName());
        assertEquals(CanteenBaseConstants.MENU_TYPE_DAILY, saved.getMenuType());
        assertEquals(CanteenBaseConstants.MENU_STATUS_DRAFT, saved.getStatus());
        assertEquals(2L, saved.getCreatedBy());
        assertTrue(jsonCaptor.getValue().contains("\"status\":\"DRAFT\""));
        assertTrue(jsonCaptor.getValue().contains("\"effectiveFrom\":\"2026-03-01\""));
    }

    @Test
    void create_rejectsMissingFieldsBadDatesInvalidEnumsAndNonDraftStatus() {
        assertEquals("请求体不能为空", assertThrows(ServiceException.class,
                () -> service.create(null, "k")).getMessage());

        CanteenMenuUpsertRequest noCompany = createRequest();
        noCompany.setCompanyId(null);
        assertEquals("缺少公司ID", assertThrows(ServiceException.class,
                () -> service.create(noCompany, "k")).getMessage());

        CanteenMenuUpsertRequest blankCode = createRequest();
        blankCode.setMenuCode(" ");
        assertEquals("菜单编码不能为空", assertThrows(ServiceException.class,
                () -> service.create(blankCode, "k")).getMessage());

        CanteenMenuUpsertRequest blankName = createRequest();
        blankName.setMenuName(" ");
        assertEquals("菜单名称不能为空", assertThrows(ServiceException.class,
                () -> service.create(blankName, "k")).getMessage());

        CanteenMenuUpsertRequest badType = createRequest();
        badType.setMenuType("SPECIAL_X");
        assertEquals("菜单类型不正确：SPECIAL_X", assertThrows(ServiceException.class,
                () -> service.create(badType, "k")).getMessage());

        CanteenMenuUpsertRequest missingFrom = createRequest();
        missingFrom.setEffectiveFrom(null);
        assertEquals("生效开始日期不能为空", assertThrows(ServiceException.class,
                () -> service.create(missingFrom, "k")).getMessage());

        CanteenMenuUpsertRequest badRange = createRequest();
        badRange.setEffectiveTo(LocalDate.of(2026, 2, 28));
        assertEquals("生效结束日期不能早于生效开始日期", assertThrows(ServiceException.class,
                () -> service.create(badRange, "k")).getMessage());

        CanteenMenuUpsertRequest badStatus = createRequest();
        badStatus.setStatus("BAD");
        assertEquals("菜单状态不正确：BAD", assertThrows(ServiceException.class,
                () -> service.create(badStatus, "k")).getMessage());

        CanteenMenuUpsertRequest publishedCreate = createRequest();
        publishedCreate.setStatus("PUBLISHED");
        assertEquals("新建菜单状态仅支持 DRAFT", assertThrows(ServiceException.class,
                () -> service.create(publishedCreate, "k")).getMessage());

        CanteenMenuUpsertRequest noCanteen = createRequest();
        noCanteen.setCanteenId(null);
        assertEquals("餐厅ID不能为空", assertThrows(ServiceException.class,
                () -> service.create(noCanteen, "k")).getMessage());
    }

    @Test
    void create_rejectsUnknownCanteenDuplicateCodeAndReplaysIdempotentResult() {
        assertEquals("餐厅不存在或无权访问", assertThrows(ServiceException.class,
                () -> service.create(createRequest(), "k")).getMessage());

        when(canteenMapper.selectById(10L)).thenReturn(
                canteen(10L, 1L, CanteenBaseConstants.CANTEEN_STATUS_ACTIVE));
        when(menuMapper.selectCount(any())).thenReturn(1L);
        assertEquals("菜单编码已存在", assertThrows(ServiceException.class,
                () -> service.create(createRequest(), "k")).getMessage());

        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(88L);
        assertEquals("88", service.create(createRequest(), "k"));
        verify(txService, never()).create(any(), anyString(), anyString(), any(), anyString(), anyString());
    }

    @Test
    void update_rejectsNonDraftCodeChangeCanteenChangeAndStatusChange() {
        CanteenMenu current = menu(20L, 1L, 10L, CanteenBaseConstants.MENU_STATUS_PUBLISHED);
        when(menuMapper.selectById(20L)).thenReturn(current);
        CanteenMenuUpsertRequest request = createRequest();
        request.setId(20L);
        assertEquals("仅草稿菜单允许修改", assertThrows(ServiceException.class,
                () -> service.update(request, "k")).getMessage());

        current.setStatus(CanteenBaseConstants.MENU_STATUS_DRAFT);
        CanteenMenuUpsertRequest codeChange = createRequest();
        codeChange.setId(20L);
        codeChange.setMenuCode("M-02");
        assertEquals("菜单编码不允许修改", assertThrows(ServiceException.class,
                () -> service.update(codeChange, "k")).getMessage());

        CanteenMenuUpsertRequest canteenChange = createRequest();
        canteenChange.setId(20L);
        canteenChange.setCanteenId(11L);
        assertEquals("菜单所属餐厅不允许修改", assertThrows(ServiceException.class,
                () -> service.update(canteenChange, "k")).getMessage());

        CanteenMenuUpsertRequest statusChange = createRequest();
        statusChange.setId(20L);
        statusChange.setStatus("PUBLISHED");
        assertEquals("菜单状态请通过状态变更接口维护", assertThrows(ServiceException.class,
                () -> service.update(statusChange, "k")).getMessage());
        verify(txService, never()).update(any(), any(), anyString(), anyString(), anyString(), any(),
                anyString(), anyString());
    }

    @Test
    void update_passesPatchedMenuAndSnapshotsToTx() {
        CanteenMenu current = menu(20L, 1L, 10L, CanteenBaseConstants.MENU_STATUS_DRAFT);
        when(menuMapper.selectById(20L)).thenReturn(current);
        CanteenMenuUpsertRequest request = createRequest();
        request.setId(20L);
        request.setMenuName("周菜单（新）");

        service.update(request, "k");

        ArgumentCaptor<CanteenMenu> patchCaptor = ArgumentCaptor.forClass(CanteenMenu.class);
        ArgumentCaptor<String> beforeCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> afterCaptor = ArgumentCaptor.forClass(String.class);
        verify(txService).update(eq(current), patchCaptor.capture(), beforeCaptor.capture(),
                afterCaptor.capture(), eq(CanteenBaseConstants.DEFAULT_UPDATE_REASON), eq(operator), eq("k"),
                anyString());
        assertEquals("周菜单（新）", patchCaptor.getValue().getMenuName());
        assertTrue(beforeCaptor.getValue().contains("\"menuName\":\"周菜单\""));
        assertTrue(afterCaptor.getValue().contains("\"menuName\":\"周菜单（新）\""));
    }

    @Test
    void publish_requiresLinesAndTransitionsWithPublishSnapshot() {
        CanteenMenu current = menu(20L, 1L, 10L, CanteenBaseConstants.MENU_STATUS_DRAFT);
        when(menuMapper.selectById(20L)).thenReturn(current);
        when(menuLineMapper.selectList(any())).thenReturn(List.of());
        assertEquals("菜单至少需要一条明细才能发布", assertThrows(ServiceException.class,
                () -> service.publish(1L, 20L, null, "k")).getMessage());

        when(menuLineMapper.selectList(any())).thenReturn(List.of(line(31L, 20L)));
        service.publish(1L, 20L, null, "k");

        ArgumentCaptor<String> afterCaptor = ArgumentCaptor.forClass(String.class);
        verify(txService).transition(eq(current), eq(CanteenBaseConstants.MENU_STATUS_PUBLISHED), eq(2L),
                eq(CanteenBaseConstants.HISTORY_CHANGE_PUBLISH), eq(CanteenBaseConstants.ACTION_PUBLISH),
                anyString(), afterCaptor.capture(), eq(CanteenBaseConstants.DEFAULT_MENU_PUBLISH_REASON),
                eq(operator), eq("k"), anyString());
        assertTrue(afterCaptor.getValue().contains("\"lineCount\":1"));
        assertTrue(afterCaptor.getValue().contains("\"lines\""));
    }

    @Test
    void publish_rejectsSameInvalidOriginAndUsesRequestReason() {
        CanteenMenu current = menu(20L, 1L, 10L, CanteenBaseConstants.MENU_STATUS_PUBLISHED);
        when(menuMapper.selectById(20L)).thenReturn(current);
        assertEquals("菜单状态不能从 PUBLISHED 变更为 PUBLISHED", assertThrows(ServiceException.class,
                () -> service.publish(1L, 20L, null, "k")).getMessage());

        current.setStatus(CanteenBaseConstants.MENU_STATUS_EXPIRED);
        assertEquals("菜单状态不允许从 EXPIRED 变更为 PUBLISHED", assertThrows(ServiceException.class,
                () -> service.publish(1L, 20L, null, "k")).getMessage());

        current.setStatus(CanteenBaseConstants.MENU_STATUS_DRAFT);
        when(menuLineMapper.selectList(any())).thenReturn(List.of(line(31L, 20L)));
        CanteenActionRequest request = new CanteenActionRequest();
        request.setChangeReason(" 正式上线 ");
        service.publish(1L, 20L, request, "k");
        verify(txService).transition(eq(current), eq(CanteenBaseConstants.MENU_STATUS_PUBLISHED), eq(2L),
                eq(CanteenBaseConstants.HISTORY_CHANGE_PUBLISH), eq(CanteenBaseConstants.ACTION_PUBLISH),
                anyString(), anyString(), eq("正式上线"), eq(operator), eq("k"), anyString());
    }

    @Test
    void expire_andCancel_followMatrixAndRequireCancelReason() {
        CanteenMenu current = menu(20L, 1L, 10L, CanteenBaseConstants.MENU_STATUS_PUBLISHED);
        when(menuMapper.selectById(20L)).thenReturn(current);

        assertEquals("取消原因不能为空", assertThrows(ServiceException.class,
                () -> service.cancel(1L, 20L, null, "k")).getMessage());

        CanteenActionRequest blankCancel = new CanteenActionRequest();
        blankCancel.setReason("  ");
        assertEquals("取消原因不能为空", assertThrows(ServiceException.class,
                () -> service.cancel(1L, 20L, blankCancel, "k")).getMessage());

        CanteenActionRequest cancel = new CanteenActionRequest();
        cancel.setReason(" 不做了 ");
        current.setStatus(CanteenBaseConstants.MENU_STATUS_CANCELLED);
        assertEquals("菜单状态不能从 CANCELLED 变更为 CANCELLED", assertThrows(ServiceException.class,
                () -> service.cancel(1L, 20L, cancel, "k")).getMessage());

        current.setStatus(CanteenBaseConstants.MENU_STATUS_DRAFT);
        assertEquals("菜单状态不允许从 DRAFT 变更为 EXPIRED", assertThrows(ServiceException.class,
                () -> service.expire(1L, 20L, null, "k")).getMessage());

        current.setStatus(CanteenBaseConstants.MENU_STATUS_PUBLISHED);
        service.expire(1L, 20L, null, "k");
        verify(txService).transition(eq(current), eq(CanteenBaseConstants.MENU_STATUS_EXPIRED), isNull(),
                eq(CanteenBaseConstants.HISTORY_CHANGE_STATUS), eq(CanteenBaseConstants.ACTION_EXPIRE),
                anyString(), anyString(), eq(CanteenBaseConstants.DEFAULT_MENU_EXPIRE_REASON), eq(operator),
                eq("k"), anyString());

        current.setStatus(CanteenBaseConstants.MENU_STATUS_DRAFT);
        service.cancel(1L, 20L, cancel, "k");
        verify(txService).transition(eq(current), eq(CanteenBaseConstants.MENU_STATUS_CANCELLED), isNull(),
                eq(CanteenBaseConstants.HISTORY_CHANGE_CANCEL), eq(CanteenBaseConstants.ACTION_CANCEL),
                anyString(), anyString(), eq("不做了"), eq(operator), eq("k"), anyString());
    }

    @Test
    void menuActionsReplayIdempotentResultBeforeLoadingRecord() {
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(9L);

        service.publish(1L, 20L, null, "k");
        service.expire(1L, 20L, null, "k");
        CanteenActionRequest cancel = new CanteenActionRequest();
        cancel.setReason("撤销");
        service.cancel(1L, 20L, cancel, "k");

        verify(menuMapper, never()).selectById(any());
        verify(txService, never()).transition(any(), anyString(), any(), anyString(), anyString(), anyString(),
                anyString(), anyString(), any(), anyString(), anyString());
    }

    @Test
    void pageAndDetailGuardsEnforceCompanyScope() {
        assertEquals("查询条件不能为空", assertThrows(ServiceException.class,
                () -> service.page(null)).getMessage());
        assertEquals("缺少公司ID", assertThrows(ServiceException.class,
                () -> service.page(new CanteenMenuQuery())).getMessage());
        assertEquals("缺少公司ID", assertThrows(ServiceException.class,
                () -> service.detail(null, 20L)).getMessage());
        assertEquals("菜单ID不能为空", assertThrows(ServiceException.class,
                () -> service.detail(1L, null)).getMessage());
        assertEquals("菜单不存在或无权访问", assertThrows(ServiceException.class,
                () -> service.detail(1L, 20L)).getMessage());
    }
}
