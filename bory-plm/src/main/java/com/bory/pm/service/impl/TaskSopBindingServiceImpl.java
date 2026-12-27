package com.bory.pm.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.common.utils.SecurityUtils;
import com.bory.pm.constant.ProjectConstants;
import com.bory.pm.domain.ProjectTask;
import com.bory.pm.domain.TaskSopBinding;
import com.bory.pm.domain.dto.TaskSopBindDTO;
import com.bory.pm.domain.dto.TaskSopFreezeDTO;
import com.bory.pm.domain.dto.TaskSopSupersedeDTO;
import com.bory.pm.mapper.ProjectTaskMapper;
import com.bory.pm.mapper.TaskSopBindingMapper;
import com.bory.pm.service.IProjectService;
import com.bory.pm.service.ITaskSopBindingService;
import com.bory.pm.service.SopReferenceReader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 任务-SOP 版本绑定服务实现（pm-spec §1.2/§8.3）
 *
 * @author bory
 * @date 2026-12-27
 */
@Service
public class TaskSopBindingServiceImpl implements ITaskSopBindingService
{
    private static final Logger log = LoggerFactory.getLogger(TaskSopBindingServiceImpl.class);

    private final TaskSopBindingMapper bindingMapper;
    private final ProjectTaskMapper taskMapper;
    private final IProjectService projectService;
    private final SopReferenceReader sopReferenceReader;

    public TaskSopBindingServiceImpl(TaskSopBindingMapper bindingMapper,
                                       ProjectTaskMapper taskMapper,
                                       IProjectService projectService,
                                       SopReferenceReader sopReferenceReader)
    {
        this.bindingMapper = bindingMapper;
        this.taskMapper = taskMapper;
        this.projectService = projectService;
        this.sopReferenceReader = sopReferenceReader;
    }

    @Override
    public List<TaskSopBinding> listActiveBindings(Long taskId)
    {
        requireTaskRead(taskId);
        LambdaQueryWrapper<TaskSopBinding> wrapper = Wrappers.lambdaQuery();
        wrapper.eq(TaskSopBinding::getTaskId, taskId)
                .eq(TaskSopBinding::getBindingStatus, ProjectConstants.BINDING_ACTIVE)
                .orderByDesc(TaskSopBinding::getGmtCreate);
        return bindingMapper.selectList(wrapper);
    }

