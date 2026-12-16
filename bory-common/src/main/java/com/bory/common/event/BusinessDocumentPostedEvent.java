package com.bory.common.event;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Map;

/**
 * 业务单据过账成功事件。
 * <p>
 * 语义：同事务同步事件。业务模块在单据过账成功（实际写入流水行数 writing &gt; 0）后发布，
 * Spring 的 {@code ApplicationEventPublisher} 直接把事件交给同一线程内的
 * {@code @EventListener}，与发布方共用同一数据库事务。
 * </p>
 * <p>
 * 下游（FMS 凭证自动化，{@code com.bory.fms.gl.listener.BusinessDocumentPostedVoucherListener}）
 * 以"启用模板存在性"为开关：{@code fm_gl_voucher_template} 中配置了对应
 * sourceSystem + sourceType 的启用模板才生成凭证，未配置即零行为变化。
 * 这不是 Outbox，也不是业务事件中心：没有持久化、没有重投、没有跨进程传递；
 * 监听方一旦抛异常，发布方的过账事务整体回滚（审慎口径）。
 * </p>
 * <p>
 * sourceType 约定：常规单据取库存流水 docType（如 STOCK_ISSUE / STOCK_TRANSFER / STOCK_COUNT）；
 * 冲销是原单据的"反向凭证"，sourceType 追加 {@code :REVERSE} 后缀、sourceNo 仍为原单号，
 * 与原始凭证的幂等键（sourceSystem:sourceType:sourceNo）区分，避免撞键。
 * </p>
 *
 * @author bory
 * @date 2026-12-11
 */
public class BusinessDocumentPostedEvent
{
    /** 来源系统：ERP */
    private final String sourceSystem;

    /** 来源业务类型（库存流水 docType；冲销为 docType + ":REVERSE"） */
    private final String sourceType;

    /** 来源业务单据ID */
    private final Long sourceId;

    /** 来源业务单据编号 */
    private final String sourceNo;

    /** 业务日期：作为凭证日期口径；为空时下游回落当天 */
    private final LocalDate bizDate;

    /** 摘要（可空，为空时由模板头摘要兜底） */
    private final String summary;

    /** 过账操作人 */
    private final String operator;

    /** 模板取数变量：变量名 → 金额（amount/inAmount/outAmount/qty 等） */
    private final Map<String, BigDecimal> variables;

    public BusinessDocumentPostedEvent(String sourceSystem, String sourceType, Long sourceId, String sourceNo,
                                       LocalDate bizDate, String summary, String operator,
                                       Map<String, BigDecimal> variables)
    {
        this.sourceSystem = sourceSystem;
        this.sourceType = sourceType;
        this.sourceId = sourceId;
        this.sourceNo = sourceNo;
        this.bizDate = bizDate;
        this.summary = summary;
        this.operator = operator;
        this.variables = variables;
    }

    public String getSourceSystem()
    {
        return sourceSystem;
    }

    public String getSourceType()
    {
        return sourceType;
    }

    public Long getSourceId()
    {
        return sourceId;
    }

    public String getSourceNo()
    {
        return sourceNo;
    }

    public LocalDate getBizDate()
    {
        return bizDate;
    }

    public String getSummary()
    {
        return summary;
    }

    public String getOperator()
    {
        return operator;
    }

    public Map<String, BigDecimal> getVariables()
    {
        return variables;
    }
}
