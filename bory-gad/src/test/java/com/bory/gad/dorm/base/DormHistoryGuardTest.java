package com.bory.gad.dorm.base;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.dorm.base.constants.DormBaseConstants;
import com.bory.gad.dorm.base.domain.DormBusinessHistory;
import com.bory.gad.dorm.base.domain.DormMasterHistory;
import com.bory.gad.dorm.base.dto.DormBusinessHistoryQuery;
import com.bory.gad.dorm.base.dto.DormMasterHistoryQuery;
import com.bory.gad.dorm.base.mapper.DormBusinessHistoryMapper;
import com.bory.gad.dorm.base.mapper.DormMasterHistoryMapper;
import com.bory.gad.dorm.base.service.impl.DormBusinessHistoryServiceImpl;
import com.bory.gad.dorm.base.service.impl.DormBusinessHistoryTxService;
import com.bory.gad.dorm.base.service.impl.DormMasterHistoryServiceImpl;
import com.bory.gad.dorm.base.service.impl.DormMasterHistoryTxService;
import com.bory.gad.dorm.base.vo.DormBusinessHistoryVO;
import com.bory.gad.dorm.base.vo.DormMasterHistoryVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** 公共历史服务守卫：档案/业务历史只追加、类型与 JSON 快照校验、操作人必填、列表与详情公司隔离。 */
class DormHistoryGuardTest extends DormBaseGuardTestBase {

    private DormMasterHistoryTxService masterTxService;

    private DormMasterHistoryMapper masterMapper;

    private DormBusinessHistoryTxService businessTxService;

    private DormBusinessHistoryMapper businessMapper;

    private DormMasterHistoryServiceImpl masterService;

    private DormBusinessHistoryServiceImpl businessService;

    @BeforeEach
    void setUp() {
        masterTxService = mock(DormMasterHistoryTxService.class);
        masterMapper = mock(DormMasterHistoryMapper.class);
        businessTxService = mock(DormBusinessHistoryTxService.class);
        businessMapper = mock(DormBusinessHistoryMapper.class);
        masterService = new DormMasterHistoryServiceImpl(masterTxService, masterMapper);
        businessService = new DormBusinessHistoryServiceImpl(businessTxService, businessMapper);
    }

    private DormMasterHistory masterHistory(long id) {
        DormMasterHistory history = new DormMasterHistory();
        history.setId(id);
        history.setCompanyId(1L);
        history.setObjectType(DormBaseConstants.OBJECT_ROOM);
        history.setObjectId(10L);
        history.setChangeType(DormBaseConstants.CHANGE_UPDATE);
        history.setBeforeSnapshot("{\"capacity\":4}");
        history.setAfterSnapshot("{\"capacity\":5}");
        history.setChangeReason("扩容");
        history.setOperatorId(2L);
        history.setOperatedAt(LocalDateTime.of(2026, 2, 1, 10, 0, 0));
        history.setCreatedAt(LocalDateTime.of(2026, 2, 1, 10, 0, 0));
        return history;
    }

    private DormBusinessHistory businessHistory(long id) {
        DormBusinessHistory history = new DormBusinessHistory();
        history.setId(id);
        history.setCompanyId(1L);
        history.setBusinessType(DormBaseConstants.BUSINESS_CHECKOUT);
        history.setBusinessId(200L);
        history.setChangeType(DormBaseConstants.BIZ_CHANGE_COMPLETE);
        history.setBeforeSnapshot("{\"status\":\"PENDING\"}");
        history.setAfterSnapshot("{\"status\":\"DONE\"}");
        history.setChangeReason("退宿完成");
        history.setOperatorId(2L);
        history.setOperatedAt(LocalDateTime.of(2026, 2, 2, 11, 30, 0));
        history.setCreatedAt(LocalDateTime.of(2026, 2, 2, 11, 30, 0));
        return history;
    }

