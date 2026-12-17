package com.bory.gad.canteen.base;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.canteen.base.constants.CanteenBaseConstants;
import com.bory.gad.canteen.base.domain.CanteenBusinessHistory;
import com.bory.gad.canteen.base.dto.CanteenBusinessHistoryQuery;
import com.bory.gad.canteen.base.mapper.CanteenBusinessHistoryMapper;
import com.bory.gad.canteen.base.service.impl.CanteenBusinessHistoryServiceImpl;
import com.bory.gad.canteen.base.service.impl.CanteenBusinessHistoryTxService;
import com.bory.gad.canteen.base.vo.CanteenBusinessHistoryVO;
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
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** 员工餐厅业务变更历史守卫：只追加、业务/变更类型与 JSON 快照校验、列表与详情公司隔离。 */
class CanteenHistoryGuardTest extends CanteenBaseGuardTestBase {

    private CanteenBusinessHistoryTxService txService;

    private CanteenBusinessHistoryMapper historyMapper;

    private CanteenBusinessHistoryServiceImpl historyService;

    @BeforeEach
    void setUp() {
        txService = mock(CanteenBusinessHistoryTxService.class);
        historyMapper = mock(CanteenBusinessHistoryMapper.class);
        historyService = new CanteenBusinessHistoryServiceImpl(txService, historyMapper);
    }

    private CanteenBusinessHistory history(long id) {
        CanteenBusinessHistory history = new CanteenBusinessHistory();
        history.setId(id);
        history.setCompanyId(1L);
        history.setBusinessType(CanteenBaseConstants.HISTORY_CANTEEN);
        history.setBusinessId(10L);
        history.setChangeType(CanteenBaseConstants.HISTORY_CHANGE_UPDATE);
        history.setBeforeSnapshot("{\"capacity\":4}");
        history.setAfterSnapshot("{\"capacity\":5}");
        history.setChangeReason("扩容");
        history.setOperatorId(2L);
        history.setOperatedAt(LocalDateTime.of(2026, 3, 2, 10, 0, 0));
        history.setCreatedAt(LocalDateTime.of(2026, 3, 2, 10, 0, 0));
        return history;
    }

    @Test
    void record_normalizesAndCreatesHistory() {
        historyService.record(1L, "canteen", 10L, "create", null, "  { \"a\": 1 }  ", " 初始化 ", 2L);

        ArgumentCaptor<CanteenBusinessHistory> captor =
                ArgumentCaptor.forClass(CanteenBusinessHistory.class);
        verify(txService).createHistory(captor.capture());
        CanteenBusinessHistory saved = captor.getValue();
        assertEquals(1L, saved.getCompanyId());
        assertEquals(CanteenBaseConstants.HISTORY_CANTEEN, saved.getBusinessType());
        assertEquals(10L, saved.getBusinessId());
        assertEquals(CanteenBaseConstants.HISTORY_CHANGE_CREATE, saved.getChangeType());
        assertNull(saved.getBeforeSnapshot());
        assertEquals("{ \"a\": 1 }", saved.getAfterSnapshot());
        assertEquals("初始化", saved.getChangeReason());
        assertEquals(2L, saved.getOperatorId());
    }

    @Test
    void record_acceptsAllBusinessTypesAndChangeTypesWithBeforeSnapshot() {
        historyService.record(1L, "menu", 20L, "publish", "{\"status\":\"DRAFT\"}",
                "{\"status\":\"PUBLISHED\"}", "发布", 2L);
        historyService.record(1L, "service_plan", 30L, "confirm", "{}", "{}", null, 2L);
        historyService.record(1L, "eligibility", 40L, "status_change", null, "{}", "停用", 2L);
        historyService.record(1L, "meal_record", 50L, "reverse", "{}", "{}", null, 2L);
        historyService.record(1L, "expense", 60L, "cancel", "{}", "{}", null, 2L);

        ArgumentCaptor<CanteenBusinessHistory> captor =
                ArgumentCaptor.forClass(CanteenBusinessHistory.class);
        verify(txService, times(5)).createHistory(captor.capture());
        List<CanteenBusinessHistory> saved = captor.getAllValues();
        assertEquals(CanteenBaseConstants.HISTORY_MENU, saved.get(0).getBusinessType());
        assertEquals(CanteenBaseConstants.HISTORY_CHANGE_PUBLISH, saved.get(0).getChangeType());
        assertEquals("{\"status\":\"DRAFT\"}", saved.get(0).getBeforeSnapshot());
        assertEquals(CanteenBaseConstants.HISTORY_SERVICE_PLAN, saved.get(1).getBusinessType());
        assertEquals(CanteenBaseConstants.HISTORY_CHANGE_CONFIRM, saved.get(1).getChangeType());
        assertNull(saved.get(1).getChangeReason());
        assertEquals(CanteenBaseConstants.HISTORY_ELIGIBILITY, saved.get(2).getBusinessType());
        assertEquals(CanteenBaseConstants.HISTORY_CHANGE_STATUS, saved.get(2).getChangeType());
        assertNull(saved.get(2).getBeforeSnapshot());
        assertEquals(CanteenBaseConstants.HISTORY_MEAL_RECORD, saved.get(3).getBusinessType());
        assertEquals(CanteenBaseConstants.HISTORY_CHANGE_REVERSE, saved.get(3).getChangeType());
        assertEquals(CanteenBaseConstants.HISTORY_EXPENSE, saved.get(4).getBusinessType());
        assertEquals(CanteenBaseConstants.HISTORY_CHANGE_CANCEL, saved.get(4).getChangeType());
    }

