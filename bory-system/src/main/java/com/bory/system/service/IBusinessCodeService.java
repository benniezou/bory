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

    /**
     * 当前周期的编码前缀（含末尾分隔符，如 {@code MRP-202612-}），不占号。
     * <p>
     * 取号守卫用它回查业务表在该前缀下的存量最大流水（BORY-12-0119 / N-215）：
     * 存量单号可能来自迁移、导入或另一套发号引擎，流水落后时直接递增会撞业务表唯一键。
     * 规则缺失、停用或配置非法时与 {@link #generate(String)} 一样抛 {@code ServiceException}——
     * 宁可对不齐，也不能静默按猜测的前缀去查。
     *
     * @param ruleCode 规则标识（sys_code_rule.rule_code）
     * @return 当前周期前缀，如 MAT-202611-
     */
    public String currentPrefix(String ruleCode);

    /**
     * 把当期流水下界抬到 {@code minimumValue}，只升不降、不占号、不写日志。
     * <p>
     * 事务传播必须是 REQUIRES_NEW，与 {@link #generate(String)} 同理且更刚性：本方法持有的流水行锁
     * 若留在调用方事务里，随后走独立连接的 {@code generate} 会在同一行上等锁，形成跨连接自锁（锁超时才醒）。
     *
     * @param ruleCode      规则标识
     * @param minimumValue  业务表当前周期内已占用的最大流水；小于 1 时不做任何事
     */
    public void ensureMinimum(String ruleCode, long minimumValue);
}
