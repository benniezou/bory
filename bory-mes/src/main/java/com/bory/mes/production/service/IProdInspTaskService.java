package com.bory.mes.production.service;

import java.time.LocalDateTime;
import java.util.Map;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.mes.production.domain.ProdInspTask;
import com.bory.mes.production.domain.dto.ProdInspTaskSubmitDTO;
import com.bory.mes.production.domain.vo.ProdInspTaskDetailVO;

/**
 * 生产巡检任务服务：任务中心查询、现场执行（暂存/提交）、取消
 * <p>
 * 现场执行回填实测事实，单项判定由服务端按标准上下限重算，不信任前端结论；
 * 正式提交拦截必检未检与不合格未填异常描述；
 * 有不合格项时联动 QMS 生成不合格单（source_type=IPQC，不建冻结、不动库存），
 * 并回写任务 qc_ncr_id/qc_ncr_no。
 * </p>
 *
 * @author bory
 * @date 2026-12-02
 */
public interface IProdInspTaskService
{
    /**
     * 任务分页列表（编号/计划/产品/工单模糊，状态/结论/逾期/计划/执行人精确，
     * plannedFrom~plannedTo 过滤计划执行时间）
     */
    IPage<ProdInspTask> selectTaskPage(Page<ProdInspTask> page, ProdInspTask query,
            LocalDateTime plannedFrom, LocalDateTime plannedTo);

    /**
     * 任务详情：主档 + 检验标准名称 + 现场实测明细
     */
    ProdInspTaskDetailVO selectTaskDetail(Long id);

    /**
     * 暂存现场实测值：不改任务生命周期，任务置为执行中并记开始时间
     */
    void saveTaskDraft(Long id, ProdInspTaskSubmitDTO dto, String operator);

    /**
     * 正式提交：服务端重算单项判定，必检未检/不合格未描述拦截；不合格联动生成 NCR
     */
    void submitTask(Long id, ProdInspTaskSubmitDTO dto, String operator);

    /**
     * 取消任务：仅待执行/执行中可取消
     */
    void cancelTask(Long id, String operator);

    /**
     * 顶部统计：各状态数量、逾期数量、今日完成数量
     */
    Map<String, Object> selectTaskStats();
}
