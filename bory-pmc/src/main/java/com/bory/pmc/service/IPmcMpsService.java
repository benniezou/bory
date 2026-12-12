package com.bory.pmc.service;

import java.util.List;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.pmc.domain.PmcMpsLine;
import com.bory.pmc.domain.PmcMpsPlan;
import com.bory.pmc.domain.vo.PmcMpsCalcResultVO;
import com.bory.pmc.domain.vo.PmcMpsLineVO;
import com.bory.pmc.domain.vo.PmcMpsPlanVO;

/**
 * PMC 主生产计划（MPS）服务
 * <p>
 * MPS 只做计划层产销平衡：把需求池的毛需求按期间切桶，用共享供应池算净需求并留 pegging 关系。
 * 不做物料需求展开（BOM 展开、缺料、采购/生产建议一律复用 MRP 现有读接口），
 * 也不建库存流水、采购申请、工单——那些属排程/齐套切片与 production、purchase 模块。
 * </p>
 *
 * @author bory
 * @date 2026-12-09
 */
public interface IPmcMpsService
{
    /**
     * 计划分页列表（计划号/名称模糊，状态精确），带行数与净需求合计的批量回填。
     */
    IPage<PmcMpsPlanVO> selectPlanPage(Page<PmcMpsPlan> page, PmcMpsPlan query);

    /**
     * 计划详情（含行汇总）。
     */
    PmcMpsPlanVO selectPlanById(Long id);

    /**
     * 新建计划：计划号走编码中心 PMC_MPS_PLAN，状态恒为 DRAFT（审核是独立动作）。
     *
     * @return 落库后的计划（含发号得到的 planNo 与雪花 id）
     */
    PmcMpsPlan createPlan(PmcMpsPlan plan, String operator);

    /**
     * 修改计划：仅 DRAFT 可改，且只能改名称/期间类型/展望期/备注；
     * 改了期间口径必须重算，否则行数据的期间边界与计划头不一致。
     */
    void updatePlan(PmcMpsPlan plan, String operator);

    /**
     * 删除计划：仅 DRAFT，且不存在 SCHEDULED/ORDERED 行；连带清理本计划的行与 pegging 关系。
     */
    void deletePlans(Long[] ids, String operator);

    /**
     * 净需求运算（重算幂等，见实现类口径说明）。
     */
    PmcMpsCalcResultVO calc(Long planId, String operator);

    /**
     * 按计划取 MPS 明细行，附每行的 pegging 需求单号（批量回填，无 N+1）。
     */
    List<PmcMpsLineVO> selectLinesByPlan(Long planId);

    /**
     * 改行：仅 DRAFT 行，允许改 planQty（≥ 0）与 remark。
     */
    void updateLine(PmcMpsLine line, String operator);

    /**
     * 审核：计划 DRAFT → APPROVED，行 DRAFT → APPROVED，写审核人/审核时间。
     * 至少一行的 planQty &gt; 0 才允许审核（空计划审核无意义，且下游排程会拿到零量任务）。
     */
    void approve(Long planId, String operator);

    /**
     * 下达：计划 APPROVED → RELEASED，写下达人/下达时间。
     * 行状态不动（排程切片按行 APPROVED 取数，下达只把计划头推入执行期）；
     * 下达后计划不可撤回至草稿/审核态，终止执行义务走取消，执行完毕走关闭。
     */
    void release(Long planId, String operator);

    /**
     * 关闭：计划 RELEASED → CLOSED，写关闭人/关闭时间。
     * 关闭前校验无未建单行（APPROVED 且 planQty&gt;0、SCHEDULED）且无未建单排程任务；
     * 零量残留行（APPROVED 且 planQty=0）随行清理为 CLOSED。
     */
    void close(Long planId, String operator);

    /**
     * 取消：计划 DRAFT/APPROVED/RELEASED → CANCELLED，写取消人/取消时间/取消原因。
     * 存在 SCHEDULED/ORDERED 行时拒绝（同删除守卫，已进排程/建单的行须先由排程/工单侧处理）；
     * 取消动作释放 pegging：本计划行 DRAFT/APPROVED → CLOSED、关系行物理删除，
     * 并把受影响需求行按剩余挂钩量回落 OPEN/PARTIAL/PLANNED。
     */
    void cancel(Long planId, String reason, String operator);

    /**
     * 拆分：仅 DRAFT 计划。把所选 DRAFT 行迁移到一张新发号的 DRAFT 计划
     * （期间类型/展望期沿用源计划），行号在新计划内按期间、原行号顺序 10 步进重排；
     * pegging 关系随行ID走，不动需求行状态。
     *
     * @return 新建的目标计划（含发号 planNo 与 id）
     */
    PmcMpsPlan split(Long planId, SplitRequest request, String operator);

    /**
     * 合并：仅 DRAFT 计划之间。把源计划的全部 DRAFT 行迁入目标计划（行号续排），
     * 期间类型与展望期必须与目标一致，同物料同期间冲突即拒绝；
     * 迁空后的源计划逻辑删除（同删除计划的清键口径）。
     */
    void merge(Long targetPlanId, MergeRequest request, String operator);

    /** 拆分入参：要迁出的行ID（必填）+ 新计划名称/备注（选填，缺省沿用源计划名加后缀） */
    class SplitRequest
    {
        private List<Long> lineIds;

        private String planName;

        private String remark;

        public List<Long> getLineIds() { return lineIds; }
        public void setLineIds(List<Long> lineIds) { this.lineIds = lineIds; }

        public String getPlanName() { return planName; }
        public void setPlanName(String planName) { this.planName = planName; }

        public String getRemark() { return remark; }
        public void setRemark(String remark) { this.remark = remark; }
    }

    /** merge 入参：被合并（迁空后删除）的源计划ID集合 */
    class MergeRequest
    {
        private List<Long> sourcePlanIds;

        public List<Long> getSourcePlanIds() { return sourcePlanIds; }
        public void setSourcePlanIds(List<Long> sourcePlanIds) { this.sourcePlanIds = sourcePlanIds; }
    }
}
