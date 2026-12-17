package com.bory.gad.canteen.base;

import com.bory.common.exception.ServiceException;
import com.bory.gad.canteen.base.constants.CanteenBaseConstants;
import com.bory.gad.canteen.base.domain.Canteen;
import com.bory.gad.canteen.base.dto.CanteenQuery;
import com.bory.gad.canteen.base.dto.CanteenStatusRequest;
import com.bory.gad.canteen.base.dto.CanteenUpsertRequest;
import com.bory.gad.canteen.base.mapper.CanteenMapper;
import com.bory.gad.canteen.base.service.impl.CanteenServiceImpl;
import com.bory.gad.canteen.base.service.impl.CanteenTxService;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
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

/** 餐厅档案守卫：编码不可改、新建仅 DRAFT/ACTIVE、状态矩阵流转、CLOSED 禁改与变更快照。 */
class CanteenGuardTest extends CanteenBaseGuardTestBase {

    private CanteenTxService txService;

    private CanteenMapper canteenMapper;

    private IdempotencyGuard idempotencyGuard;

    private CompanyScopeResolver companyScopeResolver;

    private CanteenServiceImpl service;

    @BeforeEach
    void setUp() {
        txService = mock(CanteenTxService.class);
        canteenMapper = mock(CanteenMapper.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        companyScopeResolver = mock(CompanyScopeResolver.class);
        service = new CanteenServiceImpl(txService, canteenMapper, idempotencyGuard, companyScopeResolver);
        when(idempotencyGuard.requireKey("k")).thenReturn("k");
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);
    }

    private CanteenUpsertRequest createRequest() {
        CanteenUpsertRequest request = new CanteenUpsertRequest();
        request.setCompanyId(1L);
        request.setCanteenCode(" C-01 ");
        request.setCanteenName(" 一食堂 ");
        request.setLocationId(100L);
        request.setAddressSnapshot(" 园区东侧 ");
        request.setContactPerson("张三");
        request.setContactMobile("13800000000");
        request.setCapacity(200);
        request.setOpeningDate(LocalDate.of(2026, 1, 1));
        request.setClosingDate(LocalDate.of(2026, 12, 31));
        return request;
    }

    private Canteen canteen(long id, long companyId, String status) {
        Canteen canteen = new Canteen();
        canteen.setId(id);
        canteen.setCompanyId(companyId);
        canteen.setCanteenCode("C-01");
        canteen.setCanteenName("一食堂");
        canteen.setLocationId(100L);
        canteen.setAddressSnapshot("园区东侧");
        canteen.setCapacity(200);
        canteen.setServiceMode(CanteenBaseConstants.SERVICE_MODE_DINE_IN);
        canteen.setOpeningDate(LocalDate.of(2026, 1, 1));
        canteen.setClosingDate(LocalDate.of(2026, 12, 31));
        canteen.setStatus(status);
        return canteen;
    }

    private CanteenStatusRequest statusRequest(String targetStatus) {
        CanteenStatusRequest request = new CanteenStatusRequest();
        request.setTargetStatus(targetStatus);
        return request;
    }

    @Test
    void create_normalizesFieldsDefaultsActiveCreatedByAndPassesSnapshot() {
        when(txService.create(any(Canteen.class), anyString(), anyString(), eq(operator), eq("k"),
                anyString())).thenReturn(21L);

        String result = service.create(createRequest(), "k");

        assertEquals("21", result);
        verify(companyScopeResolver).assertWritable(2L, 1L);
        ArgumentCaptor<Canteen> captor = ArgumentCaptor.forClass(Canteen.class);
        ArgumentCaptor<String> jsonCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> reasonCaptor = ArgumentCaptor.forClass(String.class);
        verify(txService).create(captor.capture(), jsonCaptor.capture(), reasonCaptor.capture(),
                eq(operator), eq("k"), anyString());
        Canteen saved = captor.getValue();
        assertEquals(1L, saved.getCompanyId());
        assertEquals("C-01", saved.getCanteenCode());
        assertEquals("一食堂", saved.getCanteenName());
        assertEquals(100L, saved.getLocationId());
        assertEquals(200, saved.getCapacity());
        assertEquals(CanteenBaseConstants.SERVICE_MODE_DINE_IN, saved.getServiceMode());
        assertEquals(CanteenBaseConstants.CANTEEN_STATUS_ACTIVE, saved.getStatus());
        assertEquals(2L, saved.getCreatedBy());
        assertEquals(CanteenBaseConstants.DEFAULT_CREATE_REASON, reasonCaptor.getValue());
        String json = jsonCaptor.getValue();
        assertTrue(json.contains("\"canteenCode\":\"C-01\""));
        assertTrue(json.contains("\"status\":\"ACTIVE\""));
        assertTrue(json.contains("\"serviceMode\":\"DINE_IN\""));
    }

