package com.bory.common.event;

/**
 * 生产工单状态变更事件（BORY-12-0173）。
 * <p>
 * 语义与 {@link BusinessDocumentPostedEvent} 同口径：同事务同步事件。MES 在工单
 * 状态真实流转（from != to）并写完状态日志后发布，Spring
 * {@code ApplicationEventPublisher} 直接把事件交给同一线程内的 {@code @EventListener}，
 * 与发布方共用同一数据库事务；监听方抛异常则发布方事务整体回滚（审慎口径）。
 * </p>
 * <p>
 * 已知消费方：PMC 排程任务状态回写
 * （{@code com.bory.pmc.listener.ProductionOrderTaskStatusListener}），
 * 将 pmc_schedule_task.task_status 随工单 下达/首报工/完工/作废/暂停/恢复/关闭 联动推进；
 * 未关联排程任务的工单命中 0 行，属正常配置态，不报错。
 * </p>
 * <p>
 * 只在状态真实变化时发布：重复下达（已 RELEASED 再走锁料）、部分完工的
 * PARTIAL→PARTIAL 复算等无变更场景不发事件，消费端另有 ne 幂等守卫兜底。
 * </p>
 *
 * @author bory
 * @date 2026-12-13
 */
public class ProductionOrderStatusEvent
{
    /** 事件编码：下达（DRAFT→RELEASED） */
    public static final String EVENT_RELEASE = "RELEASE";

    /** 事件编码：首次报工（RELEASED→IN_PROGRESS） */
    public static final String EVENT_REPORT = "REPORT";

    /** 事件编码：完工入库（→PARTIAL_COMPLETED / COMPLETED） */
    public static final String EVENT_COMPLETE = "COMPLETE";

    /** 事件编码：作废（DRAFT/RELEASED→CANCELLED） */
    public static final String EVENT_VOID = "VOID";

    /** 事件编码：暂停（RELEASED/IN_PROGRESS/PARTIAL_COMPLETED→PAUSED，Q096） */
    public static final String EVENT_PAUSE = "PAUSE";

    /** 事件编码：恢复（PAUSED→RELEASED/IN_PROGRESS/PARTIAL_COMPLETED，按实况推导，Q096） */
    public static final String EVENT_RESUME = "RESUME";

    /** 事件编码：关闭（RELEASED/IN_PROGRESS/PARTIAL_COMPLETED/PAUSED/COMPLETED→CLOSED，Q096） */
    public static final String EVENT_CLOSE = "CLOSE";

    /** 来源系统：MES */
    public static final String SOURCE_SYSTEM = "MES";

    /** 生产工单ID（production_order.id） */
    private final Long productionOrderId;

    /** 生产工单编号 */
    private final String moNo;

    /** 事件编码：RELEASE / REPORT / COMPLETE / VOID / PAUSE / RESUME / CLOSE */
    private final String eventCode;

    /** 变更前工单状态（字典 erp_mo_status） */
    private final String fromMoStatus;

    /** 变更后工单状态（字典 erp_mo_status） */
    private final String toMoStatus;

    /** 操作人 */
    private final String operator;

    public ProductionOrderStatusEvent(Long productionOrderId, String moNo, String eventCode,
            String fromMoStatus, String toMoStatus, String operator)
    {
        this.productionOrderId = productionOrderId;
        this.moNo = moNo;
        this.eventCode = eventCode;
        this.fromMoStatus = fromMoStatus;
        this.toMoStatus = toMoStatus;
        this.operator = operator;
    }

    public Long getProductionOrderId()
    {
        return productionOrderId;
    }

    public String getMoNo()
    {
        return moNo;
    }

    public String getEventCode()
    {
        return eventCode;
    }

    public String getFromMoStatus()
    {
        return fromMoStatus;
    }

    public String getToMoStatus()
    {
        return toMoStatus;
    }

    public String getOperator()
    {
        return operator;
    }
}
