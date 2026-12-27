package com.bory.common.esop.port;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;

/**
 * SOP 内容只读端口（ESOP 侧消费方定义形状、bory-sop 提供方适配实现）。
 * <p>
 * MES ESOP 匹配/执行需要读取 SOP 主档、版本与步骤内容，但按模块纪律
 * bory-mes 不得 import com.bory.sop（跨业务边默认全禁，端口反转走 bory-common 底座）。
 * 消费方以 {@code ObjectProvider<SopContentQueryPort>} 可选注入：
 * 端口缺席或返回 null 时，ESOP 侧按「关联异常/MISSING」语义处理——
 * 悬空引用不阻断（候选记 MISSING 行），与规格 §2 表清单/§8.3 候选四态一致。
 * </p>
 *
 * @author bory
 * @date 2026-12-28
 */
public interface SopContentQueryPort
{
    /**
     * 按 sopId 取主档摘要；不存在返回 null（悬空引用，调用方记 MISSING，不抛不阻断）。
     */
    SopMasterSummary findMaster(Long sopId);

    /**
     * 按版本 id 取版本快照视图（含步骤清单）；不存在返回 null。
     */
    SopVersionView findVersion(Long versionId);

    /**
     * 查询 SOP 在指定时刻的当前有效版本（version_status=EFFECTIVE 且区间覆盖 at，左闭右开）；
     * 无有效版本返回 null。
     */
    SopVersionView findCurrentEffectiveVersion(Long sopId, LocalDateTime at);
}
