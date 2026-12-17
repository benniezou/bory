package com.bory.gad.vehicle.history;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.vehicle.history.constants.VehicleHistorySnapshots;
import com.bory.gad.vehicle.history.domain.VehicleBusinessHistory;
import com.bory.gad.vehicle.history.dto.VehicleHistoryQuery;
import com.bory.gad.vehicle.history.mapper.VehicleBusinessHistoryMapper;
import com.bory.gad.vehicle.history.service.impl.VehicleHistoryServiceImpl;
import com.bory.gad.vehicle.history.vo.VehicleBusinessHistoryVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 车辆业务历史：追加记录校验（类型白名单/快照必填与长度/原因/操作人）、分页过滤与视图格式化、
 * 详情按公司隔离访问、快照 JSON 拼装。
 */
class VehicleHistoryGuardTest extends VehicleHistoryGuardTestBase {

    private VehicleBusinessHistoryMapper historyMapper;

    private VehicleHistoryServiceImpl service;

    @BeforeEach
    void setUp() {
        historyMapper = mock(VehicleBusinessHistoryMapper.class);
        service = new VehicleHistoryServiceImpl(historyMapper);
    }

    private VehicleBusinessHistory history() {
        VehicleBusinessHistory history = new VehicleBusinessHistory();
        history.setId(700L);
        history.setCompanyId(1L);
        history.setBusinessType("MAINTENANCE");
        history.setBusinessId(10L);
        history.setChangeType("STATUS_CHANGE");
        history.setBeforeSnapshot("{\"id\":10,\"no\":\"GAD-VMT-000001\",\"status\":\"CONFIRMED\"}");
        history.setAfterSnapshot("{\"id\":10,\"no\":\"GAD-VMT-000001\",\"status\":\"IN_PROGRESS\"}");
        history.setChangeReason("开始维修");
        history.setOperatorId(2L);
        history.setOperatedAt(LocalDateTime.of(2026, 2, 2, 9, 30, 0));
        return history;
    }

    @Test
    void record_normalizesAndInserts() {
        when(historyMapper.insert(any(VehicleBusinessHistory.class))).thenAnswer(invocation -> {
            VehicleBusinessHistory entity = invocation.getArgument(0);
            entity.setId(123L);
            return 1;
        });

        Long id = service.record(1L, " maintenance ", 10L, "status_change",
                "  ", " {\"id\":10} ", " 开始维修 ", 2L);

        assertEquals(123L, id);
        ArgumentCaptor<VehicleBusinessHistory> captor = ArgumentCaptor.forClass(VehicleBusinessHistory.class);
        verify(historyMapper).insert(captor.capture());
        VehicleBusinessHistory saved = captor.getValue();
        assertEquals(123L, saved.getId());
        assertEquals(1L, saved.getCompanyId());
        assertEquals("MAINTENANCE", saved.getBusinessType());
        assertEquals(10L, saved.getBusinessId());
        assertEquals("STATUS_CHANGE", saved.getChangeType());
        assertNull(saved.getBeforeSnapshot());
        assertEquals("{\"id\":10}", saved.getAfterSnapshot());
        assertEquals("开始维修", saved.getChangeReason());
        assertEquals(2L, saved.getOperatorId());
        assertNotNull(saved.getOperatedAt());
    }

    @Test
    void record_keepsBeforeSnapshotAndNullReason() {
        when(historyMapper.insert(any(VehicleBusinessHistory.class))).thenReturn(1);
        service.record(1L, "VEHICLE", 5L, "UPDATE", "{\"status\":\"IDLE\"}",
                "{\"status\":\"IN_USE\"}", "  ", 2L);
        ArgumentCaptor<VehicleBusinessHistory> captor = ArgumentCaptor.forClass(VehicleBusinessHistory.class);
        verify(historyMapper).insert(captor.capture());
        assertEquals("{\"status\":\"IDLE\"}", captor.getValue().getBeforeSnapshot());
        assertNull(captor.getValue().getChangeReason());
    }

