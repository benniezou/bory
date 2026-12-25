package com.bory.eam.inspection;

import com.bory.common.exception.ServiceException;
import com.bory.eam.base.EamInspGuardTestBase;
import com.bory.eam.inspection.domain.InspTask;
import com.bory.eam.inspection.dto.InspObjectRow;
import com.bory.eam.inspection.mapper.InspTaskMapper;
import com.bory.eam.inspection.service.InspScanService;
import com.bory.eam.inspection.service.InspTaskService;
import com.bory.eam.inspection.support.InspObjectPort;
import com.bory.eam.inspection.support.InspSupport;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import tools.jackson.databind.ObjectMapper;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class InspScanServiceTest extends EamInspGuardTestBase {

    private InspObjectPort objectPort;
    private InspTaskMapper taskMapper;
    private InspTaskService taskService;
    private InspScanService service;

    @BeforeAll
    static void initTableInfo() {
        InspTestSupport.initTableInfo();
    }

    @BeforeEach
    void setUp() {
        objectPort = mock(InspObjectPort.class);
        taskMapper = mock(InspTaskMapper.class);
        taskService = mock(InspTaskService.class);
        service = new InspScanService(objectPort, taskMapper, taskService,
                new InspSupport(new ObjectMapper()));
    }

    @Test
    void scanDetailReturnsEquipmentInfoAndSortedEligibleTasks() {
        setOperator(7L);
        when(objectPort.requireObjectByCode("EQUIPMENT", "EQ-001")).thenReturn(equipment());
        when(taskMapper.selectList(any())).thenReturn(List.of(
                task(101L, "PENDING", 7L, LocalDateTime.of(2026, 12, 22, 9, 0)),
                task(102L, "IN_PROGRESS", null, null),
                task(103L, "PENDING", 7L, LocalDateTime.of(2026, 12, 21, 8, 30))));

        Map<String, Object> result = service.scanDetail(" equipment ", " EQ-001 ", null);

        @SuppressWarnings("unchecked")
        Map<String, Object> object = (Map<String, Object>) result.get("object");
        assertEquals("EQUIPMENT", object.get("objectType"));
        assertEquals("20", object.get("id"));
        assertEquals("EQ-001", object.get("code"));
        assertEquals("冲床", object.get("name"));
        assertEquals("成型设备", object.get("category"));
        assertEquals("P60T-1", object.get("model"));
        assertEquals("一号车间", object.get("locationName"));
        assertEquals("一号产线", object.get("lineName"));
        assertEquals("张三", object.get("responsiblePerson"));

        @SuppressWarnings("unchecked")
        List<Map<String, Object>> tasks = (List<Map<String, Object>>) result.get("tasks");
        assertEquals(List.of("103", "101", "102"), tasks.stream().map(t -> t.get("id")).toList());
        assertEquals("2026-12-21 08:30:00", tasks.get(0).get("dueAt"));
        assertNull(tasks.get(2).get("dueAt"));
        assertFalse(result.containsKey("detail"));
        verify(taskService, never()).taskDetail(anyLong());
    }

    @Test
    void scanDetailFiltersOpenTasksByObjectAndCurrentOperator() {
        setOperator(7L);
        when(objectPort.requireObjectByCode("LOCATION", "QR-LOC-001")).thenReturn(location());
        when(taskMapper.selectList(any())).thenReturn(List.of());

        Map<String, Object> result = service.scanDetail("LOCATION", "QR-LOC-001", null);

        ArgumentCaptor<com.baomidou.mybatisplus.core.conditions.Wrapper<InspTask>> captor =
                ArgumentCaptor.forClass(com.baomidou.mybatisplus.core.conditions.Wrapper.class);
        verify(taskMapper).selectList(captor.capture());
        String sql = captor.getValue().getSqlSegment();
        assertTrue(sql.contains("object_type"));
        assertTrue(sql.contains("object_id"));
        assertTrue(sql.contains("task_status"));
        assertTrue(sql.contains("assignee_id"));
        @SuppressWarnings("unchecked")
        Map<String, Object> object = (Map<String, Object>) result.get("object");
        assertEquals("LOCATION", object.get("objectType"));
        assertEquals("一号车间", object.get("name"));
        assertEquals("一号路 1 号", object.get("address"));
        assertEquals("李四", object.get("managerName"));
        assertTrue(((List<?>) result.get("tasks")).isEmpty());
        assertFalse(result.containsKey("detail"));
    }

    @Test
    void scanDetailIncludesSelectedTaskDetailWhenTaskBelongsToObject() {
        setOperator(7L);
        when(objectPort.requireObjectByCode("EQUIPMENT", "EQ-001")).thenReturn(equipment());
        when(taskMapper.selectList(any())).thenReturn(List.of(
                task(101L, "PENDING", 7L, LocalDateTime.of(2026, 12, 21, 9, 0)),
                task(102L, "IN_PROGRESS", null, LocalDateTime.of(2026, 12, 22, 9, 0))));
        Map<String, Object> detail = Map.of("task", task(102L, "IN_PROGRESS", null, null));
        when(taskService.taskDetail(102L)).thenReturn(detail);

        Map<String, Object> result = service.scanDetail("EQUIPMENT", "EQ-001", 102L);

        assertEquals(detail, result.get("detail"));
        verify(taskService).taskDetail(102L);
    }

    @Test
    void scanDetailAutoLoadsSingleTaskDetail() {
        setOperator(7L);
        when(objectPort.requireObjectByCode("EQUIPMENT", "EQ-001")).thenReturn(equipment());
        when(taskMapper.selectList(any())).thenReturn(List.of(task(101L, "PENDING", null, null)));
        Map<String, Object> detail = Map.of("task", task(101L, "PENDING", null, null));
        when(taskService.taskDetail(101L)).thenReturn(detail);

        Map<String, Object> result = service.scanDetail("EQUIPMENT", "EQ-001", null);

        assertEquals(detail, result.get("detail"));
        verify(taskService).taskDetail(101L);
    }

    @Test
    void scanDetailRejectsTaskOutsideScannedObjectOrCurrentOperator() {
        setOperator(7L);
        when(objectPort.requireObjectByCode("EQUIPMENT", "EQ-001")).thenReturn(equipment());
        when(taskMapper.selectList(any())).thenReturn(List.of(task(101L, "PENDING", 7L, null)));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.scanDetail("EQUIPMENT", "EQ-001", 999L));

        assertEquals("任务不属于当前扫码对象或当前用户无权执行：999", ex.getMessage());
        verify(taskService, never()).taskDetail(anyLong());
    }

    private InspObjectRow equipment() {
        InspObjectRow row = new InspObjectRow();
        row.setId(20L);
        row.setCode("EQ-001");
        row.setName("冲床");
        row.setStatus("RUNNING");
        row.setAssetCode("AST-001");
        row.setCategory("成型设备");
        row.setModel("P60T-1");
        row.setLocationName("一号车间");
        row.setLineName("一号产线");
        row.setResponsiblePerson("张三");
        return row;
    }

    private InspObjectRow location() {
        InspObjectRow row = new InspObjectRow();
        row.setId(10L);
        row.setCode("LOC-001");
        row.setName("一号车间");
        row.setStatus("ENABLED");
        row.setAddress("一号路 1 号");
        row.setManagerName("李四");
        return row;
    }

    private InspTask task(Long id, String status, Long assigneeId, LocalDateTime dueAt) {
        InspTask task = new InspTask();
        task.setId(id);
        task.setTaskCode("TK-" + id);
        task.setBusinessDomain("EAM");
        task.setItemUsage("INSPECTION");
        task.setTaskStatus(status);
        task.setObjectType("EQUIPMENT");
        task.setObjectId(20L);
        task.setObjectCodeSnapshot("EQ-001");
        task.setObjectNameSnapshot("冲床");
        task.setScheduledDate(LocalDate.of(2026, 12, 20));
        task.setScheduledAt(LocalDateTime.of(2026, 12, 20, 9, 0));
        task.setDueAt(dueAt);
        task.setAssigneeId(assigneeId);
        task.setAssigneeNameSnapshot(assigneeId == null ? null : "执行人");
        task.setIsOverdue(0);
        return task;
    }
}
