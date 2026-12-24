package com.bory.dataproc.outbound.domain;

/**
 * 外呼任务状态机。前后端与 sys_dict 字典都按这套枚举，不再各写一套。
 *
 * <pre>
 *   PENDING ──claim──▶ RUNNING ──2xx──▶ SUCCESS
 *      ▲                  │──4xx/安全拒──▶ FAILED_PERMANENT
 *      │                  │──可重试且未超次数──▶ RETRY_WAIT ─┘（回到 PENDING 之后的到期捞取）
 *      │                  │──超过 max_attempts──▶ DEAD_LETTER
 *      └──requeue/回收────┘
 *   CANCELLED：人工取消，终态
 * </pre>
 *
 * @author bory
 */
public enum OutboundStatus
{
    PENDING,
    RUNNING,
    RETRY_WAIT,
    SUCCESS,
    FAILED_PERMANENT,
    DEAD_LETTER,
    CANCELLED;

    /** 终态：租户待执行配额在这里才释放 */
    public boolean isTerminal()
    {
        return this == SUCCESS || this == FAILED_PERMANENT || this == DEAD_LETTER || this == CANCELLED;
    }
}
