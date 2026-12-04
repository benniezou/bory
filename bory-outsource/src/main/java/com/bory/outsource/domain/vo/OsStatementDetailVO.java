package com.bory.outsource.domain.vo;

import java.util.List;

import com.bory.outsource.domain.OsCostRecord;
import com.bory.outsource.domain.OsReconcileStatement;

/**
 * 委外对账单聚合详情：主档 + 对账费用明细。
 * <p>费用明细按生成时回写的 reconcile_no 匹配，开具/付款后仍可追溯当月费用构成。</p>
 *
 * @author bory
 * @date 2026-12-02
 */
public class OsStatementDetailVO
{
    /** 对账单主档 */
    private OsReconcileStatement statement;

    /** 对账费用明细 */
    private List<OsCostRecord> costs;

    public OsReconcileStatement getStatement()
    {
        return statement;
    }

    public void setStatement(OsReconcileStatement statement)
    {
        this.statement = statement;
    }

    public List<OsCostRecord> getCosts()
    {
        return costs;
    }

    public void setCosts(List<OsCostRecord> costs)
    {
        this.costs = costs;
    }
}
