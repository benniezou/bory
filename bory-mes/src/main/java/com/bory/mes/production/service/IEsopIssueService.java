package com.bory.mes.production.service;

import java.util.List;

import com.bory.mes.production.domain.MesEsopIssue;
import com.bory.mes.production.domain.dto.EsopIssueDTO;
import com.bory.mes.production.domain.vo.EsopIssueHistoryVO;
import com.bory.mes.production.domain.vo.EsopResumeCheckVO;

/**
 * ESOP 异常服务（§3.2.9 U01 主状态四态 + 子状态两层；发号 ESOP_ISSUE；同源判重 uk；
 * 关闭硬前置 fixed_version_id；处理人≠复核人；reopen 计数）。
 *
 * @author bory
 * @date 2026-12-28
 */
public interface IEsopIssueService
{
    /** 登记（同源活行判重：同 step+type 已存在未关闭 → ServiceException 提示既有单号） */
    Long register(EsopIssueDTO dto);

    /** 指派/改派（记 reassign 三字段） */
    int assign(EsopIssueDTO dto);

    /** 处理（OPEN/ACKED→FIXING，rootCause+actionTaken 必填） */
    int process(EsopIssueDTO dto);

    /** 复核（FIXING→通过则待关闭/驳回回 FIXING；处理人≠复核人） */
    int review(EsopIssueDTO dto);

    /** 关闭（decision 缺省 FIXED：fixedVersionId 硬前置+复核通过；REJECTED 无效关闭：免版本、须理由，U02/FE-T50） */
    int close(EsopIssueDTO dto);

    /** 重开（CLOSED→OPEN，reopen_count+1） */
    int reopen(EsopIssueDTO dto);

    /**
     * 处置时间线（GET /{id}/history）。多轮历史无载体（FE-G47/G63，26 表冻结外不建状态日志表），
     * 本方法为单轮重建：从实体留痕字段（reassign/handled/review/close 各 by/time/reason）还原节点。
     */
    List<EsopIssueHistoryVO> history(Long issueId);

    /**
     * CanResume 四项核验（POST /{id}/resume-check，§八/FE-T49）：只读判定，不写状态。
     * 判定不了的项 pass=null 注明无载体（FE-G49 恢复确认/跨域阻断）；放行动作仍走 resume 权限执行。
     */
    EsopResumeCheckVO resumeCheck(Long issueId);

    com.baomidou.mybatisplus.core.metadata.IPage<MesEsopIssue> selectPage(
            com.baomidou.mybatisplus.extension.plugins.pagination.Page<MesEsopIssue> page, MesEsopIssue query);

    MesEsopIssue selectById(Long id);
}
