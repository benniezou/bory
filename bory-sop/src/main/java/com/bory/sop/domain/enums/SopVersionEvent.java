package com.bory.sop.domain.enums;

/**
 * SOP 版本状态机事件（规格 §4.2 事件×转换表）。
 * <p>I3：SCHEDULED→EFFECTIVE、EFFECTIVE→SUPERSEDED 只由发布事务（T1）或定时任务（T2）推动；
 * 服务层只暴露命令，不存在通用状态 UPDATE 接口。</p>
 */
public enum SopVersionEvent
{
    /** 提交审核：DRAFT→REVIEWING */
    SUBMIT,
    /** 审核通过（阶段推进/末轮写 approved_time，状态保持 REVIEWING） */
    APPROVE,
    /** 驳回：REVIEWING→DRAFT（审核结论 REJECTED） */
    REJECT,
    /** 退回：REVIEWING→DRAFT（审核结论 RETURNED） */
    RETURN,
    /** 发布：REVIEWING→EFFECTIVE（effective&lt;=now）或 SCHEDULED（T1） */
    PUBLISH,
    /** 到期生效（T2 定时）：SCHEDULED→EFFECTIVE */
    SCHEDULE_ARRIVE,
    /** 自然失效（T2 定时）：EFFECTIVE→SUPERSEDED */
    NATURAL_EXPIRE,
    /** 暂停：任意活跃态→SUSPENDED */
    SUSPEND,
    /** 恢复：SUSPENDED→EFFECTIVE/SCHEDULED（G07 双情形） */
    RESUME,
    /** 顶替：EFFECTIVE→SUPERSEDED，仅发布事务推动（I3） */
    SUPERSEDE,
    /** 废止：DRAFT/…/SUPERSEDED→RETIRED，不可回 */
    RETIRE;
}
