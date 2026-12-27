package com.bory.pm.service.impl;

import java.util.List;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.common.exception.ServiceException;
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
import com.bory.pm.service.SopReferenceReader;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;
import org.springframework.dao.DuplicateKeyException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 任务-SOP 绑定生命周期守卫（pm-spec §1.2/§8.3）：绑定有效期内唯一、悬空不修不阻断（§2.1）、
 * 释放/换版 SUPERSEDED 留痕（禁静默改 ACTIVE 行 sop_version_id）、基线冻结写
 * frozen_at/frozen_by 且换版新行未冻结须重确认（PM-68 校验⑬）。
 *
 * @author bory
 */
class TaskSopBindingLifecycleTest
{
    private static final Long TASK_ID = 31L;
    private static final Long PROJECT_ID = 7L;
    private static final Long BINDING_ID = 41L;

    private TaskSopBindingMapper bindingMapper;
    private ProjectTaskMapper taskMapper;
    private SopReferenceReader sopReferenceReader;
    private TaskSopBindingServiceImpl service;

    @BeforeEach
    void setUp()
    {
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        TableInfoHelper.initTableInfo(assistant, TaskSopBinding.class);
        TableInfoHelper.initTableInfo(assistant, ProjectTask.class);

        bindingMapper = mock(TaskSopBindingMapper.class);
        taskMapper = mock(ProjectTaskMapper.class);
        sopReferenceReader = mock(SopReferenceReader.class);
        service = new TaskSopBindingServiceImpl(bindingMapper, taskMapper,
                mock(IProjectService.class), sopReferenceReader);

        ProjectTask task = new ProjectTask();
        task.setId(TASK_ID);
        task.setProjectId(PROJECT_ID);
        when(taskMapper.selectById(TASK_ID)).thenReturn(task);
        when(bindingMapper.updateById(any(TaskSopBinding.class))).thenReturn(1);
        when(sopReferenceReader.inspect(any(), any())).thenReturn(SopReferenceReader.Result.UNKNOWN);
    }

    private TaskSopBinding binding(Long id, String status)
    {
        TaskSopBinding binding = new TaskSopBinding();
        binding.setId(id);
        binding.setTaskId(TASK_ID);
        binding.setSopId(201L);
        binding.setSopVersionId(100L);
        binding.setBindingPurpose("EXECUTE");
        binding.setRequiredFlag(1);
        binding.setAckRequired(0);
        binding.setBindingStatus(status);
        binding.setVersion(0);
        when(bindingMapper.selectById(id)).thenReturn(binding);
        return binding;
    }

    /* ================= 绑定 ================= */

    @Test
    void bindDuplicateActiveRejected()
    {
        when(bindingMapper.selectCount(any(Wrapper.class))).thenReturn(1L);
        TaskSopBindDTO dto = new TaskSopBindDTO();
        dto.setSopId(201L);
        ServiceException e = assertThrows(ServiceException.class, () -> service.bind(TASK_ID, dto));
        assertTrue(e.getMessage().contains("已绑定"));
    }

    @Test
    void bindWithUnverifiableSopReferenceStillSucceeds()
    {
        // 悬空不修（§2.1）：bory-sop 未落地返回 UNKNOWN，仅登记关联异常日志，不阻断绑定
        when(sopReferenceReader.inspect(any(), any())).thenReturn(SopReferenceReader.Result.UNKNOWN);
        TaskSopBindDTO dto = new TaskSopBindDTO();
        dto.setSopId(201L);
        service.bind(TASK_ID, dto);
        ArgumentCaptor<TaskSopBinding> captor = ArgumentCaptor.forClass(TaskSopBinding.class);
        verify(bindingMapper).insert(captor.capture());
        TaskSopBinding row = captor.getValue();
        assertEquals(ProjectConstants.BINDING_ACTIVE, row.getBindingStatus());
        assertEquals("EXECUTE", row.getBindingPurpose());
        assertEquals(1, row.getRequiredFlag());
        assertEquals(0, row.getAckRequired());
        assertNull(row.getSopVersionId()); // 锁版时机=基线冻结而非绑定动作（68A §91）
    }

    @Test
    void bindDuplicateKeyFromGeneratedColumnRejected()
    {
        when(bindingMapper.selectCount(any(Wrapper.class))).thenReturn(0L);
        org.mockito.Mockito.doThrow(new DuplicateKeyException("uk active_binding_key"))
                .when(bindingMapper).insert(any(TaskSopBinding.class));
        TaskSopBindDTO dto = new TaskSopBindDTO();
        dto.setSopId(201L);
        assertThrows(ServiceException.class, () -> service.bind(TASK_ID, dto));
    }

    /* ================= 释放 ================= */

    @Test
    void releaseMarksReleasedWithReasonTrail()
    {
        binding(BINDING_ID, ProjectConstants.BINDING_ACTIVE);
        assertTrue(service.release(BINDING_ID, "SOP 停用"));
        ArgumentCaptor<TaskSopBinding> captor = ArgumentCaptor.forClass(TaskSopBinding.class);
        verify(bindingMapper).updateById(captor.capture());
        assertEquals(ProjectConstants.BINDING_RELEASED, captor.getValue().getBindingStatus());
        assertTrue(captor.getValue().getRemark().contains("RELEASED：SOP 停用"));
    }

