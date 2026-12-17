package com.bory.gad.canteen.base;

import com.bory.common.exception.ServiceException;
import com.bory.gad.canteen.base.constants.CanteenBaseConstants;
import com.bory.gad.canteen.base.domain.Canteen;
import com.bory.gad.canteen.base.domain.CanteenArea;
import com.bory.gad.canteen.base.dto.CanteenAreaQuery;
import com.bory.gad.canteen.base.dto.CanteenAreaUpsertRequest;
import com.bory.gad.canteen.base.dto.CanteenStatusRequest;
import com.bory.gad.canteen.base.mapper.CanteenAreaMapper;
import com.bory.gad.canteen.base.mapper.CanteenMapper;
import com.bory.gad.canteen.base.service.impl.CanteenAreaServiceImpl;
import com.bory.gad.canteen.base.service.impl.CanteenAreaTxService;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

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

/** 餐厅区域守卫：所属餐厅不可改、座位容量不超餐厅上限、关闭餐厅禁维护、状态仅 ACTIVE/INACTIVE。 */
class CanteenAreaGuardTest extends CanteenBaseGuardTestBase {

    private CanteenAreaTxService txService;

    private CanteenAreaMapper areaMapper;

    private CanteenMapper canteenMapper;

    private IdempotencyGuard idempotencyGuard;

    private CompanyScopeResolver companyScopeResolver;

    private CanteenAreaServiceImpl service;

    @BeforeEach
    void setUp() {
        txService = mock(CanteenAreaTxService.class);
        areaMapper = mock(CanteenAreaMapper.class);
        canteenMapper = mock(CanteenMapper.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        companyScopeResolver = mock(CompanyScopeResolver.class);
        service = new CanteenAreaServiceImpl(txService, areaMapper, canteenMapper, idempotencyGuard,
                companyScopeResolver);
        when(idempotencyGuard.requireKey("k")).thenReturn("k");
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);
    }

    private Canteen canteen(long id, long companyId, String status, Integer capacity) {
        Canteen canteen = new Canteen();
        canteen.setId(id);
        canteen.setCompanyId(companyId);
        canteen.setCanteenCode("C-01");
        canteen.setCanteenName("一食堂");
        canteen.setCapacity(capacity);
        canteen.setStatus(status);
        return canteen;
    }

    private CanteenArea area(long id, long companyId, long canteenId, String status) {
        CanteenArea area = new CanteenArea();
        area.setId(id);
        area.setCompanyId(companyId);
        area.setCanteenId(canteenId);
        area.setAreaCode("A-01");
        area.setAreaName("就餐区");
        area.setAreaType(CanteenBaseConstants.AREA_TYPE_DINING);
        area.setSeatingCapacity(50);
        area.setStatus(status);
        return area;
    }

    private CanteenAreaUpsertRequest createRequest() {
        CanteenAreaUpsertRequest request = new CanteenAreaUpsertRequest();
        request.setCompanyId(1L);
        request.setCanteenId(10L);
        request.setAreaCode(" A-01 ");
        request.setAreaName(" 就餐区 ");
        request.setLocationId(100L);
        request.setSeatingCapacity(50);
        return request;
    }

    private CanteenStatusRequest statusRequest(String targetStatus) {
        CanteenStatusRequest request = new CanteenStatusRequest();
        request.setTargetStatus(targetStatus);
        return request;
    }

    @Test
    void create_normalizesDefaultsChecksCapacityAndPassesSnapshot() {
        when(canteenMapper.selectById(10L)).thenReturn(
                canteen(10L, 1L, CanteenBaseConstants.CANTEEN_STATUS_ACTIVE, 200));
        when(txService.create(any(CanteenArea.class), anyString(), anyString(), eq(operator), eq("k"),
                anyString())).thenReturn(31L);

        assertEquals("31", service.create(createRequest(), "k"));

        verify(companyScopeResolver).assertWritable(2L, 1L);
        ArgumentCaptor<CanteenArea> captor = ArgumentCaptor.forClass(CanteenArea.class);
        ArgumentCaptor<String> jsonCaptor = ArgumentCaptor.forClass(String.class);
        verify(txService).create(captor.capture(), jsonCaptor.capture(), anyString(), eq(operator), eq("k"),
                anyString());
        CanteenArea saved = captor.getValue();
        assertEquals(1L, saved.getCompanyId());
        assertEquals(10L, saved.getCanteenId());
        assertEquals("A-01", saved.getAreaCode());
        assertEquals("就餐区", saved.getAreaName());
        assertEquals(CanteenBaseConstants.AREA_TYPE_DINING, saved.getAreaType());
        assertEquals(50, saved.getSeatingCapacity());
        assertEquals(CanteenBaseConstants.STATUS_ACTIVE, saved.getStatus());
        assertTrue(jsonCaptor.getValue().contains("\"areaCode\":\"A-01\""));
        assertTrue(jsonCaptor.getValue().contains("\"status\":\"ACTIVE\""));
    }