    @Test
    void masterRecord_normalizesAndCreatesHistory() {
        masterService.record(1L, "building", 10L, "create", null, "  { \"a\": 1 }  ", " 初始化 ", 2L);

        ArgumentCaptor<DormMasterHistory> captor = ArgumentCaptor.forClass(DormMasterHistory.class);
        verify(masterTxService).createHistory(captor.capture());
        DormMasterHistory saved = captor.getValue();
        assertEquals(1L, saved.getCompanyId());
        assertEquals(DormBaseConstants.OBJECT_BUILDING, saved.getObjectType());
        assertEquals(10L, saved.getObjectId());
        assertEquals(DormBaseConstants.CHANGE_CREATE, saved.getChangeType());
        assertNull(saved.getBeforeSnapshot());
        assertEquals("{ \"a\": 1 }", saved.getAfterSnapshot());
        assertEquals("初始化", saved.getChangeReason());
        assertEquals(2L, saved.getOperatorId());
    }

    @Test
    void masterRecord_acceptsMovedAndClosedChangeTypesWithBeforeSnapshot() {
        masterService.record(1L, "bed", 30L, "move", "{\"roomId\":1}", "{\"roomId\":2}", null, 2L);
        masterService.record(1L, "facility", 40L, "close", "{\"s\":1}", "{\"s\":2}", "报废", 2L);
        ArgumentCaptor<DormMasterHistory> captor = ArgumentCaptor.forClass(DormMasterHistory.class);
        verify(masterTxService, org.mockito.Mockito.times(2)).createHistory(captor.capture());
        assertEquals(DormBaseConstants.OBJECT_BED, captor.getAllValues().get(0).getObjectType());
        assertEquals(DormBaseConstants.CHANGE_MOVE, captor.getAllValues().get(0).getChangeType());
        assertEquals("{\"roomId\":1}", captor.getAllValues().get(0).getBeforeSnapshot());
        assertNull(captor.getAllValues().get(0).getChangeReason());
        assertEquals(DormBaseConstants.OBJECT_FACILITY, captor.getAllValues().get(1).getObjectType());
        assertEquals(DormBaseConstants.CHANGE_CLOSE, captor.getAllValues().get(1).getChangeType());
        assertEquals("报废", captor.getAllValues().get(1).getChangeReason());
    }

