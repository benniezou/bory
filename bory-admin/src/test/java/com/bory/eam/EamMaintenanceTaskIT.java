package com.bory.eam;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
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
        EamMaintenanceTask found = taskService.pageEamMaintenanceTaskList(new Page<>(1, 100), query)
                .getRecords().stream()
                .filter(t -> t.getId().equals(task.getId())).findFirst().orElse(null);
        assertTrue(found != null && Boolean.TRUE.equals(found.getOverdue()),
                "未完工且计划日期已过应标记逾期");
        assertTrue(Boolean.TRUE.equals(taskService.selectById(task.getId()).getOverdue()),
                "详情口径应与列表一致");

        taskService.startTask(task.getId());
        taskService.completeTask(task.getId(), new EamMaintenanceCompleteDTO());
        List<EamMaintenanceTask> after = taskService.pageEamMaintenanceTaskList(new Page<>(1, 100), query)
                .getRecords();
        EamMaintenanceTask done = after.stream()
                .filter(t -> t.getId().equals(task.getId())).findFirst().orElse(null);
        assertTrue(done != null && Boolean.FALSE.equals(done.getOverdue()),
                "完工任务不再逾期");
    }

    @Test
    @DisplayName("完工复位：资产闲置设备应回到待机而非运行，不跨域污染")
    void complete_shouldRestoreStandbyForIdleAsset()
    {
        EamEquipment equipment = equipmentFor("EAM-PM-IT-005", "IDLE");
        assertEquals("STANDBY", equipment.getStatus(), "闲置资产引入设备应为待机");

        EamMaintenanceTask task = newTask(equipment.getId(), LocalDate.now());
        taskService.insertEamMaintenanceTask(task);
        taskService.startTask(task.getId());
        assertEquals("MAINTENANCE", equipmentMapper.selectById(equipment.getId()).getStatus());

        taskService.completeTask(task.getId(), new EamMaintenanceCompleteDTO());
        assertEquals("STANDBY", equipmentMapper.selectById(equipment.getId()).getStatus(),
                "完工应按资产状态回置待机而非运行");
    }

    @Test
    @DisplayName("同设备串行：已有执行中任务时另一任务不可开始")
    void startTask_shouldRejectWhenAnotherTaskExecutingOnSameEquipment()
    {
        EamEquipment equipment = equipmentFor("EAM-PM-IT-006");

        EamMaintenanceTask first = newTask(equipment.getId(), LocalDate.now());
        taskService.insertEamMaintenanceTask(first);
        taskService.startTask(first.getId());

        EamMaintenanceTask second = newTask(equipment.getId(), LocalDate.now().plusDays(1));
        taskService.insertEamMaintenanceTask(second);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> taskService.startTask(second.getId()));
        assertTrue(ex.getMessage().contains("执行中"), "应提示已有执行中任务");

        // 首单完工后次单可正常开始
        taskService.completeTask(first.getId(), new EamMaintenanceCompleteDTO());
        taskService.startTask(second.getId());
        assertEquals("EXECUTING", taskMapper.selectById(second.getId()).getStatus());
    }

    @Test
    @DisplayName("工时校验：负数与超上限拒绝")
    void workHours_shouldBeValidated()
    {
        EamEquipment equipment = equipmentFor("EAM-PM-IT-007");
        EamMaintenanceTask negative = newTask(equipment.getId(), LocalDate.now());
        negative.setWorkHours(new BigDecimal("-1"));
        assertThrows(ServiceException.class, () -> taskService.insertEamMaintenanceTask(negative));

        EamMaintenanceTask task = newTask(equipment.getId(), LocalDate.now());
        taskService.insertEamMaintenanceTask(task);
        taskService.startTask(task.getId());
        EamMaintenanceCompleteDTO dto = new EamMaintenanceCompleteDTO();
        dto.setWorkHours(new BigDecimal("10000"));
        assertThrows(ServiceException.class, () -> taskService.completeTask(task.getId(), dto));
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

    @Test
    @DisplayName("列表查询：任务号/设备名称模糊过滤生效")
    void pageQuery_shouldFilterByTaskNoAndEquipName()
    {
        EamEquipment equipment = equipmentFor("EAM-PM-IT-008");
        EamMaintenanceTask task = newTask(equipment.getId(), LocalDate.now().plusDays(1));
        taskService.insertEamMaintenanceTask(task);

        // 任务号去前缀模糊匹配，验证 like 语义
        EamMaintenanceTask byTaskNo = new EamMaintenanceTask();
        byTaskNo.setTaskNo(task.getTaskNo().substring(2));
        List<EamMaintenanceTask> taskNoHits = taskService
                .pageEamMaintenanceTaskList(new Page<>(1, 100), byTaskNo).getRecords();
        assertTrue(taskNoHits.stream().anyMatch(t -> t.getId().equals(task.getId())), "任务号模糊过滤应命中本测试任务");
        assertTrue(taskNoHits.stream().allMatch(t -> t.getTaskNo().contains(byTaskNo.getTaskNo())),
                "任务号模糊过滤应只返回匹配记录");

        EamMaintenanceTask byEquipName = new EamMaintenanceTask();
        byEquipName.setEquipName(equipment.getAssetName());
        List<EamMaintenanceTask> nameHits = taskService
                .pageEamMaintenanceTaskList(new Page<>(1, 100), byEquipName).getRecords();
        assertTrue(nameHits.stream().anyMatch(t -> t.getId().equals(task.getId())), "设备名称过滤应命中本测试任务");
        assertTrue(nameHits.stream().allMatch(t -> t.getEquipName().contains(byEquipName.getEquipName())),
                "设备名称模糊过滤应只返回匹配记录");
    }

    private EamEquipment equipmentFor(String assetCode)
    {
        return equipmentFor(assetCode, "IN_USE");
    }

    private EamEquipment equipmentFor(String assetCode, String assetStatus)
    {
        AssetInfo asset = newAsset(assetCode, assetStatus);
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