    @Test
    void record_validatesCompanyTypeChangeIdAndOperator() {
        String after = "{\"id\":1}";
        assertTrue(assertThrows(ServiceException.class,
                () -> service.record(null, "VEHICLE", 1L, "CREATE", null, after, null, 2L))
                .getMessage().contains("缺少公司ID"));
        assertTrue(assertThrows(ServiceException.class,
                () -> service.record(0L, "VEHICLE", 1L, "CREATE", null, after, null, 2L))
                .getMessage().contains("缺少公司ID"));
        assertTrue(assertThrows(ServiceException.class,
                () -> service.record(1L, " ", 1L, "CREATE", null, after, null, 2L))
                .getMessage().contains("业务类型不能为空"));
        assertTrue(assertThrows(ServiceException.class,
                () -> service.record(1L, "UNKNOWN", 1L, "CREATE", null, after, null, 2L))
                .getMessage().contains("业务类型不正确，仅支持 VEHICLE/APPLICATION/DISPATCH/TRIP/MAINTENANCE/EXPENSE/ACCIDENT/OTHER"));
        assertTrue(assertThrows(ServiceException.class,
                () -> service.record(1L, "VEHICLE", null, "CREATE", null, after, null, 2L))
                .getMessage().contains("业务ID不能为空"));
        assertTrue(assertThrows(ServiceException.class,
                () -> service.record(1L, "VEHICLE", 1L, "", null, after, null, 2L))
                .getMessage().contains("变更类型不能为空"));
        assertTrue(assertThrows(ServiceException.class,
                () -> service.record(1L, "VEHICLE", 1L, "UNKNOWN", null, after, null, 2L))
                .getMessage().contains("变更类型不正确，仅支持 CREATE/UPDATE/REVIEW/CONFIRM/DEPART/RETURN/STATUS_CHANGE/CANCEL/REVERSE"));
        assertTrue(assertThrows(ServiceException.class,
                () -> service.record(1L, "VEHICLE", 1L, "CREATE", null, null, null, 2L))
                .getMessage().contains("变更后快照不能为空"));
        assertTrue(assertThrows(ServiceException.class,
                () -> service.record(1L, "VEHICLE", 1L, "CREATE", null, "   ", null, 2L))
                .getMessage().contains("变更后快照不能为空"));
        assertTrue(assertThrows(ServiceException.class,
                () -> service.record(1L, "VEHICLE", 1L, "CREATE", null, after, null, null))
                .getMessage().contains("操作人不能为空"));
        verify(historyMapper, never()).insert(any(VehicleBusinessHistory.class));
    }

    @Test
    void record_validatesSnapshotAndReasonLength() {
        String tooLongSnapshot = "x".repeat(60001);
        String after = "{\"id\":1}";
        assertTrue(assertThrows(ServiceException.class,
                () -> service.record(1L, "VEHICLE", 1L, "CREATE", null, tooLongSnapshot, null, 2L))
                .getMessage().contains("变更后快照超长，最多 60000 字符"));
        assertTrue(assertThrows(ServiceException.class,
                () -> service.record(1L, "VEHICLE", 1L, "CREATE", tooLongSnapshot, after, null, 2L))
                .getMessage().contains("变更前快照超长，最多 60000 字符"));
        assertTrue(assertThrows(ServiceException.class,
                () -> service.record(1L, "VEHICLE", 1L, "CREATE", null, after, "r".repeat(1001), 2L))
                .getMessage().contains("变更原因超长，最多 1000 字符"));
        verify(historyMapper, never()).insert(any(VehicleBusinessHistory.class));
    }