    @Test
    void record_rejectsInvalidArguments() {
        String after = "{\"a\":1}";
        assertEquals("缺少公司ID", assertThrows(ServiceException.class,
                () -> historyService.record(null, "CANTEEN", 1L, "CREATE", null, after, null, 2L))
                .getMessage());
        assertEquals("业务类型不能为空", assertThrows(ServiceException.class,
                () -> historyService.record(1L, " ", 1L, "CREATE", null, after, null, 2L)).getMessage());
        assertEquals("业务类型不正确，仅支持 CANTEEN/MENU/SERVICE_PLAN/ELIGIBILITY/MEAL_RECORD/EXPENSE",
                assertThrows(ServiceException.class,
                        () -> historyService.record(1L, "ROOM", 1L, "CREATE", null, after, null, 2L))
                                .getMessage());
        assertEquals("业务ID不能为空", assertThrows(ServiceException.class,
                () -> historyService.record(1L, "CANTEEN", null, "CREATE", null, after, null, 2L))
                .getMessage());
        assertEquals("业务ID不能为空", assertThrows(ServiceException.class,
                () -> historyService.record(1L, "CANTEEN", 0L, "CREATE", null, after, null, 2L))
                .getMessage());
        assertEquals("变更类型不能为空", assertThrows(ServiceException.class,
                () -> historyService.record(1L, "CANTEEN", 1L, " ", null, after, null, 2L)).getMessage());
        assertEquals("变更类型不正确，仅支持 CREATE/UPDATE/STATUS_CHANGE/CONFIRM/PUBLISH/CANCEL/REVERSE",
                assertThrows(ServiceException.class,
                        () -> historyService.record(1L, "CANTEEN", 1L, "MOVE", null, after, null, 2L))
                                .getMessage());
        assertEquals("变更后快照不能为空", assertThrows(ServiceException.class,
                () -> historyService.record(1L, "CANTEEN", 1L, "CREATE", null, null, null, 2L))
                .getMessage());
        assertEquals("变更后快照不能为空", assertThrows(ServiceException.class,
                () -> historyService.record(1L, "CANTEEN", 1L, "CREATE", null, "   ", null, 2L))
                .getMessage());
        assertEquals("变更后快照必须是合法的 JSON", assertThrows(ServiceException.class,
                () -> historyService.record(1L, "CANTEEN", 1L, "CREATE", null, "not-json", null, 2L))
                .getMessage());
        assertEquals("变更后快照必须是合法的 JSON", assertThrows(ServiceException.class,
                () -> historyService.record(1L, "CANTEEN", 1L, "CREATE", null, "null", null, 2L))
                .getMessage());
        assertEquals("变更后快照超长，最多 60000 字符", assertThrows(ServiceException.class,
                () -> historyService.record(1L, "CANTEEN", 1L, "CREATE", null,
                        "\"" + "a".repeat(CanteenBaseConstants.SNAPSHOT_MAX_LEN) + "\"", null, 2L))
                        .getMessage());
        assertEquals("变更前快照必须是合法的 JSON", assertThrows(ServiceException.class,
                () -> historyService.record(1L, "CANTEEN", 1L, "UPDATE", "bad", after, null, 2L))
                .getMessage());
        assertEquals("变更前快照超长，最多 60000 字符", assertThrows(ServiceException.class,
                () -> historyService.record(1L, "CANTEEN", 1L, "UPDATE",
                        "\"" + "a".repeat(CanteenBaseConstants.SNAPSHOT_MAX_LEN) + "\"", after, null, 2L))
                        .getMessage());
        assertEquals("变更原因超长，最多 1000 字符", assertThrows(ServiceException.class,
                () -> historyService.record(1L, "CANTEEN", 1L, "CREATE", null, after,
                        "r".repeat(CanteenBaseConstants.REASON_MAX_LEN + 1), 2L))
                        .getMessage());
        assertEquals("操作人不能为空", assertThrows(ServiceException.class,
                () -> historyService.record(1L, "CANTEEN", 1L, "CREATE", null, after, null, null))
                .getMessage());
        assertEquals("操作人不能为空", assertThrows(ServiceException.class,
                () -> historyService.record(1L, "CANTEEN", 1L, "CREATE", null, after, null, 0L))
                .getMessage());
        verify(txService, never()).createHistory(any());
    }

