package com.bory.pmc.service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.pmc.domain.PmcSchedulePlan;
import com.bory.pmc.domain.PmcScheduleTask;
import com.bory.pmc.domain.vo.PmcSchedulePlanVO;
import com.bory.pmc.domain.vo.PmcScheduleTaskVO;
import com.bory.pmc.domain.vo.PmcWorkshopLoadVO;

/**
 * PMC 生产排程服务（/pmc/schedule）
 * <p>
 * 计划 = 一段时间（展望期）内的产能分配方案：自动排程把来源 MPS 计划的已审核行
 * 按车间工作日历铺成排程任务（PENDING）；发布（PUBLISHED）后日期对外承诺；
 * 建单只走 production 的 createMo 生成 DRAFT 工单，绝不下达（下达即锁库存，交计划员决定）。
 * 算法口径详见 PmcScheduleServiceImpl 类注释。
 * </p>
 *
 * @author bory
 * @date 2026-12-09
 */
public interface IPmcScheduleService
{
    /**
     * 计划分页（计划号/名称模糊，状态/来源MPS精确），带任务计数与来源计划号
     */
    IPage<PmcSchedulePlanVO> selectPlanPage(Page<PmcSchedulePlan> page, PmcSchedulePlan query);

    /**
     * 计划详情（含任务明细，行号升序）
     */
    PmcSchedulePlanVO selectPlanById(Long id);

    /**
     * 新建排程计划：计划号发号（PMC_SCHEDULE_PLAN），状态固定 DRAFT
     */
    PmcSchedulePlan createPlan(PmcSchedulePlan plan, String operator);

    /**
     * 修改计划：仅 DRAFT 可改名称/展望期/备注；有任务后禁改来源 MPS 计划
     */
    void updatePlan(PmcSchedulePlan plan, String operator);

    /**
     * 删除计划（逻辑删除，连带任务）；存在已建单任务时拒绝
     */
    void deletePlans(Long[] ids, String operator);

    /**
     * 自动排程（幂等）：先清理本计划 PENDING/CANCELLED 且未建单的旧任务并复位其 MPS 行，
     * 存在 ORDERED 及以后状态的任务则拒绝；再按车间日历逐日消耗产能铺任务。
     * 无法分配车间/产能不足的行进「未排程原因」返回，不中断整体。
     */
    AutoScheduleResult autoSchedule(Long planId, AutoScheduleRequest request, String operator);

    /**
     * 产能负荷矩阵（车间×日期，计划展望期内），level=OVER/FULL/FREE
     */
    List<PmcWorkshopLoadVO> selectPlanLoad(Long planId);

    /**
     * 手工调整任务：仅 PENDING 可改；改车间/开工日/数量时重算工期（按日历消耗）与同日序号
     */
    void updateTask(PmcScheduleTask task, String operator);

    /**
     * 删除任务（逻辑删除）：已建单（production_order_id 非空）拒绝
     */
    int deleteTasks(Long[] ids, String operator);

    /**
     * 发布计划 DRAFT→PUBLISHED：无有效任务、或任务日期越出展望期时拒绝
     */
    void publishPlan(Long planId, String operator);

    /**
     * 对选中/全部 PENDING 任务建 DRAFT 生产工单并回写 ORDERED；逐任务处理，任一失败整批回滚
     */
    CreateOrderResult createOrders(Long planId, List<Long> taskIds, String operator);

    /**
     * 自动排程入参
     */
    class AutoScheduleRequest
    {
        /** 默认车间（物料无历史工单可参考时使用；独立排程必填或逐行指定） */
        private Long defaultWorkshopSiteId;

        /** 排程窗口开始（缺省=计划展望期开始），不得早于展望期 */
        private LocalDate dateStart;

        /** 排程窗口结束（缺省=计划展望期结束），不得晚于展望期 */
        private LocalDate dateEnd;

        /** 独立排程（计划无来源 MPS）时的手工行；有 MPS 来源时忽略 */
        private List<ManualLine> manualLines;

        public Long getDefaultWorkshopSiteId() { return defaultWorkshopSiteId; }
        public void setDefaultWorkshopSiteId(Long defaultWorkshopSiteId) { this.defaultWorkshopSiteId = defaultWorkshopSiteId; }

        public LocalDate getDateStart() { return dateStart; }
        public void setDateStart(LocalDate dateStart) { this.dateStart = dateStart; }

        public LocalDate getDateEnd() { return dateEnd; }
        public void setDateEnd(LocalDate dateEnd) { this.dateEnd = dateEnd; }

        public List<ManualLine> getManualLines() { return manualLines; }
        public void setManualLines(List<ManualLine> manualLines) { this.manualLines = manualLines; }
    }

    /**
     * 独立排程的手工行（无 MPS 来源时按 物料+数量 直接铺任务）
     */
    class ManualLine
    {
        /** 物料ID */
        private Long materialId;

        /** 排程数量（>0） */
        private BigDecimal scheduleQty;

        /** 优先级 1-9（缺省 5） */
        private Integer priority;

        /** 指定车间（缺省走默认车间/历史车间） */
        private Long workshopSiteId;

        public Long getMaterialId() { return materialId; }
        public void setMaterialId(Long materialId) { this.materialId = materialId; }

        public BigDecimal getScheduleQty() { return scheduleQty; }
        public void setScheduleQty(BigDecimal scheduleQty) { this.scheduleQty = scheduleQty; }

        public Integer getPriority() { return priority; }
        public void setPriority(Integer priority) { this.priority = priority; }

        public Long getWorkshopSiteId() { return workshopSiteId; }
        public void setWorkshopSiteId(Long workshopSiteId) { this.workshopSiteId = workshopSiteId; }
    }

    /**
     * 自动排程结果：成功行数 + 未排程原因清单
     */
    class AutoScheduleResult
    {
        /** 本次生成的任务行数 */
        private int scheduledCount;

        /** 未排程行及原因 */
        private List<RejectedLine> rejectedLines = new ArrayList<>();

        public int getScheduledCount() { return scheduledCount; }
        public void setScheduledCount(int scheduledCount) { this.scheduledCount = scheduledCount; }

        public List<RejectedLine> getRejectedLines() { return rejectedLines; }
        public void setRejectedLines(List<RejectedLine> rejectedLines) { this.rejectedLines = rejectedLines; }
    }

    /**
     * 未排程行
     */
    class RejectedLine
    {
        /** 来源 MPS 行ID（独立排程为空） */
        private Long mpsLineId;

        /** 物料ID */
        private Long materialId;

        /** 物料编码 */
        private String materialCode;

        /** 未排程原因（中文，直接展示给计划员） */
        private String reason;

        public Long getMpsLineId() { return mpsLineId; }
        public void setMpsLineId(Long mpsLineId) { this.mpsLineId = mpsLineId; }

        public Long getMaterialId() { return materialId; }
        public void setMaterialId(Long materialId) { this.materialId = materialId; }

        public String getMaterialCode() { return materialCode; }
        public void setMaterialCode(String materialCode) { this.materialCode = materialCode; }

        public String getReason() { return reason; }
        public void setReason(String reason) { this.reason = reason; }
    }

    /**
     * 建单结果
     */
    class CreateOrderResult
    {
        /** 本次生成的 DRAFT 工单数 */
        private int createdCount;

        /** 工单号清单 */
        private List<String> moNos = new ArrayList<>();

        public int getCreatedCount() { return createdCount; }
        public void setCreatedCount(int createdCount) { this.createdCount = createdCount; }

        public List<String> getMoNos() { return moNos; }
        public void setMoNos(List<String> moNos) { this.moNos = moNos; }
    }
}
