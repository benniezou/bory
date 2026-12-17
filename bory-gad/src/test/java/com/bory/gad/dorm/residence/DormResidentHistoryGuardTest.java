package com.bory.gad.dorm.residence;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.dorm.residence.constants.DormResidenceConstants;
import com.bory.gad.dorm.residence.domain.DormResidentHistory;
import com.bory.gad.dorm.residence.dto.DormResidentHistoryQuery;
import com.bory.gad.dorm.residence.mapper.DormResidentHistoryMapper;
import com.bory.gad.dorm.residence.service.IDormResidentHistoryService;
import com.bory.gad.dorm.residence.service.impl.DormResidentHistoryServiceImpl;
import com.bory.gad.dorm.residence.vo.DormResidentHistoryVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Method;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** 住宿人员关系历史查询守卫：只读接口、公司隔离、有效区间与字段格式化。 */
class DormResidentHistoryGuardTest extends DormResidenceGuardTestBase {

    private DormResidentHistoryMapper historyMapper;

    private DormResidentHistoryServiceImpl service;

    @BeforeEach
    void setUp() {
        historyMapper = mock(DormResidentHistoryMapper.class);
        service = new DormResidentHistoryServiceImpl(historyMapper);
    }

    private static DormResidentHistory history(long id, long companyId, String relationType,
                                               LocalDateTime from, LocalDateTime to) {
        DormResidentHistory history = new DormResidentHistory();
        history.setId(id);
        history.setCompanyId(companyId);
        history.setAllocationId(500L);
        history.setEmployeeId(9L);
        history.setBuildingId(20L);
        history.setRoomId(50L);
        history.setBedId(60L);
        history.setRelationType(relationType);
        history.setEffectiveFrom(from);
        history.setEffectiveTo(to);
        history.setChangeReason("办理入住");
        history.setOperatorId(2L);
        history.setOperatedAt(from);
        history.setCreatedAt(from);
        return history;
    }

    @Test
    void interfaceIsReadOnlyAppendOnlyExposedByQueryOnly() {
        Method[] methods = IDormResidentHistoryService.class.getDeclaredMethods();
        assertEquals(2, methods.length);
        for (Method method : methods) {
            assertTrue(method.getName().equals("page") || method.getName().equals("detail"));
        }
    }

    @Test
    void relationTypesCoverFourAppendKinds() {
        assertEquals(4, DormResidenceConstants.RELATION_TYPES.size());
        assertTrue(DormResidenceConstants.RELATION_TYPES.containsAll(
                List.of("CHECK_IN", "TRANSFER", "CHECK_OUT", "REASSIGN")));
    }

    @Test
    void detail_returnsClosedIntervalAndFormattedIds() {
        LocalDateTime from = LocalDateTime.of(2026, 5, 1, 8, 0);
        LocalDateTime to = LocalDateTime.of(2026, 6, 1, 18, 0);
        when(historyMapper.selectById(700L)).thenReturn(history(700L, 1L, "CHECK_OUT", from, to));
        DormResidentHistoryVO vo = service.detail(1L, 700L);
        assertEquals("700", vo.getId());
        assertEquals("1", vo.getCompanyId());
        assertEquals("500", vo.getAllocationId());
        assertEquals("9", vo.getEmployeeId());
        assertEquals("CHECK_OUT", vo.getRelationType());
        assertEquals("2026-05-01 08:00:00", vo.getEffectiveFrom());
        assertEquals("2026-06-01 18:00:00", vo.getEffectiveTo());
        assertEquals("2", vo.getOperatorId());
    }

    @Test
    void detail_crossCompanyDenied() {
        when(historyMapper.selectById(700L)).thenReturn(
                history(700L, 2L, "CHECK_IN", LocalDateTime.of(2026, 5, 1, 8, 0), null));
        ServiceException ex = assertThrows(ServiceException.class, () -> service.detail(1L, 700L));
        assertEquals("住宿人员关系历史不存在或无权访问", ex.getMessage());
    }

    @Test
    void page_mapsRecordsAndKeepsActiveRecordWithNullEffectiveTo() {
        DormResidentHistory history = history(701L, 1L, "CHECK_IN",
                LocalDateTime.of(2026, 5, 1, 8, 0), null);
        Page<DormResidentHistory> page = new Page<>(1, 10, 1);
        page.setRecords(List.of(history));
        when(historyMapper.selectPage(any(), any())).thenReturn(page);
        DormResidentHistoryQuery query = new DormResidentHistoryQuery();
        query.setCompanyId(1L);
        query.setAllocationId(500L);
        query.setRelationType("check_in");
        var result = service.page(query);
        assertEquals(1, result.getTotal());
        assertEquals(1, result.getRecords().size());
        DormResidentHistoryVO vo = result.getRecords().get(0);
        assertEquals("701", vo.getId());
        assertEquals("CHECK_IN", vo.getRelationType());
        assertEquals("2026-05-01 08:00:00", vo.getEffectiveFrom());
        assertEquals(null, vo.getEffectiveTo());
    }

    @Test
    void page_requiresCompanyAndRejectsInvalidRelationType() {
        ServiceException missing = assertThrows(ServiceException.class,
                () -> service.page(new DormResidentHistoryQuery()));
        assertTrue(missing.getMessage() != null && !missing.getMessage().isBlank());

        DormResidentHistoryQuery query = new DormResidentHistoryQuery();
        query.setCompanyId(1L);
        query.setRelationType("UNKNOWN");
        ServiceException invalid = assertThrows(ServiceException.class, () -> service.page(query));
        assertTrue(invalid.getMessage().contains("关系类型"));
    }
}
