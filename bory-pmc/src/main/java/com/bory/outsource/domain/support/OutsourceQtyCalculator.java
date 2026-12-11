package com.bory.outsource.domain.support;

import com.bory.common.exception.ServiceException;
import com.bory.outsource.domain.vo.OutsourceQtySplit;

import java.math.BigDecimal;
import java.util.Set;

/**
 * 委外质检数量派生：把报检量拆成有效入库 / 冻结 / 判废。
 * <p>让步接收的不良量进入有效入库；返修进入冻结等待重收；判废进入报废。
 * 入口校验 合格+不良=报检，出口再逐项断言 有效+冻结+判废=报检；
 * 出口校验为防御性断言（入口成立时代数恒成立），防止后续分支改动时静默破坏守恒。</p>
 *
 * @author bory
 * @date 2026-12-02
 */
public final class OutsourceQtyCalculator
{
    private static final Set<String> DISPOSE_METHODS = Set.of("REWORK", "CONCESSION", "SCRAP");

    private OutsourceQtyCalculator() { }

    public static OutsourceQtySplit split(BigDecimal inspectionQty, BigDecimal qualifiedQty,
            BigDecimal rejectedQty, String disposeMethod)
    {
        BigDecimal inspection = nz(inspectionQty);
        BigDecimal qualified = nz(qualifiedQty);
        BigDecimal rejected = nz(rejectedQty);
        if (qualified.add(rejected).compareTo(inspection) != 0)
        {
            throw new ServiceException("OS_QC_QTY_MISMATCH: 合格量 + 不良量必须等于报检量");
        }
        if (rejected.signum() < 0 || qualified.signum() < 0)
        {
            throw new ServiceException("OS_QC_QTY_NEGATIVE: 质检数量不能为负");
        }
        if (disposeMethod != null && !DISPOSE_METHODS.contains(disposeMethod))
        {
            throw new ServiceException("OS_QC_DISPOSE_INVALID: 处置方式只能是 REWORK/CONCESSION/SCRAP");
        }
        boolean concession = "CONCESSION".equals(disposeMethod);
        boolean scrap = "SCRAP".equals(disposeMethod);
        if (scrap && rejected.signum() == 0 && inspection.signum() > 0)
        {
            throw new ServiceException("OS_QC_SCRAP_WITHOUT_REJECT: 判废数量必须大于0");
        }
        if (!concession && !scrap && rejected.signum() > 0 && disposeMethod == null)
        {
            throw new ServiceException("OS_QC_DISPOSE_REQUIRED: 存在不良品时必须选择处置方式");
        }
        BigDecimal effective = concession ? qualified.add(rejected) : qualified;
        BigDecimal hold = scrap || concession ? BigDecimal.ZERO : rejected;
        BigDecimal scrapQty = scrap ? rejected : BigDecimal.ZERO;
        // 防御性断言：入口守恒成立时本式代数恒成立，保留以便未来分支改动时尽早暴露
        if (effective.add(hold).add(scrapQty).compareTo(inspection) != 0)
        {
            throw new ServiceException("OS_QC_QTY_NOT_CONSERVED: 有效入库 + 冻结 + 判废必须等于报检量");
        }
        return new OutsourceQtySplit(effective, hold, scrapQty);
    }

    private static BigDecimal nz(BigDecimal v)
    {
        return v == null ? BigDecimal.ZERO : v;
    }
}