    @Test
    void masterRecord_rejectsInvalidArguments() {
        String after = "{\"a\":1}";
        assertEquals("缺少公司ID", assertThrows(ServiceException.class,
                () -> masterService.record(null, "ROOM", 1L, "CREATE", null, after, null, 2L)).getMessage());
        assertEquals("对象类型不能为空", assertThrows(ServiceException.class,
                () -> masterService.record(1L, " ", 1L, "CREATE", null, after, null, 2L)).getMessage());
        assertEquals("对象类型不正确，仅支持 BUILDING/FLOOR/ROOM/BED/FACILITY",
                assertThrows(ServiceException.class,
                        () -> masterService.record(1L, "TYPE", 1L, "CREATE", null, after, null, 2L))
                                .getMessage());
        assertEquals("对象ID不能为空", assertThrows(ServiceException.class,
                () -> masterService.record(1L, "ROOM", null, "CREATE", null, after, null, 2L)).getMessage());
        assertEquals("对象ID不能为空", assertThrows(ServiceException.class,
                () -> masterService.record(1L, "ROOM", 0L, "CREATE", null, after, null, 2L)).getMessage());
        assertEquals("变更类型不能为空", assertThrows(ServiceException.class,
                () -> masterService.record(1L, "ROOM", 1L, " ", null, after, null, 2L)).getMessage());
        assertEquals("变更类型不正确，仅支持 CREATE/UPDATE/STATUS_CHANGE/MOVE/CLOSE",
                assertThrows(ServiceException.class,
                        () -> masterService.record(1L, "ROOM", 1L, "CONFIRM", null, after, null, 2L))
                                .getMessage());
        assertEquals("变更后快照不能为空", assertThrows(ServiceException.class,
                () -> masterService.record(1L, "ROOM", 1L, "CREATE", null, null, null, 2L)).getMessage());
        assertEquals("变更后快照不能为空", assertThrows(ServiceException.class,
                () -> masterService.record(1L, "ROOM", 1L, "CREATE", null, "   ", null, 2L)).getMessage());
        assertEquals("变更后快照必须是合法的 JSON", assertThrows(ServiceException.class,
                () -> masterService.record(1L, "ROOM", 1L, "CREATE", null, "not-json", null, 2L))
                        .getMessage());
        assertEquals("变更后快照必须是合法的 JSON", assertThrows(ServiceException.class,
                () -> masterService.record(1L, "ROOM", 1L, "CREATE", null, "null", null, 2L))
                        .getMessage());
        assertEquals("变更后快照超长，最多 60000 字符", assertThrows(ServiceException.class,
                () -> masterService.record(1L, "ROOM", 1L, "CREATE", null,
                        "\"" + "a".repeat(DormBaseConstants.SNAPSHOT_MAX_LEN) + "\"", null, 2L))
                        .getMessage());
        assertEquals("变更前快照必须是合法的 JSON", assertThrows(ServiceException.class,
                () -> masterService.record(1L, "ROOM", 1L, "UPDATE", "bad", after, null, 2L))
                        .getMessage());
        assertEquals("变更前快照超长，最多 60000 字符", assertThrows(ServiceException.class,
                () -> masterService.record(1L, "ROOM", 1L, "UPDATE",
                        "\"" + "a".repeat(DormBaseConstants.SNAPSHOT_MAX_LEN) + "\"", after, null, 2L))
                        .getMessage());
        assertEquals("变更原因超长，最多 1000 字符", assertThrows(ServiceException.class,
                () -> masterService.record(1L, "ROOM", 1L, "CREATE", null, after,
                        "r".repeat(DormBaseConstants.CHANGE_REASON_MAX_LEN + 1), 2L))
                        .getMessage());
        assertEquals("操作人不能为空", assertThrows(ServiceException.class,
                () -> masterService.record(1L, "ROOM", 1L, "CREATE", null, after, null, null))
                        .getMessage());
        assertEquals("操作人不能为空", assertThrows(ServiceException.class,
                () -> masterService.record(1L, "ROOM", 1L, "CREATE", null, after, null, 0L))
                        .getMessage());
        verify(masterTxService, never()).createHistory(any());
    }

    @Test
    void businessRecord_normalizesAndCreatesHistory() {
        businessService.record(1L, "application", 100L, "confirm", "{\"s\":\"X\"}",
                " { \"s\": \"Y\" } ", " 确认 ", 2L);

        ArgumentCaptor<DormBusinessHistory> captor = ArgumentCaptor.forClass(DormBusinessHistory.class);
        verify(businessTxService).createHistory(captor.capture());
        DormBusinessHistory saved = captor.getValue();
        assertEquals(1L, saved.getCompanyId());
        assertEquals(DormBaseConstants.BUSINESS_APPLICATION, saved.getBusinessType());
        assertEquals(100L, saved.getBusinessId());
        assertEquals(DormBaseConstants.BIZ_CHANGE_CONFIRM, saved.getChangeType());
        assertEquals("{\"s\":\"X\"}", saved.getBeforeSnapshot());
        assertEquals("{ \"s\": \"Y\" }", saved.getAfterSnapshot());
        assertEquals("确认", saved.getChangeReason());
        assertEquals(2L, saved.getOperatorId());
    }

