package com.bory.eam.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.bory.common.exception.ServiceException;
import com.bory.eam.domain.EamEquipment;
import com.bory.eam.domain.EamMaintenanceTask;
import com.bory.eam.domain.dto.EamMaintenanceCompleteDTO;
import com.bory.eam.mapper.EamEquipmentMapper;
import com.bory.eam.mapper.EamMaintenanceTaskMapper;
import com.bory.eam.service.IEamMaintenanceTaskService;
import com.bory.system.number.service.BusinessNumberService;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

/**
 * 设备保养任务服务实现：状态机 SCHEDULED → EXECUTING → COMPLETED，
 * 执行/完工联动设备状态（MAINTENANCE ↔ RUNNING），逾期按计划日期实时计算。
 *
 * @author bory
 * @date 2026-12-05
 */
@Service
public class EamMaintenanceTaskServiceImpl implements IEamMaintenanceTaskService
{
    /** 任务号编码规则（PM+yyyyMM+5位流水） */
    private static final String RULE_CODE_MAINTENANCE = "EAM_MAINTENANCE";

    private static final String STATUS_SCHEDULED = "SCHEDULED";
    private static final String STATUS_EXECUTING = "EXECUTING";
    private static final String STATUS_COMPLETED = "COMPLETED";

    private static final String EQUIP_RUNNING = "RUNNING";
    private static final String EQUIP_MAINTENANCE = "MAINTENANCE";
    private static final String EQUIP_SCRAPPED = "SCRAPPED";

    @Autowired
    private EamMaintenanceTaskMapper taskMapper;

    @Autowired
    private EamEquipmentMapper equipmentMapper;

    @Autowired
    private BusinessNumberService businessNumberService;

    @Override
    public List<EamMaintenanceTask> selectEamMaintenanceTaskList(EamMaintenanceTask query)
    {
        EamMaintenanceTask cond = query == null ? new EamMaintenanceTask() : query;
        String equipCode = escapeLike(cond.getEquipCode());
        LambdaQueryWrapper<EamMaintenanceTask> wrapper = new LambdaQueryWrapper<EamMaintenanceTask>()
                .eq(cond.getEquipId() != null, EamMaintenanceTask::getEquipId, cond.getEquipId())
                .like(equipCode != null, EamMaintenanceTask::getEquipCode, equipCode)
                .eq(StringUtils.hasText(cond.getLevel()), EamMaintenanceTask::getLevel, cond.getLevel())
                .eq(StringUtils.hasText(cond.getStatus()), EamMaintenanceTask::getStatus, cond.getStatus())
                .ge(cond.getBeginPlanDate() != null, EamMaintenanceTask::getPlanDate, cond.getBeginPlanDate())
                .le(cond.getEndPlanDate() != null, EamMaintenanceTask::getPlanDate, cond.getEndPlanDate())
                .orderByAsc(EamMaintenanceTask::getPlanDate);
        List<EamMaintenanceTask> list = taskMapper.selectList(wrapper);
        LocalDate today = LocalDate.now();
        list.forEach(t -> t.setOverdue(!STATUS_COMPLETED.equals(t.getStatus())
                && t.getPlanDate() != null && t.getPlanDate().isBefore(today)));
        return list;
    }

    @Override
    public EamMaintenanceTask selectById(Long id)
    {
        return taskMapper.selectById(id);
    }

    @Override
    public int insertEamMaintenanceTask(EamMaintenanceTask task)
    {
        if (task == null || task.getEquipId() == null)
        {
            throw new ServiceException("设备不能为空");
        }
        if (!StringUtils.hasText(task.getLevel()))
        {
            throw new ServiceException("保养级别不能为空");
        }
        if (task.getPlanDate() == null)
        {
            throw new ServiceException("计划保养日期不能为空");
        }
        EamEquipment equipment = equipmentMapper.selectById(task.getEquipId());
        if (equipment == null)
        {
            throw new ServiceException("设备不存在: " + task.getEquipId());
        }
        if (EQUIP_SCRAPPED.equals(equipment.getStatus()))
        {
            throw new ServiceException("设备已报废，不能新建保养任务");
        }
        task.setTaskNo(businessNumberService.generate(RULE_CODE_MAINTENANCE, Collections.emptyMap()));
        task.setEquipCode(equipment.getEquipCode());
        task.setEquipName(equipment.getAssetName());
        task.setStatus(STATUS_SCHEDULED);
        if (task.getWorkHours() == null)
        {
            task.setWorkHours(BigDecimal.ZERO);
        }
        return taskMapper.insert(task);
    }

