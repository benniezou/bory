package com.bory.gad.eam.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.gad.asset.domain.AssetInfo;
import com.bory.gad.asset.mapper.AssetInfoMapper;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.gad.eam.domain.EamEquipment;
import com.bory.gad.eam.domain.EamMaintenanceTask;
import com.bory.gad.eam.domain.dto.EamMaintenanceCompleteDTO;
import com.bory.gad.eam.mapper.EamEquipmentMapper;
import com.bory.gad.eam.mapper.EamMaintenanceTaskMapper;
import com.bory.gad.eam.service.IEamEquipmentService;
import com.bory.gad.eam.service.IEamMaintenanceTaskService;
import com.bory.system.number.service.BusinessNumberService;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Collections;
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

    private static final String EQUIP_MAINTENANCE = "MAINTENANCE";
    private static final String EQUIP_SCRAPPED = "SCRAPPED";

    /** 工时列 decimal(6,2) 上限 */
    private static final BigDecimal MAX_WORK_HOURS = new BigDecimal("9999.99");

    @Autowired
    private EamMaintenanceTaskMapper taskMapper;

    @Autowired
    private EamEquipmentMapper equipmentMapper;

    @Autowired
    private AssetInfoMapper assetInfoMapper;

    @Autowired
    private IEamEquipmentService equipmentService;

    @Autowired
    private BusinessNumberService businessNumberService;

    @Override
    public IPage<EamMaintenanceTask> pageEamMaintenanceTaskList(Page<EamMaintenanceTask> page, EamMaintenanceTask query)
    {
        IPage<EamMaintenanceTask> result = taskMapper.selectPage(page, buildQueryWrapper(query));
        result.getRecords().forEach(this::fillOverdue);
        return result;
    }

    @Override
    public EamMaintenanceTask selectById(Long id)
    {
        EamMaintenanceTask task = taskMapper.selectById(id);
        if (task != null)
        {
            fillOverdue(task);
        }
        return task;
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
        // 继承设备归属维度，否则后续按公司/工厂统计全部落入默认值
        task.setCompanyId(equipment.getCompanyId());
        task.setFactoryId(equipment.getFactoryId());
        task.setPlantCode(equipment.getPlantCode());
        task.setStatus(STATUS_SCHEDULED);
        if (task.getWorkHours() == null)
        {
            task.setWorkHours(BigDecimal.ZERO);
        }
        else
        {
            task.setWorkHours(normalizeWorkHours(task.getWorkHours()));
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
        // @Version 乐观锁：并发下他方已推进版本/状态时 0 行，显式报错避免静默覆盖
        OptimisticLockUtils.checkUpdated(taskMapper.updateById(existing), "保养任务");
        return 1;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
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
        ensureEquipmentNotScrapped(task.getEquipId(), "执行");
        // 同设备串行：先完工的会把设备回写状态，并行执行会与仍执行中的任务分裂
        Long executing = taskMapper.selectCount(new LambdaQueryWrapper<EamMaintenanceTask>()
                .eq(EamMaintenanceTask::getEquipId, task.getEquipId())
                .eq(EamMaintenanceTask::getStatus, STATUS_EXECUTING)
                .ne(EamMaintenanceTask::getId, task.getId()));
        if (executing != null && executing > 0)
        {
            throw new ServiceException("该设备已有执行中的保养任务，请先完工");
        }
        int rows = taskMapper.update(null, new LambdaUpdateWrapper<EamMaintenanceTask>()
                .eq(EamMaintenanceTask::getId, task.getId())
                .eq(EamMaintenanceTask::getStatus, STATUS_SCHEDULED)
                .set(EamMaintenanceTask::getStatus, STATUS_EXECUTING));
        if (rows <= 0)
        {
            throw new ServiceException("保养任务状态已变更，请刷新后重试");
        }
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
        // 报废设备不拦完工收尾：spec §6 仅禁止「新建」，执行中任务需可结束；
        // restoreEquipStatus 对 SCRAPPED 已静默跳过，不会错误回写设备状态
        LocalDateTime finishTime = dto != null && dto.getActualFinishTime() != null
                ? dto.getActualFinishTime() : LocalDateTime.now();
        BigDecimal workHours = dto == null || dto.getWorkHours() == null
                ? null : normalizeWorkHours(dto.getWorkHours());
        int rows = taskMapper.update(null, new LambdaUpdateWrapper<EamMaintenanceTask>()
                .eq(EamMaintenanceTask::getId, task.getId())
                .eq(EamMaintenanceTask::getStatus, STATUS_EXECUTING)
                .set(EamMaintenanceTask::getStatus, STATUS_COMPLETED)
                .set(EamMaintenanceTask::getActualFinishTime, finishTime)
                .set(workHours != null, EamMaintenanceTask::getWorkHours, workHours)
                .set(dto != null && dto.getRemark() != null, EamMaintenanceTask::getRemark,
                        dto == null ? null : dto.getRemark()));
        if (rows <= 0)
        {
            throw new ServiceException("保养任务状态已变更，请刷新后重试");
        }
        restoreEquipStatus(task.getEquipId());
    }

    /** 列表查询条件（分页查询使用） */
    private LambdaQueryWrapper<EamMaintenanceTask> buildQueryWrapper(EamMaintenanceTask query)
    {
        EamMaintenanceTask cond = query == null ? new EamMaintenanceTask() : query;
        String taskNo = escapeLike(cond.getTaskNo());
        String equipCode = escapeLike(cond.getEquipCode());
        String equipName = escapeLike(cond.getEquipName());
        return new LambdaQueryWrapper<EamMaintenanceTask>()
                .eq(cond.getEquipId() != null, EamMaintenanceTask::getEquipId, cond.getEquipId())
                .like(taskNo != null, EamMaintenanceTask::getTaskNo, taskNo)
                .like(equipCode != null, EamMaintenanceTask::getEquipCode, equipCode)
                .like(equipName != null, EamMaintenanceTask::getEquipName, equipName)
                .eq(StringUtils.hasText(cond.getLevel()), EamMaintenanceTask::getLevel, cond.getLevel())
                .eq(StringUtils.hasText(cond.getStatus()), EamMaintenanceTask::getStatus, cond.getStatus())
                .ge(cond.getBeginPlanDate() != null, EamMaintenanceTask::getPlanDate, cond.getBeginPlanDate())
                .le(cond.getEndPlanDate() != null, EamMaintenanceTask::getPlanDate, cond.getEndPlanDate())
                // id 兜底：plan_date 同日多行时保证跨页顺序稳定，避免重复/漏行
                .orderByAsc(EamMaintenanceTask::getPlanDate)
                .orderByAsc(EamMaintenanceTask::getId);
    }

    /** 列表/详情统一的逾期口径：未完工且计划日期早于今天（当天不算逾期） */
    private void fillOverdue(EamMaintenanceTask task)
    {
        task.setOverdue(!STATUS_COMPLETED.equals(task.getStatus())
                && task.getPlanDate() != null && task.getPlanDate().isBefore(LocalDate.now()));
    }

    /** 工时对齐 decimal(6,2)：非负、不超上限、四舍五入到两位 */
    private BigDecimal normalizeWorkHours(BigDecimal workHours)
    {
        if (workHours.compareTo(BigDecimal.ZERO) < 0)
        {
            throw new ServiceException("工时不能为负数");
        }
        BigDecimal normalized = workHours.setScale(2, RoundingMode.HALF_UP);
        if (normalized.compareTo(MAX_WORK_HOURS) > 0)
        {
            throw new ServiceException("工时不能超过 " + MAX_WORK_HOURS);
        }
        return normalized;
    }

    /** 报废设备拒绝开始：与校准、点检同口径（spec §6 禁止对报废设备新建/开始保养） */
    private void ensureEquipmentNotScrapped(Long equipId, String action)
    {
        EamEquipment equipment = equipId == null ? null : equipmentMapper.selectById(equipId);
        if (equipment != null && EQUIP_SCRAPPED.equals(equipment.getStatus()))
        {
            throw new ServiceException("设备已报废，不能" + action + "保养任务");
        }
    }

    /** 开始执行时设备置保养中（报废设备不参与） */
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

    /** 完工复位：按来源资产当前状态重算（IDLE→STANDBY、REPAIRING→REPAIRING、其余→RUNNING），不无脑置运行 */
    private void restoreEquipStatus(Long equipId)
    {
        EamEquipment equipment = equipId == null ? null : equipmentMapper.selectById(equipId);
        if (equipment == null || EQUIP_SCRAPPED.equals(equipment.getStatus()))
        {
            return;
        }
        AssetInfo asset = equipment.getAssetId() == null ? null
                : assetInfoMapper.selectById(equipment.getAssetId());
        if (asset == null || EQUIP_SCRAPPED.equals(asset.getAssetStatus()))
        {
            return;
        }
        equipment.setStatus(equipmentService.mapStatus(asset.getAssetStatus()));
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