    @Test
    void create_rejectsMissingCanteenClosedCanteenBlankCodeNegativeAndOverCapacity() {
        CanteenAreaUpsertRequest noCanteen = createRequest();
        noCanteen.setCanteenId(null);
        assertEquals("餐厅ID不能为空", assertThrows(ServiceException.class,
                () -> service.create(noCanteen, "k")).getMessage());

        assertEquals("餐厅不存在或无权访问", assertThrows(ServiceException.class,
                () -> service.create(createRequest(), "k")).getMessage());

        when(canteenMapper.selectById(10L)).thenReturn(
                canteen(10L, 1L, CanteenBaseConstants.CANTEEN_STATUS_CLOSED, 200));
        assertEquals("已关闭餐厅不允许维护区域", assertThrows(ServiceException.class,
                () -> service.create(createRequest(), "k")).getMessage());

        when(canteenMapper.selectById(10L)).thenReturn(
                canteen(10L, 1L, CanteenBaseConstants.CANTEEN_STATUS_ACTIVE, 200));
        CanteenAreaUpsertRequest blankCode = createRequest();
        blankCode.setAreaCode(" ");
        assertEquals("区域编码不能为空", assertThrows(ServiceException.class,
                () -> service.create(blankCode, "k")).getMessage());

        CanteenAreaUpsertRequest blankName = createRequest();
        blankName.setAreaName("");
        assertEquals("区域名称不能为空", assertThrows(ServiceException.class,
                () -> service.create(blankName, "k")).getMessage());

        CanteenAreaUpsertRequest badType = createRequest();
        badType.setAreaType("VIP");
        assertEquals("区域类型不正确：VIP", assertThrows(ServiceException.class,
                () -> service.create(badType, "k")).getMessage());

        CanteenAreaUpsertRequest negative = createRequest();
        negative.setSeatingCapacity(-1);
        assertEquals("座位容量不能为负数", assertThrows(ServiceException.class,
                () -> service.create(negative, "k")).getMessage());

        CanteenAreaUpsertRequest tooLarge = createRequest();
        tooLarge.setSeatingCapacity(201);
        assertEquals("座位容量不能超过餐厅最大就餐容量", assertThrows(ServiceException.class,
                () -> service.create(tooLarge, "k")).getMessage());

        verify(txService, never()).create(any(), anyString(), anyString(), any(), anyString(), anyString());
    }

    @Test
    void create_rejectsDuplicateCodeAndReplaysIdempotentResult() {
        when(canteenMapper.selectById(10L)).thenReturn(
                canteen(10L, 1L, CanteenBaseConstants.CANTEEN_STATUS_ACTIVE, 200));
        when(areaMapper.selectCount(any())).thenReturn(1L);
        assertEquals("区域编码已存在", assertThrows(ServiceException.class,
                () -> service.create(createRequest(), "k")).getMessage());

        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(44L);
        assertEquals("44", service.create(createRequest(), "k"));
        verify(txService, never()).create(any(), anyString(), anyString(), any(), anyString(), anyString());
    }

    @Test
    void update_rejectsCanteenChangeClosedCanteenCodeChangeStatusChangeAndOverCapacity() {
        CanteenArea current = area(20L, 1L, 10L, CanteenBaseConstants.STATUS_ACTIVE);
        when(areaMapper.selectById(20L)).thenReturn(current);
        when(canteenMapper.selectById(10L)).thenReturn(
                canteen(10L, 1L, CanteenBaseConstants.CANTEEN_STATUS_ACTIVE, 200));

        CanteenAreaUpsertRequest moveCanteen = createRequest();
        moveCanteen.setId(20L);
        moveCanteen.setCanteenId(11L);
        assertEquals("区域所属餐厅不允许修改", assertThrows(ServiceException.class,
                () -> service.update(moveCanteen, "k")).getMessage());

        when(canteenMapper.selectById(10L)).thenReturn(
                canteen(10L, 1L, CanteenBaseConstants.CANTEEN_STATUS_CLOSED, 200));
        CanteenAreaUpsertRequest closedCanteen = createRequest();
        closedCanteen.setId(20L);
        assertEquals("已关闭餐厅不允许维护区域", assertThrows(ServiceException.class,
                () -> service.update(closedCanteen, "k")).getMessage());

        when(canteenMapper.selectById(10L)).thenReturn(
                canteen(10L, 1L, CanteenBaseConstants.CANTEEN_STATUS_ACTIVE, 200));
        CanteenAreaUpsertRequest codeChange = createRequest();
        codeChange.setId(20L);
        codeChange.setAreaCode("A-02");
        assertEquals("区域编码不允许修改", assertThrows(ServiceException.class,
                () -> service.update(codeChange, "k")).getMessage());

        CanteenAreaUpsertRequest statusChange = createRequest();
        statusChange.setId(20L);
        statusChange.setStatus("INACTIVE");
        assertEquals("区域状态请通过状态变更接口维护", assertThrows(ServiceException.class,
                () -> service.update(statusChange, "k")).getMessage());

        CanteenAreaUpsertRequest tooLarge = createRequest();
        tooLarge.setId(20L);
        tooLarge.setSeatingCapacity(300);
        assertEquals("座位容量不能超过餐厅最大就餐容量", assertThrows(ServiceException.class,
                () -> service.update(tooLarge, "k")).getMessage());
        verify(txService, never()).update(any(), any(), anyString(), anyString(), anyString(), any(),
                anyString(), anyString());
    }

