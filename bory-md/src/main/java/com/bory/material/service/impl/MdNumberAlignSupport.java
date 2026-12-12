package com.bory.material.service.impl;

import java.util.Map;
import java.util.function.Function;

import com.bory.system.number.service.BusinessNumberService;

/**
 * 统一编码中心取号守卫（BORY-12-0135 / Q062，口径对齐 Q048 · BORY-12-0119）：
 * 存量物料编码 / BOM 单号可能来自迁移、导入或外部写入（无 sys_number_log 发号记录），
 * sys_number_sequence 落后业务表最大流水时，直接 generate 会发出已占用的编码并撞
 * uk_material_code / uk_bom_no 唯一键（Duplicate entry 500）。取号前先按预览编码解析
 * 当前周期前缀，查出该前缀下存量最大流水并抬升序列下界（只升不降）；无存量时不做任何更新。
 * 与 {@code ProductionOrderServiceImpl#alignSequenceWithExisting} 同口径，差异仅在
 * BOM 编码（B + 纯数字流水）没有 '-' 分隔符，前缀取预览编码的头部非数字段。
 */
final class MdNumberAlignSupport
{
    private MdNumberAlignSupport()
    {
    }

    /**
     * 取号前把序列下界对齐业务表存量最大流水。
     *
     * @param businessNumberService 统一编码中心服务
     * @param businessType          业务类型（sys_number_rule.business_type）
     * @param numberContext         取号上下文（与后续 generate 共用同一份，保证周期键一致）
     * @param maxSerialFinder       入参为流水前缀、返回该前缀下存量最大流水（可空）
     */
    static void alignBeforeGenerate(BusinessNumberService businessNumberService, String businessType,
            Map<String, Object> numberContext, Function<String, Long> maxSerialFinder)
    {
        String prefix = resolveSerialPrefix(businessNumberService.preview(businessType, numberContext));
        if (prefix == null)
        {
            return;
        }
        Long maxSerial = maxSerialFinder.apply(prefix);
        if (maxSerial != null && maxSerial > 0)
        {
            businessNumberService.ensureMinimum(businessType, numberContext, maxSerial);
        }
    }

    /**
     * 从预览编码解析「流水号之前的前缀」：带 '-' 的格式（MAT-202612-00006）取最后一个
     * '-' 之前的内容（含分隔符，供 LIKE/LEFT 前缀匹配）；无 '-' 的格式（B7179）取头部
     * 连续非数字段。识别不出（空串、纯数字等）返回 null，调用方跳过守卫。
     */
    static String resolveSerialPrefix(String preview)
    {
        if (preview == null || preview.isEmpty())
        {
            return null;
        }
        int dash = preview.lastIndexOf('-');
        if (dash >= 0 && dash < preview.length() - 1)
        {
            return preview.substring(0, dash + 1);
        }
        int i = 0;
        while (i < preview.length() && !Character.isDigit(preview.charAt(i)))
        {
            i++;
        }
        return (i > 0 && i < preview.length()) ? preview.substring(0, i) : null;
    }
}