    @Test
    void page_filtersAndMapsVo() {
        Page<VehicleBusinessHistory> source = new Page<>(1L, 10L, 1L);
        source.setRecords(List.of(history()));
        when(historyMapper.selectPage(any(), any())).thenReturn(source);

        VehicleHistoryQuery query = new VehicleHistoryQuery();
        query.setCompanyId(1L);
        query.setBusinessType(" maintenance ");
        query.setBusinessId(10L);
        query.setChangeType("status_change");
        query.setOperatorId(2L);
        query.setFromTime(LocalDateTime.of(2026, 2, 1, 0, 0));
        query.setToTime(LocalDateTime.of(2026, 2, 3, 0, 0));

        var page = service.page(query);

        assertEquals(1L, page.getTotal());
        assertEquals(1, page.getRecords().size());
        VehicleBusinessHistoryVO vo = page.getRecords().get(0);
        assertEquals("700", vo.getId());
        assertEquals("1", vo.getCompanyId());
        assertEquals("MAINTENANCE", vo.getBusinessType());
        assertEquals("10", vo.getBusinessId());
        assertEquals("STATUS_CHANGE", vo.getChangeType());
        assertEquals("{\"id\":10,\"no\":\"GAD-VMT-000001\",\"status\":\"CONFIRMED\"}", vo.getBeforeSnapshot());
        assertEquals("{\"id\":10,\"no\":\"GAD-VMT-000001\",\"status\":\"IN_PROGRESS\"}", vo.getAfterSnapshot());
        assertEquals("开始维修", vo.getChangeReason());
        assertEquals("2", vo.getOperatorId());
        assertEquals("2026-02-02 09:30:00", vo.getOperatedAt());
    }

    @Test
    void page_validatesQueryAndFilters() {
        assertTrue(assertThrows(ServiceException.class, () -> service.page(null))
                .getMessage().contains("查询条件不能为空"));
        VehicleHistoryQuery noCompany = new VehicleHistoryQuery();
        assertTrue(assertThrows(ServiceException.class, () -> service.page(noCompany))
                .getMessage().contains("缺少公司ID"));

        VehicleHistoryQuery badType = new VehicleHistoryQuery();
        badType.setCompanyId(1L);
        badType.setBusinessType("BAD");
        assertTrue(assertThrows(ServiceException.class, () -> service.page(badType))
                .getMessage().contains("业务类型不正确"));

        VehicleHistoryQuery badChange = new VehicleHistoryQuery();
        badChange.setCompanyId(1L);
        badChange.setChangeType("BAD");
        assertTrue(assertThrows(ServiceException.class, () -> service.page(badChange))
                .getMessage().contains("变更类型不正确"));
        verify(historyMapper, never()).selectPage(any(), any());
    }

    @Test
    void detail_isolatedByCompany() {
        assertTrue(assertThrows(ServiceException.class, () -> service.detail(null, 700L))
                .getMessage().contains("缺少公司ID"));
        assertTrue(assertThrows(ServiceException.class, () -> service.detail(1L, null))
                .getMessage().contains("业务历史ID不能为空"));

        when(historyMapper.selectOne(any())).thenReturn(null);
        assertTrue(assertThrows(ServiceException.class, () -> service.detail(2L, 700L))
                .getMessage().contains("业务历史不存在或无权访问"));

        when(historyMapper.selectOne(any())).thenReturn(history());
        VehicleBusinessHistoryVO vo = service.detail(1L, 700L);
        assertEquals("700", vo.getId());
        assertEquals("MAINTENANCE", vo.getBusinessType());
        assertEquals("2026-02-02 09:30:00", vo.getOperatedAt());
    }

    @Test
    void snapshot_formatsCompactJson() {
        assertEquals("{\"id\":10,\"no\":\"GAD-VMT-000001\",\"status\":\"OPEN\"}",
                VehicleHistorySnapshots.snapshot(10L, "GAD-VMT-000001", "OPEN"));
        assertEquals("{\"id\":null,\"no\":null,\"status\":\"A\\\"B\\\\C\\nD\"}",
                VehicleHistorySnapshots.snapshot(null, null, "A\"B\\C\nD"));
    }
}
