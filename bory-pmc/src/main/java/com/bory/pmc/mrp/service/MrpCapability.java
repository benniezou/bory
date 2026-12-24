package com.bory.pmc.mrp.service;

/**
 * MRP 域里会改数据的入口（M-01）。
 * <p>
 * 灰度期真正要分开的是"写哪张表"，不是"MRP 能不能写"：
 * 计划运算只落 {@code mrp_plan_run} 与建议快照，出问题重算一次即可清理；
 * 下推工单和转采购申请已经把数据交到 MES / 采购域，回退要跨模块作废单据。
 * 单个布尔开关只能全开或全关，实际运维里要么长期关着没人用，要么一次性全打开。
 * </p>
 *
 * @author bory
 * @date 2026-12-23
 */
public enum MrpCapability
{
    /** 计划运算：写 {@code mrp_plan_run} 与建议/快照行 */
    PLAN_RUN("plan-run", "计划运算"),

    /** 建议忽略（采购建议与生产建议共用）：改建议行状态 */
    SUGGESTION_IGNORE("suggestion-ignore", "建议忽略"),

    /** 生产建议下推工单：跨模块在 MES 建单 */
    WORK_ORDER_PUSH("work-order-push", "建议下推工单"),

    /** 采购建议转采购申请：跨模块在采购域建单 */
    REQUISITION_CONVERT("requisition-convert", "建议转采购申请");

    /** 配置键片段：{@code bory.mrp.write.<configKey>-enabled} */
    private final String configKey;

    /** 报错文案里的中文名，与 Controller 上的 {@code @Log} 标题一致 */
    private final String label;

    MrpCapability(String configKey, String label)
    {
        this.configKey = configKey;
        this.label = label;
    }

    public String configKey()
    {
        return configKey;
    }

    public String label()
    {
        return label;
    }

    /** 该能力的独立开关键；缺省时继承总开关 {@code bory.mrp.write-enabled}。 */
    public String propertyKey()
    {
        return "bory.mrp.write." + configKey + "-enabled";
    }
}
