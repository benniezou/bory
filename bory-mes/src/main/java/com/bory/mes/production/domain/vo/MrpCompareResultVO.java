package com.bory.mes.production.domain.vo;

import java.util.List;

import com.bory.mes.production.domain.MrpPlanRun;

/**
 * MRP 批次对比结果：两侧批次快照 + 物料级差异行 + 变化计数汇总
 * <p>
 * rows 已由 Service 完成 delta 与 changeType 判定，前端只负责渲染与筛选。
 * </p>
 *
 * @author bory
 * @date 2026-12-03
 */
public class MrpCompareResultVO
{
    /** 基准批次（A） */
    private MrpPlanRun runA;

    /** 对比批次（B） */
    private MrpPlanRun runB;

    /** 物料行总数 */
    private int totalRows;

    /** 新增缺口物料数（A 无缺口、B 有缺口） */
    private int addedCount;

    /** 缺口消失物料数（A 有缺口、B 无缺口） */
    private int removedCount;

    /** 数量变化物料数 */
    private int changedCount;

    /** 无变化物料数 */
    private int unchangedCount;

    /** 物料级差异行（按物料编码升序） */
    private List<MrpCompareRowVO> rows;

    public MrpPlanRun getRunA() { return runA; }
    public void setRunA(MrpPlanRun runA) { this.runA = runA; }

    public MrpPlanRun getRunB() { return runB; }
    public void setRunB(MrpPlanRun runB) { this.runB = runB; }

    public int getTotalRows() { return totalRows; }
    public void setTotalRows(int totalRows) { this.totalRows = totalRows; }

    public int getAddedCount() { return addedCount; }
    public void setAddedCount(int addedCount) { this.addedCount = addedCount; }

    public int getRemovedCount() { return removedCount; }
    public void setRemovedCount(int removedCount) { this.removedCount = removedCount; }

    public int getChangedCount() { return changedCount; }
    public void setChangedCount(int changedCount) { this.changedCount = changedCount; }

    public int getUnchangedCount() { return unchangedCount; }
    public void setUnchangedCount(int unchangedCount) { this.unchangedCount = unchangedCount; }

    public List<MrpCompareRowVO> getRows() { return rows; }
    public void setRows(List<MrpCompareRowVO> rows) { this.rows = rows; }
}
