package com.bory.system.service;

/**
 * 业务编码中心 服务层（文档 §6.6 的 BusinessCodeService）
 * <p>
 * 业务编码与雪花主键分离：雪花 id 只做库内关联，编码给人看、用于打印与外部对接，
 * 业务表自己的编码列必须建唯一索引（文档 §六 开头）。
 *
 * @author bory
 */
public interface IBusinessCodeService
{
    /**
     * 按规则取一个业务编码
     * <p>
     * 取号即占号：本方法会推进流水，不做「预览不占号」的语义（文档 §6.6 末段：
     * 除非产品明确要求预占号，否则不要把预览接口设计成真的消耗流水）。
     * 取号跑在自己的事务里（实现用 REQUIRES_NEW，裁定依据 out/DIVERGENCE.md D19）：
     * 单据保存失败时流水不回退——允许出现空号，但已打印进附件/条码的号不会被第二张单拿到。
     * 因此必须**跨 bean 注入本接口**调用：同类内部 this 调用不过 Spring 代理，传播会静默失效。
     *
     * @param ruleCode 规则标识（sys_code_rule.rule_code，如 MATERIAL/BOM/CUSTOMER）
     * @return 业务编码，如 MAT-202611-00001
     */
    public String generate(String ruleCode);
}
