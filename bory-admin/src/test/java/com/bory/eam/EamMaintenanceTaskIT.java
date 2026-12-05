package com.bory.eam;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.bory.asset.domain.AssetInfo;
import com.bory.common.exception.ServiceException;
import com.bory.eam.domain.EamEquipment;
import com.bory.eam.domain.EamMaintenanceTask;
import com.bory.eam.domain.dto.EamMaintenanceCompleteDTO;
import com.bory.eam.mapper.EamMaintenanceTaskMapper;
import com.bory.eam.service.IEamMaintenanceTaskService;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/**
 * 保养任务状态机与逾期验证（T10）：SCHEDULED → EXECUTING → COMPLETED，设备状态联动。
 *
 * @author bory
 * @date 2026-12-05
 */
class EamMaintenanceTaskIT extends AbstractEamIT
{
    @Autowired private IEamMaintenanceTaskService taskService;
    @Autowired private EamMaintenanceTaskMapper taskMapper;

    @Test
    @DisplayName("任务全生命周期：发号/计划→执行（设备保养中）→完工（设备恢复运行）")
    void lifecycle_shouldTransitAndSyncEquipmentStatus()
    {
        EamEquipment equipment = equipmentFor("EAM-PM-IT-001");

        EamMaintenanceTask task = newTask(equipment.getId(), LocalDate.now().plusDays(7));
        taskService.insertEamMaintenanceTask(task);

        assertTrue(task.getTaskNo().matches("PM\\d{11}"),
                "任务号应为 PM+yyyyMM+5位流水，实际: " + task.getTaskNo());
        assertEquals("SCHEDULED", task.getStatus());
        assertEquals(equipment.getEquipCode(), task.getEquipCode(), "应快照设备编码");
        assertEquals(equipment.getAssetName(), task.getEquipName(), "应快照设备名称");

        taskService.startTask(task.getId());
        assertEquals("EXECUTING", taskMapper.selectById(task.getId()).getStatus());
        assertEquals("MAINTENANCE", equipmentMapper.selectById(equipment.getId()).getStatus(),
                "开始执行后设备应置保养中");

        EamMaintenanceCompleteDTO dto = new EamMaintenanceCompleteDTO();
        dto.setActualFinishTime(LocalDateTime.now());
        dto.setWorkHours(new BigDecimal("2.5"));
        taskService.completeTask(task.getId(), dto);

        EamMaintenanceTask done = taskMapper.selectById(task.getId());
        assertEquals("COMPLETED", done.getStatus());
        assertEquals(0, new BigDecimal("2.5").compareTo(done.getWorkHours()));
        assertTrue(done.getActualFinishTime() != null);
        assertEquals("RUNNING", equipmentMapper.selectById(equipment.getId()).getStatus(),
                "完工后设备应恢复运行");
    }

    @Test
    @DisplayName("逾期计算：未完工且计划日期已过为逾期，完工后不再逾期")
    void overdue_shouldBeComputedForUnfinishedPastTask()
    {
        EamEquipment equipment = equipmentFor("EAM-PM-IT-002");

        EamMaintenanceTask task = newTask(equipment.getId(), LocalDate.now().minusDays(3));
        taskService.insertEamMaintenanceTask(task);

        EamMaintenanceTask query = new EamMaintenanceTask();
        query.setEquipId(equipment.getId());
        EamMaintenanceTask found = taskService.selectEamMaintenanceTaskList(query).stream()
                .filter(t -> t.getId().equals(task.getId())).findFirst().orElse(null);
        assertTrue(found != null && Boolean.TRUE.equals(found.getOverdue()),
                "未完工且计划日期已过应标记逾期");

        taskService.startTask(task.getId());
        taskService.completeTask(task.getId(), new EamMaintenanceCompleteDTO());
        List<EamMaintenanceTask> after = taskService.selectEamMaintenanceTaskList(query);
        EamMaintenanceTask done = after.stream()
                .filter(t -> t.getId().equals(task.getId())).findFirst().orElse(null);
        assertTrue(done != null && Boolean.FALSE.equals(done.getOverdue()),
                "完工任务不再逾期");
    }

    @Test
    @DisplayName("删除守卫：仅计划中任务可删，执行中拒绝")
    void delete_shouldOnlyAllowScheduled()
    {
        EamEquipment equipment = equipmentFor("EAM-PM-IT-003");

        EamMaintenanceTask executing = newTask(equipment.getId(), LocalDate.now().plusDays(1));
        taskService.insertEamMaintenanceTask(executing);
        taskService.startTask(executing.getId());
        assertThrows(ServiceException.class,
                () -> taskService.deleteEamMaintenanceTaskByIds(new Long[] { executing.getId() }),
                "执行中任务不允许删除");

        EamMaintenanceTask scheduled = newTask(equipment.getId(), LocalDate.now().plusDays(2));
        taskService.insertEamMaintenanceTask(scheduled);
        taskService.deleteEamMaintenanceTaskByIds(new Long[] { scheduled.getId() });
        assertNull(taskMapper.selectById(scheduled.getId()), "计划中任务应删除成功（逻辑删除）");
    }

    private EamEquipment equipmentFor(String assetCode)
    {
        AssetInfo asset = newAsset(assetCode, "IN_USE");
        equipmentService.importEquipments(List.of(asset.getId()));
        return equipmentMapper.selectOne(new LambdaQueryWrapper<EamEquipment>()
                .eq(EamEquipment::getAssetId, asset.getId()));
    }

    private EamMaintenanceTask newTask(Long equipId, LocalDate planDate)
    {
        EamMaintenanceTask task = new EamMaintenanceTask();
        task.setEquipId(equipId);
        task.setLevel("LEVEL_1");
        task.setPlanDate(planDate);
        task.setExecutor("张工");
        return task;
    }
}