    @Override
    public int updateEamMaintenanceTask(EamMaintenanceTask task)
    {
        if (task == null || task.getId() == null)
        {
            throw new ServiceException("保养任务ID不能为空");
        }
        EamMaintenanceTask existing = taskMapper.selectById(task.getId());
        if (existing == null)
        {
            throw new ServiceException("保养任务不存在: " + task.getId());
        }
        if (STATUS_COMPLETED.equals(existing.getStatus()) && task.getPlanDate() != null
                && !task.getPlanDate().equals(existing.getPlanDate()))
        {
            throw new ServiceException("已完工任务不能修改计划日期");
        }
        existing.setLevel(task.getLevel());
        existing.setPlanDate(task.getPlanDate());
        existing.setExecutor(task.getExecutor());
        existing.setChecklistSummary(task.getChecklistSummary());
        existing.setRemark(task.getRemark());
        return taskMapper.updateById(existing);
    }

    @Override
    public int deleteEamMaintenanceTaskByIds(Long[] ids)
    {
        if (ids == null || ids.length == 0)
        {
            throw new ServiceException("待删除保养任务ID不能为空");
        }
        for (Long id : ids)
        {
            EamMaintenanceTask task = taskMapper.selectById(id);
            if (task != null && !STATUS_SCHEDULED.equals(task.getStatus()))
            {
                throw new ServiceException("仅计划中的保养任务可删除: " + task.getTaskNo());
            }
        }
        return taskMapper.deleteBatchIds(Arrays.asList(ids));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void startTask(Long id)
    {
        EamMaintenanceTask task = taskMapper.selectById(id);
        if (task == null)
        {
            throw new ServiceException("保养任务不存在: " + id);
        }
        if (!STATUS_SCHEDULED.equals(task.getStatus()))
        {
            throw new ServiceException("仅计划中的任务可开始执行");
        }
        task.setStatus(STATUS_EXECUTING);
        taskMapper.updateById(task);
        updateEquipStatus(task.getEquipId(), EQUIP_MAINTENANCE);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void completeTask(Long id, EamMaintenanceCompleteDTO dto)
    {
        EamMaintenanceTask task = taskMapper.selectById(id);
        if (task == null)
        {
            throw new ServiceException("保养任务不存在: " + id);
        }
        if (!STATUS_EXECUTING.equals(task.getStatus()))
        {
            throw new ServiceException("仅执行中的任务可完工");
        }
        task.setStatus(STATUS_COMPLETED);
        task.setActualFinishTime(dto != null && dto.getActualFinishTime() != null
                ? dto.getActualFinishTime() : LocalDateTime.now());
        if (dto != null && dto.getWorkHours() != null)
        {
            task.setWorkHours(dto.getWorkHours());
        }
        if (dto != null && dto.getRemark() != null)
        {
            task.setRemark(dto.getRemark());
        }
        taskMapper.updateById(task);
        updateEquipStatus(task.getEquipId(), EQUIP_RUNNING);
    }

    /** 联动设备状态：报废设备不参与（避免把已报废设备拉回运行态） */
    private void updateEquipStatus(Long equipId, String status)
    {
        EamEquipment equipment = equipId == null ? null : equipmentMapper.selectById(equipId);
        if (equipment == null || EQUIP_SCRAPPED.equals(equipment.getStatus()))
        {
            return;
        }
        equipment.setStatus(status);
        equipmentMapper.updateById(equipment);
    }

    /** LIKE 通配符转义，避免用户输入 %/_ 被当通配符 */
    private String escapeLike(String keyword)
    {
        if (keyword == null)
        {
            return null;
        }
        String trimmed = keyword.trim();
        if (trimmed.isEmpty())
        {
            return null;
        }
        return trimmed.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }
}