    @Test
    void update_passesPatchedAreaAndSnapshotsToTx() {
        CanteenArea current = area(20L, 1L, 10L, CanteenBaseConstants.STATUS_ACTIVE);
        when(areaMapper.selectById(20L)).thenReturn(current);
        when(canteenMapper.selectById(10L)).thenReturn(
                canteen(10L, 1L, CanteenBaseConstants.CANTEEN_STATUS_ACTIVE, 200));
        CanteenAreaUpsertRequest request = createRequest();
        request.setId(20L);
        request.setAreaName("新就餐区");
        request.setSeatingCapacity(60);

        service.update(request, "k");

        ArgumentCaptor<CanteenArea> currentCaptor = ArgumentCaptor.forClass(CanteenArea.class);
        ArgumentCaptor<CanteenArea> patchCaptor = ArgumentCaptor.forClass(CanteenArea.class);
        ArgumentCaptor<String> beforeCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> afterCaptor = ArgumentCaptor.forClass(String.class);
        verify(txService).update(currentCaptor.capture(), patchCaptor.capture(), beforeCaptor.capture(),
                afterCaptor.capture(), eq(CanteenBaseConstants.DEFAULT_UPDATE_REASON), eq(operator), eq("k"),
                anyString());
        assertEquals("就餐区", currentCaptor.getValue().getAreaName());
        assertEquals("新就餐区", patchCaptor.getValue().getAreaName());
        assertEquals(60, patchCaptor.getValue().getSeatingCapacity());
        assertTrue(beforeCaptor.getValue().contains("\"areaName\":\"就餐区\""));
        assertTrue(afterCaptor.getValue().contains("\"areaName\":\"新就餐区\""));
    }

    @Test
    void changeStatus_appliesActiveInactiveMatrixAndReasonAlias() {
        CanteenArea current = area(20L, 1L, 10L, CanteenBaseConstants.STATUS_ACTIVE);
        when(areaMapper.selectById(20L)).thenReturn(current);
        CanteenStatusRequest request = new CanteenStatusRequest();
        request.setStatus("inactive");
        request.setReason("停用装修");

        service.changeStatus(1L, 20L, request, "k");

        ArgumentCaptor<String> beforeCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> afterCaptor = ArgumentCaptor.forClass(String.class);
        verify(txService).transition(eq(current), eq(CanteenBaseConstants.STATUS_INACTIVE),
                beforeCaptor.capture(), afterCaptor.capture(), eq("停用装修"), eq(operator), eq("k"),
                anyString());
        assertTrue(beforeCaptor.getValue().contains("\"status\":\"ACTIVE\""));
        assertTrue(afterCaptor.getValue().contains("\"status\":\"INACTIVE\""));
    }

    @Test
    void changeStatus_rejectsSameInvalidMissingAndClosedOrigin() {
        CanteenArea current = area(20L, 1L, 10L, CanteenBaseConstants.STATUS_ACTIVE);
        when(areaMapper.selectById(20L)).thenReturn(current);

        assertEquals("区域状态不能从 ACTIVE 变更为 ACTIVE", assertThrows(ServiceException.class,
                () -> service.changeStatus(1L, 20L, statusRequest("ACTIVE"), "k")).getMessage());
        assertEquals("目标状态不正确：BAD", assertThrows(ServiceException.class,
                () -> service.changeStatus(1L, 20L, statusRequest("BAD"), "k")).getMessage());
        assertEquals("目标状态不能为空", assertThrows(ServiceException.class,
                () -> service.changeStatus(1L, 20L, statusRequest(null), "k")).getMessage());
        assertEquals("请求体不能为空", assertThrows(ServiceException.class,
                () -> service.changeStatus(1L, 20L, null, "k")).getMessage());

        current.setStatus("CLOSED");
        assertEquals("区域状态不允许从 CLOSED 变更为 ACTIVE", assertThrows(ServiceException.class,
                () -> service.changeStatus(1L, 20L, statusRequest("ACTIVE"), "k")).getMessage());
    }

    @Test
    void pageAndDetailGuardsEnforceCompanyScope() {
        assertEquals("查询条件不能为空", assertThrows(ServiceException.class,
                () -> service.page(null)).getMessage());
        assertEquals("缺少公司ID", assertThrows(ServiceException.class,
                () -> service.page(new CanteenAreaQuery())).getMessage());
        assertEquals("缺少公司ID", assertThrows(ServiceException.class,
                () -> service.detail(null, 20L)).getMessage());
        assertEquals("区域ID不能为空", assertThrows(ServiceException.class,
                () -> service.detail(1L, null)).getMessage());
        assertEquals("区域不存在或无权访问", assertThrows(ServiceException.class,
                () -> service.detail(1L, 20L)).getMessage());
    }
}
