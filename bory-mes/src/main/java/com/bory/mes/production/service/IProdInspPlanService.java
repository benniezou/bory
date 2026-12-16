package com.bory.mes.production.service;

import java.util.List;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.mes.production.domain.ProdInspPlan;
import com.bory.mes.production.domain.ProdInspPlanHistory;
import com.bory.mes.production.domain.dto.ProdInspPlanSaveDTO;

/**
 * 生产巡检计划服务：CRUD、启停、变更历史与排程预览
 * <p>
 * 计划保存时校验时间规则完整性并落检验标准名称快照；
 * 每次新建/编辑/启停追加一版完整配置历史快照，便于回溯当时的排程规则。
 * 启用计划立即补齐未来 24 小时任务，之后由 Quartz 每分钟滚动生成。
 * </p>
 *
 * @author bory
 * @date 2026-12-02
 */
public interface IProdInspPlanService
{
    /**
     * 计划分页列表（编号/名称/对象模糊，类型/对象类型/规则/状态/负责人精确）
     */
    IPage<ProdInspPlan> selectPlanPage(Page<ProdInspPlan> page, ProdInspPlan query);

    /**
     * 计划详情
     */
    ProdInspPlan selectPlanById(Long id);

    /**
     * 保存计划：id 为空新建（编码中心发号），非空修改；返回计划ID
     */
    Long savePlan(ProdInspPlanSaveDTO dto, String operator);

    /**
     * 批量删除计划：启用中的计划必须先停用；已生成任务保留执行
     */
    void removePlanByIds(Long[] ids, String operator);

    /**
     * 启用/停用计划：ENABLED / DISABLED；启用时校验规则并立即生成窗口任务
     */
    void changePlanStatus(Long id, String targetStatus, String operator);

    /**
     * 计划变更历史（版本号倒序）
     */
    List<ProdInspPlanHistory> selectPlanHistory(Long planId);

    /**
     * 排程预览：返回从现在起 hours 小时内的执行时间点（yyyy-MM-dd HH:mm）
     */
    List<String> previewScheduleTimes(Long id, Integer hours);
}