    @Test
    void create_allowsDraftInitialStatusAndExplicitChangeReason() {
        CanteenUpsertRequest request = createRequest();
        request.setStatus("draft");
        request.setChangeReason(" 初始化 ");
        when(txService.create(any(Canteen.class), anyString(), anyString(), eq(operator), eq("k"),
                anyString())).thenReturn(22L);

        assertEquals("22", service.create(request, "k"));

        ArgumentCaptor<Canteen> captor = ArgumentCaptor.forClass(Canteen.class);
        ArgumentCaptor<String> reasonCaptor = ArgumentCaptor.forClass(String.class);
        verify(txService).create(captor.capture(), anyString(), reasonCaptor.capture(), eq(operator),
                eq("k"), anyString());
        assertEquals(CanteenBaseConstants.CANTEEN_STATUS_DRAFT, captor.getValue().getStatus());
        assertEquals("初始化", reasonCaptor.getValue());
    }

    @Test
    void create_replaysExistingIdempotentResultWithoutInsert() {
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(99L);

        assertEquals("99", service.create(createRequest(), "k"));

        verify(canteenMapper, never()).selectCount(any());
        verify(txService, never()).create(any(), anyString(), anyString(), any(), anyString(), anyString());
    }

    @Test
    void create_rejectsMissingFieldsInvalidEnumsAndBadDates() {
        assertEquals("请求体不能为空", assertThrows(ServiceException.class,
                () -> service.create(null, "k")).getMessage());

        CanteenUpsertRequest noCompany = createRequest();
        noCompany.setCompanyId(null);
        assertEquals("缺少公司ID", assertThrows(ServiceException.class,
                () -> service.create(noCompany, "k")).getMessage());

        CanteenUpsertRequest blankCode = createRequest();
        blankCode.setCanteenCode(" ");
        assertEquals("餐厅编码不能为空", assertThrows(ServiceException.class,
                () -> service.create(blankCode, "k")).getMessage());

        CanteenUpsertRequest blankName = createRequest();
        blankName.setCanteenName(" ");
        assertEquals("餐厅名称不能为空", assertThrows(ServiceException.class,
                () -> service.create(blankName, "k")).getMessage());

        CanteenUpsertRequest missingLocation = createRequest();
        missingLocation.setLocationId(null);
        assertEquals("位置ID不能为空", assertThrows(ServiceException.class,
                () -> service.create(missingLocation, "k")).getMessage());

        CanteenUpsertRequest zeroCapacity = createRequest();
        zeroCapacity.setCapacity(0);
        assertEquals("最大就餐容量必须大于 0", assertThrows(ServiceException.class,
                () -> service.create(zeroCapacity, "k")).getMessage());

        CanteenUpsertRequest badMode = createRequest();
        badMode.setServiceMode("SELF");
        assertEquals("服务方式不正确：SELF", assertThrows(ServiceException.class,
                () -> service.create(badMode, "k")).getMessage());

        CanteenUpsertRequest badDates = createRequest();
        badDates.setClosingDate(LocalDate.of(2025, 12, 31));
        assertEquals("关闭日期不能早于启用日期", assertThrows(ServiceException.class,
                () -> service.create(badDates, "k")).getMessage());

        CanteenUpsertRequest closedCreate = createRequest();
        closedCreate.setStatus("CLOSED");
        assertEquals("新建餐厅状态仅支持 DRAFT 或 ACTIVE", assertThrows(ServiceException.class,
                () -> service.create(closedCreate, "k")).getMessage());

        CanteenUpsertRequest badStatus = createRequest();
        badStatus.setStatus("UNKNOWN");
        assertEquals("餐厅状态不正确：UNKNOWN", assertThrows(ServiceException.class,
                () -> service.create(badStatus, "k")).getMessage());
    }

    @Test
    void create_rejectsDuplicateCode() {
        when(canteenMapper.selectCount(any())).thenReturn(1L);

        assertEquals("餐厅编码已存在", assertThrows(ServiceException.class,
                () -> service.create(createRequest(), "k")).getMessage());
        verify(txService, never()).create(any(), anyString(), anyString(), any(), anyString(), anyString());
    }

