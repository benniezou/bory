package com.bory.mes.production.service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import com.bory.mes.production.domain.ProductionOrderMaterial;
import com.bory.mes.production.domain.vo.MoShortageSuggestionVO;

/**
 * 工单对 MRP 领域的出口端口（依赖反转）
 * <p>
 * MRP 运算与采购/生产建议已迁入 bory-pmc（com.bory.pmc.mrp.*），而 pmc 依赖 mes，
 * 故由 mes 侧定义端口、pmc 侧提供适配实现，避免 mes 反向依赖 pmc 形成模块环。
 * 缺口建议以快照 VO 返回，保持对前端既有字段结构不变。
 * </p>
 *
 * @author bory
 * @date 2026-12-16
 */
public interface ProductionOrderMrpPort
{
    /** 触发来源：工单下达 */
    String TRIGGER_MO_RELEASE = "MO_RELEASE";

    /** 触发来源：工单作废 */
    String TRIGGER_MO_VOID = "MO_VOID";

    /** 触发来源：工单完工 */
    String TRIGGER_MO_COMPLETE = "MO_COMPLETE";

    /**
     * 查询工单下仍处于 OPEN 的采购建议（同一物料取最早一条）。
     *
     * @param moId 工单ID
     * @return 物料ID → OPEN 建议快照
     */
    Map<Long, MoShortageSuggestionVO> openPurchaseSuggestions(Long moId);

    /**
     * 下达锁料缺口落库：按物料新增或更新 OPEN 采购建议。
     *
     * @param command 缺口落库命令
     * @return 本次涉及的建议单快照
     */
    List<MoShortageSuggestionVO> applyReleaseShortage(ReleaseShortageCommand command);

    /**
     * 忽略一条采购建议（状态置 IGNORED 并记录原因）。
     *
     * @param suggestionId 建议ID
     * @param remark       忽略原因
     * @param operator     操作人
     */
    void ignorePurchaseSuggestion(Long suggestionId, String remark, String operator);

    /**
     * MRP 下推工单作废：关联生产建议回到 OPEN 并物理删除下推关系行。
     *
     * @param moId     工单ID
     * @param operator 操作人
     */
    void restoreConvertedSuggestions(Long moId, String operator);

    /**
     * 在当前事务提交后异步触发一次 MRP 联动重算。
     *
     * @param triggerSource 触发来源（MO_RELEASE / MO_VOID / MO_COMPLETE）
     * @param bizNo         触发业务单号（工单号）
     * @param affectedItems 受影响物料编码（逗号分隔，可空）
     */
    void triggerLinkedRecalc(String triggerSource, String bizNo, String affectedItems);

    /**
     * 下达锁料缺口落库命令
     */
    record ReleaseShortageCommand(Long moId, String moNo, LocalDate planEndDate, String operator,
            Map<Long, BigDecimal> requiredByMaterial, Map<Long, BigDecimal> shortageByMaterial,
            Map<Long, ProductionOrderMaterial> refLineByMaterial)
    {
    }
}