    @Test
    void releaseOnlyFromActive()
    {
        binding(BINDING_ID, ProjectConstants.BINDING_SUPERSEDED);
        assertThrows(ServiceException.class, () -> service.release(BINDING_ID, null));
    }

    /* ================= 换版留痕（禁静默改版本） ================= */

    @Test
    void supersedeRequiresReason()
    {
        TaskSopSupersedeDTO dto = new TaskSopSupersedeDTO();
        dto.setNewSopVersionId(200L);
        assertThrows(ServiceException.class, () -> service.supersede(BINDING_ID, dto));
    }

    @Test
    void supersedeKeepsOldRowSopVersionIdAndAddsUnfrozenActiveRow()
    {
        TaskSopBinding old = binding(BINDING_ID, ProjectConstants.BINDING_ACTIVE);
        old.setFrozenAt(java.time.LocalDateTime.now()); // 已冻结基线上换版
        old.setFrozenBy("tester");
        TaskSopSupersedeDTO dto = new TaskSopSupersedeDTO();
        dto.setNewSopVersionId(200L);
        dto.setReason("SOP 升版至 V3，工艺确认");

        service.supersede(BINDING_ID, dto);

        ArgumentCaptor<TaskSopBinding> updated = ArgumentCaptor.forClass(TaskSopBinding.class);
        verify(bindingMapper).updateById(updated.capture());
        TaskSopBinding oldRow = updated.getValue();
        assertEquals(ProjectConstants.BINDING_SUPERSEDED, oldRow.getBindingStatus());
        // 核心不变量：旧行 sop_version_id 不被静默改为新值，仅状态+留痕
        assertEquals(100L, oldRow.getSopVersionId());
        assertTrue(oldRow.getRemark().contains("SUPERSEDED→版本换版留痕"));

        ArgumentCaptor<TaskSopBinding> inserted = ArgumentCaptor.forClass(TaskSopBinding.class);
        verify(bindingMapper).insert(inserted.capture());
        TaskSopBinding newRow = inserted.getValue();
        assertEquals(ProjectConstants.BINDING_ACTIVE, newRow.getBindingStatus());
        assertEquals(200L, newRow.getSopVersionId());
        // 冻结后换版须重确认：新行不继承旧行冻结痕迹
        assertNull(newRow.getFrozenAt());
        assertNull(newRow.getFrozenBy());
        assertEquals(201L, newRow.getSopId());
    }

    /* ================= 基线冻结 ================= */

    @Test
    void freezeBaselineWritesVersionAndOperatorOnPendingRows()
    {
        TaskSopBinding pending = binding(41L, ProjectConstants.BINDING_ACTIVE);
        pending.setSopVersionId(null);
        when(bindingMapper.selectList(any(Wrapper.class))).thenReturn(List.of(pending));
        try (MockedStatic<SecurityUtils> mocked = mockStatic(SecurityUtils.class))
        {
            mocked.when(SecurityUtils::getUsername).thenReturn("gate_owner");
            TaskSopFreezeDTO dto = new TaskSopFreezeDTO();
            dto.setSopVersionId(300L);
            dto.setRemark("G1 门通过锁版");
            assertEquals(1, service.freezeBaseline(TASK_ID, dto));
        }
        ArgumentCaptor<TaskSopBinding> captor = ArgumentCaptor.forClass(TaskSopBinding.class);
        verify(bindingMapper).updateById(captor.capture());
        TaskSopBinding frozen = captor.getValue();
        assertEquals(300L, frozen.getSopVersionId());
        assertTrue(frozen.getFrozenAt() != null);
        assertEquals("gate_owner", frozen.getFrozenBy());
        assertTrue(frozen.getRemark().contains("BASELINE_FROZEN：G1 门通过锁版"));
    }

    @Test
    void freezeBaselineSkipsAlreadyFrozenAndKeepsExistingVersion()
    {
        // 已冻结行不在 frozen_at IS NULL 查询集合内；锁版值已存在的行不被入参覆盖
        TaskSopBinding pending = binding(41L, ProjectConstants.BINDING_ACTIVE);
        pending.setSopVersionId(123L);
        when(bindingMapper.selectList(any(Wrapper.class))).thenReturn(List.of(pending));
        try (MockedStatic<SecurityUtils> mocked = mockStatic(SecurityUtils.class))
        {
            mocked.when(SecurityUtils::getUsername).thenReturn("gate_owner");
            TaskSopFreezeDTO dto = new TaskSopFreezeDTO();
            dto.setSopVersionId(999L);
            assertEquals(1, service.freezeBaseline(TASK_ID, dto));
        }
        ArgumentCaptor<TaskSopBinding> captor = ArgumentCaptor.forClass(TaskSopBinding.class);
        verify(bindingMapper).updateById(captor.capture());
        assertEquals(123L, captor.getValue().getSopVersionId());
    }

    @Test
    void freezeBaselineNoPendingReturnsZero()
    {
        when(bindingMapper.selectList(any(Wrapper.class))).thenReturn(List.of());
        assertEquals(0, service.freezeBaseline(TASK_ID, new TaskSopFreezeDTO()));
    }
}