    @Test
    void update_rejectsClosedRecordCodeChangeStatusChangeAndLocationChange() {
        Canteen current = canteen(10L, 1L, CanteenBaseConstants.CANTEEN_STATUS_CLOSED);
        when(canteenMapper.selectById(10L)).thenReturn(current);
        CanteenUpsertRequest request = createRequest();
        request.setId(10L);
        assertEquals("已关闭餐厅不允许修改", assertThrows(ServiceException.class,
                () -> service.update(request, "k")).getMessage());

        current.setStatus(CanteenBaseConstants.CANTEEN_STATUS_ACTIVE);
        CanteenUpsertRequest codeChange = createRequest();
        codeChange.setId(10L);
        codeChange.setCanteenCode("C-02");
        assertEquals("餐厅编码不允许修改", assertThrows(ServiceException.class,
                () -> service.update(codeChange, "k")).getMessage());

        CanteenUpsertRequest statusChange = createRequest();
        statusChange.setId(10L);
        statusChange.setStatus("SUSPENDED");
        assertEquals("餐厅状态请通过状态变更接口维护", assertThrows(ServiceException.class,
                () -> service.update(statusChange, "k")).getMessage());

        CanteenUpsertRequest locationChange = createRequest();
        locationChange.setId(10L);
        locationChange.setLocationId(101L);
        assertEquals("非草稿餐厅不允许变更地点或服务方式", assertThrows(ServiceException.class,
                () -> service.update(locationChange, "k")).getMessage());

        CanteenUpsertRequest modeChange = createRequest();
        modeChange.setId(10L);
        modeChange.setServiceMode("BOTH");
        assertEquals("非草稿餐厅不允许变更地点或服务方式", assertThrows(ServiceException.class,
                () -> service.update(modeChange, "k")).getMessage());
        verify(txService, never()).update(any(), any(), anyString(), anyString(), anyString(), any(),
                anyString(), anyString());
    }

    @Test
    void update_allowsDraftLocationChangeAndPassesSnapshots() {
        Canteen current = canteen(10L, 1L, CanteenBaseConstants.CANTEEN_STATUS_DRAFT);
        when(canteenMapper.selectById(10L)).thenReturn(current);
        CanteenUpsertRequest request = createRequest();
        request.setId(10L);
        request.setLocationId(101L);
        request.setCanteenName("一食堂（新）");

        service.update(request, "k");

        ArgumentCaptor<Canteen> currentCaptor = ArgumentCaptor.forClass(Canteen.class);
        ArgumentCaptor<Canteen> patchCaptor = ArgumentCaptor.forClass(Canteen.class);
        ArgumentCaptor<String> beforeCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> afterCaptor = ArgumentCaptor.forClass(String.class);
        verify(txService).update(currentCaptor.capture(), patchCaptor.capture(), beforeCaptor.capture(),
                afterCaptor.capture(), eq(CanteenBaseConstants.DEFAULT_UPDATE_REASON), eq(operator), eq("k"),
                anyString());
        assertEquals(100L, currentCaptor.getValue().getLocationId());
        assertEquals(101L, patchCaptor.getValue().getLocationId());
        assertEquals("一食堂（新）", patchCaptor.getValue().getCanteenName());
        assertTrue(beforeCaptor.getValue().contains("\"locationId\":100"));
        assertTrue(afterCaptor.getValue().contains("\"locationId\":101"));
    }

    @Test
    void update_replaysIdempotentResultBeforeLoadingRecord() {
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(5L);
        CanteenUpsertRequest request = createRequest();
        request.setId(10L);

        service.update(request, "k");

        verify(canteenMapper, never()).selectById(any());
        verify(txService, never()).update(any(), any(), anyString(), anyString(), anyString(), any(),
                anyString(), anyString());
    }

    @Test
    void update_rejectsUnknownRecordAndMissingId() {
        CanteenUpsertRequest request = createRequest();
        request.setId(10L);
        assertEquals("餐厅不存在或无权访问", assertThrows(ServiceException.class,
                () -> service.update(request, "k")).getMessage());

        request.setId(null);
        assertEquals("餐厅ID不能为空", assertThrows(ServiceException.class,
                () -> service.update(request, "k")).getMessage());
    }

    @Test
    void changeStatus_appliesTransitionMatrixAndSnapshots() {
        Canteen current = canteen(10L, 1L, CanteenBaseConstants.CANTEEN_STATUS_ACTIVE);
        when(canteenMapper.selectById(10L)).thenReturn(current);

        service.changeStatus(1L, 10L, statusRequest("suspended"), "k");

        ArgumentCaptor<String> beforeCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> afterCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> reasonCaptor = ArgumentCaptor.forClass(String.class);
        verify(txService).transition(eq(current), eq(CanteenBaseConstants.CANTEEN_STATUS_SUSPENDED),
                beforeCaptor.capture(), afterCaptor.capture(), reasonCaptor.capture(), eq(operator), eq("k"),
                anyString());
        assertTrue(beforeCaptor.getValue().contains("\"status\":\"ACTIVE\""));
        assertTrue(afterCaptor.getValue().contains("\"status\":\"SUSPENDED\""));
        assertEquals(CanteenBaseConstants.DEFAULT_STATUS_REASON, reasonCaptor.getValue());
    }