    @Test
    void businessRecord_acceptsAllBusinessTypesAndChangeTypes() {
        businessService.record(1L, "allocation", 1L, "create", null, "{}", null, 2L);
        businessService.record(1L, "transfer", 2L, "update", "{}", "{}", null, 2L);
        businessService.record(1L, "checkout", 3L, "status_change", "{}", "{}", null, 2L);
        businessService.record(1L, "bill", 4L, "cancel", "{}", "{}", null, 2L);
        businessService.record(1L, "maintenance", 5L, "complete", "{}", "{}", null, 2L);
        businessService.record(1L, "inspection", 6L, "complete", "{}", "{}", null, 2L);
        ArgumentCaptor<DormBusinessHistory> captor = ArgumentCaptor.forClass(DormBusinessHistory.class);
        verify(businessTxService, org.mockito.Mockito.times(6)).createHistory(captor.capture());
        assertEquals(DormBaseConstants.BUSINESS_ALLOCATION, captor.getAllValues().get(0).getBusinessType());
        assertEquals(DormBaseConstants.BUSINESS_TRANSFER, captor.getAllValues().get(1).getBusinessType());
        assertEquals(DormBaseConstants.BUSINESS_CHECKOUT, captor.getAllValues().get(2).getBusinessType());
        assertEquals(DormBaseConstants.BIZ_CHANGE_STATUS, captor.getAllValues().get(2).getChangeType());
        assertEquals(DormBaseConstants.BUSINESS_BILL, captor.getAllValues().get(3).getBusinessType());
        assertEquals(DormBaseConstants.BUSINESS_MAINTENANCE, captor.getAllValues().get(4).getBusinessType());
        assertEquals(DormBaseConstants.BUSINESS_INSPECTION, captor.getAllValues().get(5).getBusinessType());
    }

    @Test
    void businessRecord_rejectsInvalidArguments() {
        String after = "{\"a\":1}";
        assertEquals("缺少公司ID", assertThrows(ServiceException.class,
                () -> businessService.record(null, "APPLICATION", 1L, "CREATE", null, after, null, 2L))
                        .getMessage());
        assertEquals("业务类型不能为空", assertThrows(ServiceException.class,
                () -> businessService.record(1L, " ", 1L, "CREATE", null, after, null, 2L)).getMessage());
        assertEquals("业务类型不正确，仅支持 APPLICATION/ALLOCATION/TRANSFER/CHECKOUT/BILL/MAINTENANCE/INSPECTION",
                assertThrows(ServiceException.class,
                        () -> businessService.record(1L, "ROOM", 1L, "CREATE", null, after, null, 2L))
                                .getMessage());
        assertEquals("业务ID不能为空", assertThrows(ServiceException.class,
                () -> businessService.record(1L, "APPLICATION", null, "CREATE", null, after, null, 2L))
                        .getMessage());
        assertEquals("业务ID不能为空", assertThrows(ServiceException.class,
                () -> businessService.record(1L, "APPLICATION", 0L, "CREATE", null, after, null, 2L))
                        .getMessage());
        assertEquals("变更类型不能为空", assertThrows(ServiceException.class,
                () -> businessService.record(1L, "APPLICATION", 1L, " ", null, after, null, 2L))
                        .getMessage());
        assertEquals("变更类型不正确，仅支持 CREATE/UPDATE/STATUS_CHANGE/CONFIRM/CANCEL/COMPLETE",
                assertThrows(ServiceException.class,
                        () -> businessService.record(1L, "APPLICATION", 1L, "MOVE", null, after, null, 2L))
                                .getMessage());
        assertEquals("变更后快照不能为空", assertThrows(ServiceException.class,
                () -> businessService.record(1L, "APPLICATION", 1L, "CREATE", null, null, null, 2L))
                        .getMessage());
        assertEquals("变更后快照必须是合法的 JSON", assertThrows(ServiceException.class,
                () -> businessService.record(1L, "APPLICATION", 1L, "CREATE", null, "bad", null, 2L))
                        .getMessage());
        assertEquals("变更前快照必须是合法的 JSON", assertThrows(ServiceException.class,
                () -> businessService.record(1L, "APPLICATION", 1L, "UPDATE", "bad", after, null, 2L))
                        .getMessage());
        assertEquals("操作人不能为空", assertThrows(ServiceException.class,
                () -> businessService.record(1L, "APPLICATION", 1L, "CREATE", null, after, null, null))
                        .getMessage());
        verify(businessTxService, never()).createHistory(any());
    }

