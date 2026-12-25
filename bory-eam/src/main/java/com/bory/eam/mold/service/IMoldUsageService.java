package com.bory.eam.mold.service;

import java.util.List;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.eam.mold.domain.MoldUsage;
import com.bory.eam.mold.domain.dto.FinishUsageDTO;
import com.bory.eam.mold.domain.dto.MoldUsageQuery;
import com.bory.eam.mold.domain.dto.StartUsageDTO;
import com.bory.eam.mold.domain.vo.MoldUsageVO;

/**
 * 模具生产使用服务（design §5.1 / §5.2 / §6.2）
 * <p>
 * {@link #startUsage} 是**唯一**能创建使用记录并切换 IN_USE 的入口，
 * {@link #finishUsage} 是**唯一**能结算寿命、写 USAGE 台账并解除占用的入口：
 * Controller 只做权限与参数绑定，不注入任何 Mapper；其他 Service 也不得
 * 直接写 mold_usage 或调用 MoldMapper.updateStatusCas。
 * </p>
 *
 * @author bory
 * @date 2026-12-05
 */
public interface IMoldUsageService
{
    /**
     * 使用记录分页（design §7.2）：单号模糊，模具/类型/状态/工单精确；
     * 列表行补充模具编号与名称快照。
     */
    IPage<MoldUsageVO> selectUsagePage(Page<MoldUsage> page, MoldUsageQuery query);

    /**
     * 使用记录详情（design §7.2）。行内补模具/物料/工单快照；
     * USING 且产量计量的记录，autoOutputQty 返回按当前报工实时计算的预览值
     * （不落库，供下模弹窗展示「系统自动值」）。
     */
    MoldUsageVO selectUsageById(Long id);

    /**
     * 查询某模具当前唯一进行中（USING）的使用记录，无则返回 null（Q091 报工接线只读入口）。
     * <p>
     * 「同一模具仅一条 USING」由 uk_mold_active 在库端保证；本方法只读不锁，
     * 供 MES 报工判断模具占用归属（同工单接续 / 异工单拒绝），不承载业务规则。
     * </p>
     */
    MoldUsage selectOpenUsageByMold(Long moldId);

    /**
     * 查询某生产工单当前全部进行中（USING）的 PRODUCTION 使用记录，无则返回空列表（EAM-B3b 工单终态自动下模只读入口）。
     * <p>
     * 同一工单可在多副模具上模；本方法只读不锁，结算串行化仍由 {@link #finishUsage} 的
     * 「mold → usage」锁序负责。
     * </p>
     */
    List<MoldUsage> selectOpenProductionsByOrder(Long productionOrderId);


    /**
     * 上模登记。事务内固定顺序（design §5.1）：
     * <ol>
     *   <li>锁模具行（selectByIdForUpdate）</li>
     *   <li>校验 enabled=1 且 status=AVAILABLE</li>
     *   <li>查 mold_usage 是否已有 USING，存在即拒绝（uk_mold_active 兜底）</li>
     *   <li>校验适用产品：存在启用配置时必须命中 (materialId, bomId) 且在有效期内；
     *       无配置则放行并在 remark 标记「未配置适用产品」</li>
     *   <li>PRODUCTION 校验工单状态与产出物料；TRIAL/DEBUG 跳过</li>
     *   <li>COUNTER 落开始计数器读数；OUTPUT_QTY 写 start_baseline_qty</li>
     *   <li>编码中心发号 MOLD_USAGE → 插入使用记录 → changeStatus(IN_USE)</li>
     * </ol>
     * 插入撞 uk_mold_active 时统一转「该模具已被上模占用」业务异常。
     *
     * @param dto      上模入参
     * @param operator 操作人用户名（写 createBy 与状态日志）
     * @return 新使用记录ID
     */
    Long startUsage(StartUsageDTO dto, String operator);

    /**
     * 下模结算。事务内固定顺序（design §5.2 / §6.5）：
     * <ol>
     *   <li>入口读 usage：COMPLETED 直接幂等返回；CANCELLED 拒绝</li>
     *   <li>按固定锁序 **mold → usage** 加锁后重读状态，后到者走幂等返回</li>
     *   <li>COUNTER 结算模次差；OUTPUT_QTY 结算基线差（不为负）并校验修正原因</li>
     *   <li>写 USAGE:&lt;usageId&gt; 台账 → 更新模具寿命/预警等级</li>
     *   <li>寿命达 design_life + life_release_qty 置 LOCKED，否则 AVAILABLE</li>
     *   <li>usage 置 COMPLETED 并回写读数/产量/时间</li>
     *   <li>注册 afterCommit 保养检查钩子（009 实现，异常只记日志）</li>
     * </ol>
     *
     * @param dto      下模入参
     * @param operator 操作人用户名（写台账与状态日志）
     * @return 结算后的使用记录；重复下模返回同一条已结算记录
     */
    MoldUsage finishUsage(FinishUsageDTO dto, String operator);
}
