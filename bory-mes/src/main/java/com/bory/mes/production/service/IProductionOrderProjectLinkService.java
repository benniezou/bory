package com.bory.mes.production.service;

import com.bory.mes.production.domain.ProductionOrder;

/**
 * 生产工单项目关联服务（project_id 下沉方案 A，MES 域）。
 * <p>
 * 准入矩阵（pm-spec §4.3，项目状态实测 5 值）：
 * ① 建单携带：DRAFT/ACTIVE 可；ON_HOLD 仅例外授权（approvalNo 必填）；CANCELLED/CLOSED 拒。
 * ② 补关联（NULL→A）：DRAFT/ACTIVE 可；ON_HOLD 需 approvalNo；其余拒。
 * ③ 改关联（A→B）：DRAFT/ACTIVE 可且原因必填；ON_HOLD/CANCELLED/CLOSED 拒；
 *    父单 REBIND 时按 parent_order_id 递归整棵子树同批受控变更（PM-G65），
 *    每个子单各自留痕（source=SYSTEM、approval_no 同值）。
 * ④ 清空（A→NULL）：DRAFT/ACTIVE 可且原因必填；其余拒；子单不联动（不一致记「关联异常」不自动修）。
 * 写路径统一 CAS（WHERE id=? AND project_id=原值），0 行即并发冲突；
 * 留痕经 {@code ProjectLinkChangeRecorder} 端口同事务落 bus_project_link_change。
 * </p>
 *
 * @author bory
 * @date 2026-12-28
 */
public interface IProductionOrderProjectLinkService
{
    /**
     * 建单前置守卫（createMo 及其 MRP 下推/排产补单旁路的唯一收口点）：
     * 显式携带 project_id 时校验项目存在未删并按矩阵放行；未携带但指定了父工单时，
     * 继承父工单 project_id（PM-G65 下推继承，source=SYSTEM 留痕在 {@link #recordCreateLink}）。
     *
     * @return 继承/携带上下文，未关联返回 null
     */
    CreateLinkSeed prepareForCreate(ProductionOrder mo);

    /**
     * 建单落库成功后的关联留痕（BIND，与建单同事务；seed 为空时不动作）。
     */
    void recordCreateLink(ProductionOrder mo, CreateLinkSeed seed, String operator);

    /**
     * 后台补关联 / 改关联（NULL→A 为 BIND，A→B 为 REBIND）。
     *
     * @return 实际发生的变更类型（BIND/REBIND）
     */
    String changeProject(Long orderId, Long newProjectId, String changeReason, String approvalNo, String operator);

    /**
     * 清空项目关联（A→NULL，UNBIND）；子单不联动。
     */
    void unbindProject(Long orderId, String changeReason, String operator);

    /**
     * 建单关联上下文（内部值对象）。
     */
    final class CreateLinkSeed
    {
        private final String source;
        private final String approvalNo;
        private final String reason;

        public CreateLinkSeed(String source, String approvalNo, String reason)
        {
            this.source = source;
            this.approvalNo = approvalNo;
            this.reason = reason;
        }

        public String getSource()
        {
            return source;
        }

        public String getApprovalNo()
        {
            return approvalNo;
        }

        public String getReason()
        {
            return reason;
        }
    }
}