    @Test
    void changeStatus_rejectsSameInvalidAndMissingTargetStatus() {
        Canteen current = canteen(10L, 1L, CanteenBaseConstants.CANTEEN_STATUS_ACTIVE);
        when(canteenMapper.selectById(10L)).thenReturn(current);

        CanteenStatusRequest same = statusRequest("ACTIVE");
        assertEquals("餐厅状态不能从 ACTIVE 变更为 ACTIVE", assertThrows(ServiceException.class,
                () -> service.changeStatus(1L, 10L, same, "k")).getMessage());

        CanteenStatusRequest badTarget = statusRequest("BAD");
        assertEquals("目标状态不正确：BAD", assertThrows(ServiceException.class,
                () -> service.changeStatus(1L, 10L, badTarget, "k")).getMessage());

        CanteenStatusRequest missingTarget = statusRequest(null);
        assertEquals("目标状态不能为空", assertThrows(ServiceException.class,
                () -> service.changeStatus(1L, 10L, missingTarget, "k")).getMessage());

        assertEquals("请求体不能为空", assertThrows(ServiceException.class,
                () -> service.changeStatus(1L, 10L, null, "k")).getMessage());

        current.setStatus(CanteenBaseConstants.CANTEEN_STATUS_CLOSED);
        CanteenStatusRequest reopen = statusRequest("ACTIVE");
        assertEquals("餐厅状态不允许从 CLOSED 变更为 ACTIVE", assertThrows(ServiceException.class,
                () -> service.changeStatus(1L, 10L, reopen, "k")).getMessage());

        CanteenStatusRequest suspendedToDraft = statusRequest("DRAFT");
        current.setStatus(CanteenBaseConstants.CANTEEN_STATUS_SUSPENDED);
        assertEquals("餐厅状态不允许从 SUSPENDED 变更为 DRAFT", assertThrows(ServiceException.class,
                () -> service.changeStatus(1L, 10L, suspendedToDraft, "k")).getMessage());
    }

    @Test
    void changeStatus_usesStatusAliasAndReasonAlias() {
        Canteen current = canteen(10L, 1L, CanteenBaseConstants.CANTEEN_STATUS_SUSPENDED);
        when(canteenMapper.selectById(10L)).thenReturn(current);
        CanteenStatusRequest request = new CanteenStatusRequest();
        request.setStatus("active");
        request.setReason(" 恢复营业 ");

        service.changeStatus(1L, 10L, request, "k");

        verify(txService).transition(eq(current), eq(CanteenBaseConstants.CANTEEN_STATUS_ACTIVE),
                anyString(), anyString(), eq("恢复营业"), eq(operator), eq("k"), anyString());
    }

    @Test
    void page_rejectsNullQueryAndMissingCompany() {
        assertEquals("查询条件不能为空", assertThrows(ServiceException.class,
                () -> service.page(null)).getMessage());
        assertEquals("缺少公司ID", assertThrows(ServiceException.class,
                () -> service.page(new CanteenQuery())).getMessage());
    }

    @Test
    void detail_rejectsMissingCompanyIdRecordAndMissingId() {
        assertEquals("缺少公司ID", assertThrows(ServiceException.class,
                () -> service.detail(null, 10L)).getMessage());
        assertEquals("餐厅ID不能为空", assertThrows(ServiceException.class,
                () -> service.detail(1L, null)).getMessage());
        assertEquals("餐厅不存在或无权访问", assertThrows(ServiceException.class,
                () -> service.detail(1L, 10L)).getMessage());
        Canteen otherCompany = canteen(10L, 2L, CanteenBaseConstants.CANTEEN_STATUS_ACTIVE);
        when(canteenMapper.selectById(10L)).thenReturn(otherCompany);
        assertEquals("餐厅不存在或无权访问", assertThrows(ServiceException.class,
                () -> service.detail(1L, 10L)).getMessage());
    }

    @Test
    void detail_mapsEntityToVoWithFormattedFields() {
        Canteen current = canteen(10L, 1L, CanteenBaseConstants.CANTEEN_STATUS_ACTIVE);
        when(canteenMapper.selectById(10L)).thenReturn(current);

        var vo = service.detail(1L, 10L);

        assertEquals("10", vo.getId());
        assertEquals("1", vo.getCompanyId());
        assertEquals("C-01", vo.getCanteenCode());
        assertEquals("2026-01-01", vo.getOpeningDate());
        assertNotNull(vo.getStatus());
    }
}
