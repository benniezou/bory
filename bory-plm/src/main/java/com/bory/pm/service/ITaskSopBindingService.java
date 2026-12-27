package com.bory.pm.service;

import com.bory.pm.domain.TaskSopBinding;
import com.bory.pm.domain.dto.TaskSopBindDTO;
import com.bory.pm.domain.dto.TaskSopFreezeDTO;
import com.bory.pm.domain.dto.TaskSopSupersedeDTO;

import java.util.List;

/**
 * 任务-SOP 版本绑定服务（pm-spec §8.3）
 * <p>
 * 绑定/释放/换版 SUPERSEDED 留痕；禁静默改 ACTIVE 行的 sop_version_id——版本变化一律
 * 旧行置 SUPERSEDED + 新行 ACTIVE。基线冻结动作写 sop_version_id + frozen_at/frozen_by，
 * 冻结后换版生成的新行未冻结，须重确认留痕（PM-68 校验⑬）。SOP 引用校验走
 * {@link SopReferenceReader} 端口，缺失/暂不可校验按悬空登记不阻断（§2.1）。
 *
 * @author bory
 * @date 2026-12-27
 */
public interface ITaskSopBindingService
{
    /** 任务的有效绑定列表（ACTIVE） */
    List<TaskSopBinding> listActiveBindings(Long taskId);

    /** 任务全部绑定列表（含 RELEASED/SUPERSEDED 留痕行） */
    List<TaskSopBinding> listBindings(Long taskId);

    /** 建立绑定（ACTIVE）：同任务同 SOP 有效期内唯一（生成列 uk），重复即拒 */
    Long bind(Long taskId, TaskSopBindDTO dto);

    /** 释放：ACTIVE→RELEASED，原因可选留痕 */
    boolean release(Long bindingId, String reason);

    /** 换版：旧 ACTIVE 行置 SUPERSEDED + 另建 ACTIVE 新行（reason 必填） */
    Long supersede(Long bindingId, TaskSopSupersedeDTO dto);

    /** 基线冻结：任务全部未冻结 ACTIVE 绑定写 sop_version_id（缺省入参）+ frozen_at/frozen_by */
    int freezeBaseline(Long taskId, TaskSopFreezeDTO dto);
}
