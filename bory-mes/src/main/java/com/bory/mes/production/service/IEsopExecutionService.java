package com.bory.mes.production.service;

import java.util.List;

import com.bory.mes.production.domain.MesEsopExecution;
import com.bory.mes.production.domain.MesEsopExecutionStep;
import com.bory.mes.production.domain.MesEsopExecutionStepDetail;
import com.bory.mes.production.domain.dto.EsopStepSubmitDTO;
import com.bory.mes.production.domain.vo.EsopExecutionProgressVO;

/**
 * ESOP 执行服务（§3.2.5/§3.2.6；铁律四：执行挂 report_id+operation_seq，绝不回写产量）。
 *
 * @author bory
 * @date 2026-12-28
 */
public interface IEsopExecutionService
{
    /** 从选中候选开执行（uk match_item+employee 幂等复用）；步骤按 SOP 版本快照冻结初始化 */
    MesEsopExecution open(Long matchItemId, Long employeeId);

    /** 步骤提交（追加明细 + 最终裁决；安全关键禁 SKIP；闭区间参数服务端终判） */
    MesEsopExecutionStep submitStep(EsopStepSubmitDTO submit);

    /** 进度视图（完成率分母取冻结快照；安全否决正交） */
    EsopExecutionProgressVO progress(Long executionId);

    /** 完成判定（canFinish 硬校验：必需步骤全完成 + 安全关键无未完成 + 证据闭环） */
    MesEsopExecution finish(Long executionId);

    /** 挂起/恢复/终止（四值主状态迁移） */
    int suspend(Long executionId, String reason);

    int resume(Long executionId);

    int abort(Long executionId, String reason);

    List<MesEsopExecutionStep> listSteps(Long executionId);

    /**
     * 步骤追加式提交明细时间线（FE-05/FE-07 K01：一步多次提交全量返回，提交时间升序，
     * 同刻按 submission_no 链序）；步骤不属于该执行即拒绝。原始值不覆盖（H04），只读展示载体。
     */
    List<MesEsopExecutionStepDetail> listStepSubmits(Long executionId, Long executionStepId);

    com.baomidou.mybatisplus.core.metadata.IPage<MesEsopExecution> selectPage(
            com.baomidou.mybatisplus.extension.plugins.pagination.Page<MesEsopExecution> page, MesEsopExecution query);

    MesEsopExecution selectById(Long id);
}
