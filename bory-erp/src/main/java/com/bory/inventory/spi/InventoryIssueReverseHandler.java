package com.bory.inventory.spi;

import com.bory.inventory.domain.InventoryIssue;
import com.bory.inventory.domain.InventoryIssueItem;

import java.util.List;

/**
 * 出库单红冲后置处理器（跨域扩展点，BORY-12-0178）。
 * <p>
 * 出库红冲把库存余额与流水冲平后，来源单据自己的台账列（如生产工单用料行的已领量）
 * 仍留在「已领」状态，需要来源域自行回退。bory-erp 不依赖任何业务域模块，
 * 因此这里只定义扩展点，由来源域（bory-mes 等）注册实现，
 * 注入方式沿用 {@code com.bory.system.number.engine.NumberFieldCatalog} 的
 * {@code ObjectProvider} 先例：无实现即零行为变化，不新增 pom 依赖方向。
 * </p>
 * <p>
 * 时序与事务：实现由 {@code InventoryIssueServiceImpl.reverseIssue} 在
 * 主档置 REVERSED 之后同事务同步回调，与红字流水、预占回补共用一个事务；
 * 实现抛异常会让整笔红冲回滚（审慎口径，不允许「库存已红冲、台账未回退」的半态）。
 * 幂等：{@code reverseIssue} 对已 REVERSED 的单据短路返回 0 且不回调本扩展点，
 * 因此实现内部无需再做红冲重放去重。
 * </p>
 *
 * @author bory
 * @date 2026-12-13
 */
public interface InventoryIssueReverseHandler
{
    /**
     * 是否处理该出库单（按 issueType + sourceDocType 判定归属域）。
     */
    boolean supports(InventoryIssue issue);

    /**
     * 红冲成功后的台账回写。
     *
     * @param issue    红冲前的出库单主档快照（状态列仍为红冲前值，来源字段为准）
     * @param items    出库明细行（锁内读取的最新行）
     * @param operator 操作人
     */
    void onIssueReversed(InventoryIssue issue, List<InventoryIssueItem> items, String operator);
}