    @Override
    public List<TaskSopBinding> listBindings(Long taskId)
    {
        requireTaskRead(taskId);
        LambdaQueryWrapper<TaskSopBinding> wrapper = Wrappers.lambdaQuery();
        wrapper.eq(TaskSopBinding::getTaskId, taskId)
                .orderByDesc(TaskSopBinding::getGmtCreate)
                .orderByDesc(TaskSopBinding::getId);
        return bindingMapper.selectList(wrapper);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long bind(Long taskId, TaskSopBindDTO dto)
    {
        if (dto == null || dto.getSopId() == null)
        {
            throw new ServiceException("SOP ID不能为空");
        }
        requireEditableTask(taskId);
        LambdaQueryWrapper<TaskSopBinding> dup = Wrappers.lambdaQuery();
        dup.eq(TaskSopBinding::getTaskId, taskId)
                .eq(TaskSopBinding::getSopId, dto.getSopId())
                .eq(TaskSopBinding::getBindingStatus, ProjectConstants.BINDING_ACTIVE);
        if (bindingMapper.selectCount(dup) > 0)
        {
            throw new ServiceException("该任务已绑定此 SOP（有效期内唯一，换 SOP 请先释放或走换版留痕）");
        }
        // 悬空不修：bory-sop 未落地时返回 UNKNOWN，仅登记日志不阻断（§2.1）
        SopReferenceReader.Result ref = sopReferenceReader.inspect(dto.getSopId(), dto.getSopVersionId());
        if (ref != SopReferenceReader.Result.OK)
        {
            log.warn("任务-SOP 绑定登记关联异常（不阻断）：taskId={} sopId={} result={}",
                    taskId, dto.getSopId(), ref);
        }
        TaskSopBinding binding = new TaskSopBinding();
        binding.setTaskId(taskId);
        binding.setSopId(dto.getSopId());
        // 锁版时机=基线冻结而非任务创建（68A §91）：绑定期允许传入，但以 freezeBaseline 为准写入
        binding.setSopVersionId(dto.getSopVersionId());
        binding.setBindingPurpose(StringUtils.hasText(dto.getBindingPurpose())
                ? dto.getBindingPurpose() : "EXECUTE");
        binding.setRequiredFlag(dto.getRequiredFlag() == null ? 1 : dto.getRequiredFlag());
        binding.setAckRequired(dto.getAckRequired() == null ? 0 : dto.getAckRequired());
        binding.setBindingReason(dto.getBindingReason());
        binding.setBindingStatus(ProjectConstants.BINDING_ACTIVE);
        try
        {
            bindingMapper.insert(binding);
        }
        catch (DuplicateKeyException e)
        {
            throw new ServiceException("该任务已绑定此 SOP（生成列唯一键 active_binding_key 冲突）");
        }
        return binding.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean release(Long bindingId, String reason)
    {
        TaskSopBinding binding = requireBinding(bindingId);
        projectService.requireEditableProject(requireTask(binding.getTaskId()).getProjectId());
        if (!ProjectConstants.BINDING_ACTIVE.equals(binding.getBindingStatus()))
        {
            throw new ServiceException("仅 ACTIVE 绑定可以释放，当前状态：" + binding.getBindingStatus());
        }
        binding.setBindingStatus(ProjectConstants.BINDING_RELEASED);
        appendReason(binding, "RELEASED：" + (StringUtils.hasText(reason) ? reason.trim() : "无说明"));
        int rows = bindingMapper.updateById(binding);
        OptimisticLockUtils.checkUpdated(rows, "任务SOP绑定");
        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long supersede(Long bindingId, TaskSopSupersedeDTO dto)
    {
        if (dto == null || !StringUtils.hasText(dto.getReason()))
        {
            throw new ServiceException("换版原因不能为空（禁静默改 sop_version_id，必须留痕）");
        }
        if (dto.getNewSopVersionId() == null && dto.getNewSopId() == null)
        {
            throw new ServiceException("换版必须提供新 SOP 版本ID或新 SOP 主档ID");
        }
        TaskSopBinding old = requireBinding(bindingId);
        projectService.requireEditableProject(requireTask(old.getTaskId()).getProjectId());
        if (!ProjectConstants.BINDING_ACTIVE.equals(old.getBindingStatus()))
        {
            throw new ServiceException("仅 ACTIVE 绑定可以换版，当前状态：" + old.getBindingStatus());
        }
        Long newSopId = dto.getNewSopId() == null ? old.getSopId() : dto.getNewSopId();
        // 旧行置 SUPERSEDED（留痕），不得静默修改其 sop_version_id
        old.setBindingStatus(ProjectConstants.BINDING_SUPERSEDED);
        appendReason(old, "SUPERSEDED→版本换版留痕：" + dto.getReason().trim());
        int rows = bindingMapper.updateById(old);
        OptimisticLockUtils.checkUpdated(rows, "任务SOP绑定换版");

        TaskSopBinding next = new TaskSopBinding();
        next.setTaskId(old.getTaskId());
        next.setSopId(newSopId);
        next.setSopVersionId(dto.getNewSopVersionId());
        next.setBindingPurpose(old.getBindingPurpose());
        next.setRequiredFlag(old.getRequiredFlag());
        next.setAckRequired(old.getAckRequired());
        next.setBindingReason(dto.getReason().trim());
        next.setBindingStatus(ProjectConstants.BINDING_ACTIVE);
        // 基线冻结后换版须重确认：新行不带旧行的 frozen_at/frozen_by，等待再次冻结
        try
        {
            bindingMapper.insert(next);
        }
        catch (DuplicateKeyException e)
        {
            throw new ServiceException("该任务已绑定目标 SOP（生成列唯一键 active_binding_key 冲突）");
        }
        SopReferenceReader.Result ref = sopReferenceReader.inspect(newSopId, dto.getNewSopVersionId());
        if (ref != SopReferenceReader.Result.OK)
        {
            log.warn("换版后 SOP 引用登记关联异常（不阻断）：taskId={} sopId={} result={}",
                    old.getTaskId(), newSopId, ref);
        }
        return next.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int freezeBaseline(Long taskId, TaskSopFreezeDTO dto)
    {
        requireEditableTask(taskId);
        LambdaQueryWrapper<TaskSopBinding> wrapper = Wrappers.lambdaQuery();
        wrapper.eq(TaskSopBinding::getTaskId, taskId)
                .eq(TaskSopBinding::getBindingStatus, ProjectConstants.BINDING_ACTIVE)
                .isNull(TaskSopBinding::getFrozenAt);
        List<TaskSopBinding> pending = bindingMapper.selectList(wrapper);
        if (pending.isEmpty())
        {
            return 0;
        }
        LocalDateTime now = LocalDateTime.now();
        String operator = SecurityUtils.getUsername();
        int frozen = 0;
        for (TaskSopBinding binding : pending)
        {
            // 锁版动作只在基线冻结时写 sop_version_id（68A §91），已有锁版值不覆盖
            if (binding.getSopVersionId() == null && dto != null && dto.getSopVersionId() != null)
            {
                binding.setSopVersionId(dto.getSopVersionId());
            }
            if (dto != null && StringUtils.hasText(dto.getRemark()))
            {
                appendReason(binding, "BASELINE_FROZEN：" + dto.getRemark().trim());
            }
            binding.setFrozenAt(now);
            binding.setFrozenBy(operator);
            int rows = bindingMapper.updateById(binding);
            OptimisticLockUtils.checkUpdated(rows, "任务SOP绑定冻结");
            frozen++;
        }
        return frozen;
    }

    /* ================= 内部方法 ================= */

    private void requireTaskRead(Long taskId)
    {
        ProjectTask task = requireTask(taskId);
        projectService.requireProjectReadAccess(task.getProjectId());
    }

    private ProjectTask requireEditableTask(Long taskId)
    {
        ProjectTask task = requireTask(taskId);
        projectService.requireEditableProject(task.getProjectId());
        return task;
    }

    private ProjectTask requireTask(Long taskId)
    {
        ProjectTask task = taskMapper.selectById(taskId);
        if (task == null)
        {
            throw new ServiceException("任务不存在或已删除");
        }
        return task;
    }

    private TaskSopBinding requireBinding(Long bindingId)
    {
        TaskSopBinding binding = bindingMapper.selectById(bindingId);
        if (binding == null)
        {
            throw new ServiceException("任务SOP绑定不存在或已删除");
        }
        return binding;
    }

    private void appendReason(TaskSopBinding binding, String note)
    {
        String base = StringUtils.hasText(binding.getRemark()) ? binding.getRemark().trim() + "；" : "";
        String merged = base + note;
        binding.setRemark(merged.length() <= 500 ? merged : merged.substring(0, 500));
    }
}
