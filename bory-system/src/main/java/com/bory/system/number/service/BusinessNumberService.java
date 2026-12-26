package com.bory.system.number.service;

import java.util.List;
import java.util.Map;
import com.bory.common.port.BusinessNumberPort;
import com.bory.system.number.domain.NumberRule;
import com.bory.system.number.domain.NumberRuleSegment;

/**
 * 统一业务编码生成服务（Business Number Engine 对外唯一入口）
 * <p>
 * 业务模块只提交「业务类型 + 上下文」，不得自己拼接编码、维护流水或绑定规则版本：
 * 规则匹配（条件 + 优先级）、片段渲染、流水分配、生成日志全部在本服务内完成。
 * <p>
 * 事务契约：{@link #generate} 与调用方同事务（REQUIRED），业务主表插入失败时
 * 流水分配一并回滚；需要「取号不回退、允许空号」的旧语义请继续使用 IBusinessCodeService。
 *
 * @author bory
 */
public interface BusinessNumberService extends BusinessNumberPort
{
    /**
     * 正式生成业务编码（匹配规则、消耗流水、写生成日志）
     *
     * @param businessType 业务类型，如 PURCHASE_ORDER
     * @param context      业务上下文（字段须在编码字段目录内；可传 businessDate=LocalDate/yyyy-MM-dd
     *                     指定业务日期，不传取系统当天）
     * @return 生成的业务编码
     */
    String generate(String businessType, Map<String, Object> context);

    /**
     * 正式生成业务编码并关联业务主键（日志可反查来源单据）
     *
     * @param businessType 业务类型
     * @param context      业务上下文
     * @param businessId   业务数据雪花ID（可空：取号时业务尚未落库）
     * @return 生成的业务编码
     */
    String generate(String businessType, Map<String, Object> context, Long businessId);

    /**
     * 预览已保存规则的编码（不消耗流水；缺失字段显示 [field] 占位符）
     *
     * @param ruleCode 规则标识
     * @param context  模拟业务上下文
     * @return 预览编码
     */
    String preview(String ruleCode, Map<String, Object> context);

    /**
     * 抬升指定业务类型的流水下界（存量单号高于序列时的自愈，不分配流水、不写生成日志）。
     * <p>
     * 仅当当前周期/流水范围的行值小于 minimumValue 时更新；行不存在时以 minimumValue 建行。
     * 与 {@link #generate} 同事务，随后分配的第一个流水为 minimumValue + step。
     *
     * @param businessType 业务类型
     * @param context      业务上下文（流水范围与业务日期口径同 generate）
     * @param minimumValue 已使用的最大流水值
     */
    void ensureMinimum(String businessType, Map<String, Object> context, long minimumValue);

    /**
     * 预览设计器中的规则（未保存的 rule + segments 也可预览，不消耗流水）
     *
     * @param rule     规则头（id 可空）
     * @param segments 片段组合
     * @param context  模拟业务上下文
     * @return 预览编码
     */
    String previewDraft(NumberRule rule, List<NumberRuleSegment> segments, Map<String, Object> context);
}