    @Test
    void masterPage_requiresCompanyFiltersAndMapsRecords() {
        assertEquals("查询条件不能为空", assertThrows(ServiceException.class,
                () -> masterService.page(null)).getMessage());
        assertEquals("缺少公司ID", assertThrows(ServiceException.class,
                () -> masterService.page(new DormMasterHistoryQuery())).getMessage());

        DormMasterHistoryQuery query = new DormMasterHistoryQuery();
        query.setCompanyId(1L);
        query.setObjectType("room");
        query.setObjectId(10L);
        query.setChangeType("update");
        query.setOperatorId(2L);
        query.setOperatedFrom(LocalDateTime.of(2026, 2, 1, 0, 0, 0));
        query.setOperatedTo(LocalDateTime.of(2026, 2, 2, 0, 0, 0));
        Page<DormMasterHistory> source = new Page<>(1, 10, 1);
        source.setRecords(List.of(masterHistory(500L)));
        when(masterMapper.selectPage(any(Page.class), any())).thenReturn(source);

        var result = masterService.page(query);

        assertEquals(1L, result.getTotal());
        DormMasterHistoryVO vo = result.getRecords().get(0);
        assertEquals("500", vo.getId());
        assertEquals("1", vo.getCompanyId());
        assertEquals("ROOM", vo.getObjectType());
        assertEquals("10", vo.getObjectId());
        assertEquals("UPDATE", vo.getChangeType());
        assertEquals("{\"capacity\":4}", vo.getBeforeSnapshot());
        assertEquals("{\"capacity\":5}", vo.getAfterSnapshot());
        assertEquals("扩容", vo.getChangeReason());
        assertEquals("2", vo.getOperatorId());
        assertEquals("2026-02-01 10:00:00", vo.getOperatedAt());
        assertEquals("2026-02-01 10:00:00", vo.getCreatedAt());

        DormMasterHistoryQuery badObjectType = new DormMasterHistoryQuery();
        badObjectType.setCompanyId(1L);
        badObjectType.setObjectType("TYPE");
        assertEquals("对象类型不正确，仅支持 BUILDING/FLOOR/ROOM/BED/FACILITY",
                assertThrows(ServiceException.class, () -> masterService.page(badObjectType)).getMessage());

        DormMasterHistoryQuery badChangeType = new DormMasterHistoryQuery();
        badChangeType.setCompanyId(1L);
        badChangeType.setChangeType("CONFIRM");
        assertEquals("变更类型不正确，仅支持 CREATE/UPDATE/STATUS_CHANGE/MOVE/CLOSE",
                assertThrows(ServiceException.class, () -> masterService.page(badChangeType)).getMessage());
    }

    @Test
    void masterPage_returnsEmptyWhenMapperReturnsNull() {
        DormMasterHistoryQuery query = new DormMasterHistoryQuery();
        query.setCompanyId(1L);
        when(masterMapper.selectPage(any(Page.class), any())).thenReturn(null);
        var result = masterService.page(query);
        assertEquals(0L, result.getTotal());
        assertTrue(result.getRecords().isEmpty());
    }

    @Test
    void masterDetail_isolatesByCompanyAndMapsVo() {
        when(masterMapper.selectOne(any())).thenReturn(masterHistory(500L));
        DormMasterHistoryVO vo = masterService.detail(1L, 500L);
        assertEquals("500", vo.getId());
        assertEquals("ROOM", vo.getObjectType());
        assertEquals("{\"capacity\":5}", vo.getAfterSnapshot());
        assertEquals("2026-02-01 10:00:00", vo.getOperatedAt());

        when(masterMapper.selectOne(any())).thenReturn(null);
        assertEquals("档案变更历史不存在或无权访问", assertThrows(ServiceException.class,
                () -> masterService.detail(1L, 500L)).getMessage());
        assertEquals("缺少公司ID", assertThrows(ServiceException.class,
                () -> masterService.detail(null, 500L)).getMessage());
        assertEquals("档案变更历史ID不能为空", assertThrows(ServiceException.class,
                () -> masterService.detail(1L, null)).getMessage());
    }