    @Test
    void page_requiresCompanyFiltersValidatesTypesAndMapsRecords() {
        assertEquals("查询条件不能为空", assertThrows(ServiceException.class,
                () -> historyService.page(null)).getMessage());
        assertEquals("缺少公司ID", assertThrows(ServiceException.class,
                () -> historyService.page(new CanteenBusinessHistoryQuery())).getMessage());

        CanteenBusinessHistoryQuery query = new CanteenBusinessHistoryQuery();
        query.setCompanyId(1L);
        query.setBusinessType("service_plan");
        query.setBusinessId(30L);
        query.setChangeType("confirm");
        query.setOperatorId(2L);
        query.setOperatedFrom(LocalDateTime.of(2026, 3, 2, 0, 0, 0));
        query.setOperatedTo(LocalDateTime.of(2026, 3, 3, 0, 0, 0));
        Page<CanteenBusinessHistory> source = new Page<>(1, 10, 1);
        source.setRecords(List.of(history(500L)));
        when(historyMapper.selectPage(any(Page.class), any())).thenReturn(source);

        var result = historyService.page(query);

        assertEquals(1L, result.getTotal());
        CanteenBusinessHistoryVO vo = result.getRecords().get(0);
        assertEquals("500", vo.getId());
        assertEquals("1", vo.getCompanyId());
        assertEquals(CanteenBaseConstants.HISTORY_CANTEEN, vo.getBusinessType());
        assertEquals("10", vo.getBusinessId());
        assertEquals(CanteenBaseConstants.HISTORY_CHANGE_UPDATE, vo.getChangeType());
        assertEquals("{\"capacity\":4}", vo.getBeforeSnapshot());
        assertEquals("{\"capacity\":5}", vo.getAfterSnapshot());
        assertEquals("扩容", vo.getChangeReason());
        assertEquals("2", vo.getOperatorId());
        assertEquals("2026-03-02 10:00:00", vo.getOperatedAt());
        assertEquals("2026-03-02 10:00:00", vo.getCreatedAt());

        CanteenBusinessHistoryQuery badBusinessType = new CanteenBusinessHistoryQuery();
        badBusinessType.setCompanyId(1L);
        badBusinessType.setBusinessType("ROOM");
        assertEquals("业务类型不正确，仅支持 CANTEEN/MENU/SERVICE_PLAN/ELIGIBILITY/MEAL_RECORD/EXPENSE",
                assertThrows(ServiceException.class, () -> historyService.page(badBusinessType))
                        .getMessage());

        CanteenBusinessHistoryQuery badChangeType = new CanteenBusinessHistoryQuery();
        badChangeType.setCompanyId(1L);
        badChangeType.setChangeType("MOVE");
        assertEquals("变更类型不正确，仅支持 CREATE/UPDATE/STATUS_CHANGE/CONFIRM/PUBLISH/CANCEL/REVERSE",
                assertThrows(ServiceException.class, () -> historyService.page(badChangeType))
                        .getMessage());
    }

    @Test
    void page_returnsEmptyWhenMapperReturnsNull() {
        CanteenBusinessHistoryQuery query = new CanteenBusinessHistoryQuery();
        query.setCompanyId(1L);
        when(historyMapper.selectPage(any(Page.class), any())).thenReturn(null);
        var result = historyService.page(query);
        assertEquals(0L, result.getTotal());
        assertTrue(result.getRecords().isEmpty());
    }

    @Test
    void detail_isolatesByCompanyAndMapsVo() {
        when(historyMapper.selectOne(any())).thenReturn(history(600L));
        CanteenBusinessHistoryVO vo = historyService.detail(1L, 600L);
        assertEquals("600", vo.getId());
        assertEquals(CanteenBaseConstants.HISTORY_CANTEEN, vo.getBusinessType());
        assertEquals("{\"capacity\":5}", vo.getAfterSnapshot());
        assertEquals("2026-03-02 10:00:00", vo.getOperatedAt());

        when(historyMapper.selectOne(any())).thenReturn(null);
        assertEquals("业务历史不存在或无权访问", assertThrows(ServiceException.class,
                () -> historyService.detail(1L, 600L)).getMessage());
        assertEquals("缺少公司ID", assertThrows(ServiceException.class,
                () -> historyService.detail(null, 600L)).getMessage());
        assertEquals("业务历史ID不能为空", assertThrows(ServiceException.class,
                () -> historyService.detail(1L, null)).getMessage());
    }
}
