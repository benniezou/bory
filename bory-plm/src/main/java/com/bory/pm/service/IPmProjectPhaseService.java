package com.bory.pm.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.pm.domain.PmProjectPhase;
import com.bory.pm.domain.dto.PmPhaseGateDTO;
import com.bory.pm.domain.dto.PmPhaseSaveDTO;
import java.util.List;

/**
 * 项目阶段服务
 *
 * @author bory
 * @date 2026-12-08
 */
public interface IPmProjectPhaseService
{
    IPage<PmProjectPhase> pagePhases(Page<PmProjectPhase> page, PmProjectPhase query);

    PmProjectPhase getPhaseById(Long id);

    List<PmProjectPhase> listProjectPhases(Long projectId);

    /** 新增阶段：未给 phase_code 时用 PM_PHASE 取号，phase_order 项目内唯一 */
    Long createPhase(PmPhaseSaveDTO dto);

    boolean updatePhase(PmPhaseSaveDTO dto);

    /** 删除阶段：仅 NOT_STARTED/CANCELLED 允许 */
    boolean deletePhases(Long[] ids);

    /** 开始阶段：IN_PROGRESS + actual_start_date */
    boolean startPhase(Long id);

    /** 完成阶段：gate_required=0，或存在评审记录且最近一次结果为 PASS/CONDITIONAL_PASS 且评审人≠操作者 */
    boolean completePhase(Long id);

    /** Q116 废止：gateResult 由评审记录单向回写，本方法一律拒绝，请走 POST /pm/gate */
    boolean updateGateResult(Long id, PmPhaseGateDTO dto);
}