    @Test
    void businessPage_requiresCompanyFiltersAndMapsRecords() {
        assertEquals("查询条件不能为空", assertThrows(ServiceException.class,
                () -> businessService.page(null)).getMessage());
        assertEquals("缺少公司ID", assertThrows(ServiceException.class,
                () -> businessService.page(new DormBusinessHistoryQuery())).getMessage());

        DormBusinessHistoryQuery query = new DormBusinessHistoryQuery();
        query.setCompanyId(1L);
        query.setBusinessType("checkout");
        query.setBusinessId(200L);
        query.setChangeType("complete");
        query.setOperatorId(2L);
        query.setOperatedFrom(LocalDateTime.of(2026, 2, 2, 0, 0, 0));
        query.setOperatedTo(LocalDateTime.of(2026, 2, 3, 0, 0, 0));
        Page<DormBusinessHistory> source = new Page<>(1, 10, 1);
        source.setRecords(List.of(businessHistory(600L)));
        when(businessMapper.selectPage(any(Page.class), any())).thenReturn(source);

        var result = businessService.page(query);

        assertEquals(1L, result.getTotal());
        DormBusinessHistoryVO vo = result.getRecords().get(0);
        assertEquals("600", vo.getId());
        assertEquals("1", vo.getCompanyId());
        assertEquals("CHECKOUT", vo.getBusinessType());
        assertEquals("200", vo.getBusinessId());
        assertEquals("COMPLETE", vo.getChangeType());
        assertEquals("{\"status\":\"PENDING\"}", vo.getBeforeSnapshot());
        assertEquals("{\"status\":\"DONE\"}", vo.getAfterSnapshot());
        assertEquals("退宿完成", vo.getChangeReason());
        assertEquals("2", vo.getOperatorId());
        assertEquals("2026-02-02 11:30:00", vo.getOperatedAt());
        assertEquals("2026-02-02 11:30:00", vo.getCreatedAt());

        DormBusinessHistoryQuery badType = new DormBusinessHistoryQuery();
        badType.setCompanyId(1L);
        badType.setBusinessType("ROOM");
        assertEquals("业务类型不正确，仅支持 APPLICATION/ALLOCATION/TRANSFER/CHECKOUT/BILL/MAINTENANCE/INSPECTION",
                assertThrows(ServiceException.class, () -> businessService.page(badType)).getMessage());

        DormBusinessHistoryQuery badChange = new DormBusinessHistoryQuery();
        badChange.setCompanyId(1L);
        badChange.setChangeType("MOVE");
        assertEquals("变更类型不正确，仅支持 CREATE/UPDATE/STATUS_CHANGE/CONFIRM/CANCEL/COMPLETE",
                assertThrows(ServiceException.class, () -> businessService.page(badChange)).getMessage());
    }

    @Test
    void businessPage_returnsEmptyWhenMapperReturnsNull() {
        DormBusinessHistoryQuery query = new DormBusinessHistoryQuery();
        query.setCompanyId(1L);
        when(businessMapper.selectPage(any(Page.class), any())).thenReturn(null);
        var result = businessService.page(query);
        assertEquals(0L, result.getTotal());
        assertTrue(result.getRecords().isEmpty());
    }

    @Test
    void businessDetail_isolatesByCompanyAndMapsVo() {
        when(businessMapper.selectOne(any())).thenReturn(businessHistory(600L));
        DormBusinessHistoryVO vo = businessService.detail(1L, 600L);
        assertEquals("600", vo.getId());
        assertEquals("CHECKOUT", vo.getBusinessType());
        assertEquals("{\"status\":\"DONE\"}", vo.getAfterSnapshot());
        assertEquals("2026-02-02 11:30:00", vo.getOperatedAt());

        when(businessMapper.selectOne(any())).thenReturn(null);
        assertEquals("业务历史不存在或无权访问", assertThrows(ServiceException.class,
                () -> businessService.detail(1L, 600L)).getMessage());
        assertEquals("缺少公司ID", assertThrows(ServiceException.class,
                () -> businessService.detail(null, 600L)).getMessage());
        assertEquals("业务历史ID不能为空", assertThrows(ServiceException.class,
                () -> businessService.detail(1L, null)).getMessage());
    }
}
