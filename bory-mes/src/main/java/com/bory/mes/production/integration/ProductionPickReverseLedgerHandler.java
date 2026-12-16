package com.bory.mes.production.integration;

import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.bory.common.exception.ServiceException;
import com.bory.inventory.domain.InventoryIssue;
import com.bory.inventory.domain.InventoryIssueItem;
import com.bory.inventory.spi.InventoryIssueReverseHandler;
import com.bory.mes.production.domain.ProductionOrderMaterial;
import com.bory.mes.production.mapper.ProductionOrderMaterialMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 生产领料红冲回写工单用料台账（BORY-12-0178）。
 * <p>
 * 领料过账时 {@code ProductionOrderServiceImpl.pickMaterials} 按来源行累加
 * production_order_material.issued_qty；库存侧红冲只回补余额与预占、不动该列，
 * 于是「库存已红冲、工单仍记已领料」，超领/欠料与 MRP 毛需求（需求 − 已领 + 已退）全部失真。
 * 这里在红冲同一事务内按明细行 source_line_id 精确匹配用料行做减法回写。
 * </p>
 * <p>
 * 口径：回退量 = 明细行实际出库量（同源行多行先汇总，再落一条条件更新，
 * 避免同事务内自己撞自己的 CAS）；台账原值读不到（行已删除或归属别的工单）
 * 只留痕跳过——数量本就不该由这张单贡献，硬造行或整笔失败都不是正确姿势。
 * 台账量小于回退量时夹紧 0 落库并 warn，绝不写负数。
 * 更新 where 带读到的 issued_qty 原值，未命中即并发变更，抛错让整笔红冲回滚。
 * 工单状态（完工/关闭是否允许回退）属业务裁定，这里不改状态、只回写数量。
 * 预占已由 {@code reverseIssue} 经 restoreReservation 回补，此处不再重复调整 reserved_qty。
 * </p>
 *
 * @author bory
 * @date 2026-12-13
 */
@Component
public class ProductionPickReverseLedgerHandler implements InventoryIssueReverseHandler
{
    private static final Logger log = LoggerFactory.getLogger(ProductionPickReverseLedgerHandler.class);

    /** 出库类型：生产领料（与 InventoryIssueServiceImpl.ALLOWED_TYPES 同口径） */
    private static final String ISSUE_TYPE_PICK = "PRODUCTION_PICK";

    /** 来源单据类型：生产工单（与 ProductionOrderServiceImpl.SOURCE_DOC_TYPE 同口径） */
    private static final String SOURCE_DOC_TYPE = "PRODUCTION_ORDER";

    @Autowired
    private ProductionOrderMaterialMapper moMaterialMapper;

    @Override
    public boolean supports(InventoryIssue issue)
    {
        return issue != null
                && ISSUE_TYPE_PICK.equals(issue.getIssueType())
                && SOURCE_DOC_TYPE.equals(issue.getSourceDocType())
                && issue.getSourceDocId() != null;
    }

    @Override
    public void onIssueReversed(InventoryIssue issue, List<InventoryIssueItem> items, String operator)
    {
        if (!supports(issue))
        {
            return;
        }
        Map<Long, BigDecimal> qtyByLine = new LinkedHashMap<>();
        for (InventoryIssueItem item : items == null ? List.<InventoryIssueItem>of() : items)
        {
            if (item == null)
            {
                continue;
            }
            if (item.getSourceLineId() == null)
            {
                log.warn("出库单[{}]第 {} 行无来源工单用料行，红冲不回写工单用料台账（物料 {}，数量 {}）",
                        issue.getIssueNo(), item.getLineNo(), item.getMaterialCode(), plain(item.getIssueQty()));
                continue;
            }
            if (item.getIssueQty() == null || item.getIssueQty().signum() <= 0)
            {
                log.warn("出库单[{}]第 {} 行出库数量无效（{}），红冲不回写工单用料台账",
                        issue.getIssueNo(), item.getLineNo(), plain(item.getIssueQty()));
                continue;
            }
            qtyByLine.merge(item.getSourceLineId(), item.getIssueQty(), BigDecimal::add);
        }
        if (qtyByLine.isEmpty())
        {
            return;
        }
        int rolled = 0;
        for (Map.Entry<Long, BigDecimal> entry : qtyByLine.entrySet())
        {
            rolled += rollbackIssuedQty(issue, entry.getKey(), entry.getValue(), operator);
        }
        log.info("出库单[{}]红冲回写工单[{}]用料台账：命中 {} 行，实际回写 {} 行，操作人 {}",
                issue.getIssueNo(), issue.getSourceDocNo(), qtyByLine.size(), rolled, operator);
    }

    /**
     * 单行回退：读台账原值 → 夹紧 → 带原值条件的减法更新。
     *
     * @return 1 表示已回写，0 表示留痕跳过
     */
    private int rollbackIssuedQty(InventoryIssue issue, Long lineId, BigDecimal reverseQty, String operator)
    {
        ProductionOrderMaterial line = moMaterialMapper.selectById(lineId);
        if (line == null)
        {
            log.warn("工单[{}]用料行[{}]不存在或已删除，跳过红冲台账回写（出库单[{}]第该来源行数量 {}）",
                    issue.getSourceDocNo(), lineId, issue.getIssueNo(), plain(reverseQty));
            return 0;
        }
        if (!issue.getSourceDocId().equals(line.getMoId()))
        {
            log.warn("工单用料行[{}]归属工单[{}]，与出库单[{}]来源工单[{}]不一致，跳过红冲台账回写",
                    lineId, line.getMoId(), issue.getIssueNo(), issue.getSourceDocId());
            return 0;
        }
        BigDecimal current = line.getIssuedQty() == null ? BigDecimal.ZERO : line.getIssuedQty();
        if (current.signum() <= 0)
        {
            log.warn("工单用料行[{}]已领量为 {}，出库单[{}]红冲无需回写",
                    lineId, plain(current), issue.getIssueNo());
            return 0;
        }
        BigDecimal target = current.subtract(reverseQty);
        if (target.signum() < 0)
        {
            log.warn("工单用料行[{}]已领量 {} 小于红冲回退量 {}，按 0 落库（出库单[{}]，工单[{}]）",
                    lineId, plain(current), plain(reverseQty), issue.getIssueNo(), issue.getSourceDocNo());
            target = BigDecimal.ZERO;
        }
        int rows = moMaterialMapper.update(null, new LambdaUpdateWrapper<ProductionOrderMaterial>()
                .set(ProductionOrderMaterial::getIssuedQty, target)
                .set(ProductionOrderMaterial::getUpdateBy, operator)
                .set(ProductionOrderMaterial::getGmtModified, new Date())
                .eq(ProductionOrderMaterial::getId, lineId)
                .eq(ProductionOrderMaterial::getIssuedQty, current));
        if (rows == 0)
        {
            throw new ServiceException("工单用料行[" + lineId + "]台账已领量发生并发变更，领料红冲回写失败，请重试红冲");
        }
        return 1;
    }

    private static String plain(BigDecimal value)
    {
        return value == null ? "null" : value.stripTrailingZeros().toPlainString();
    }
}
