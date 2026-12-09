package com.bory.pmc.domain.vo;

import java.util.List;

import com.bory.pmc.domain.PmcMpsLine;

/**
 * PMC 主生产计划明细行 VO：MPS 行 + pegging 需求单号
 * <p>
 * pegging 字段（demandNos / demandLineCount）由三次批量查询回填——
 * rel 按 mps_line_id 一次取回、需求行按 demand_line_id 一次取回、需求头按 demand_id 一次取回，
 * 每页固定 3 次查询，不随行数放大。单号而不是需求行ID是给计划员看的答案：
 * 「这批计划量是为哪张订单排的」要能直接对着需求池单据核对。
 * </p>
 * <p>
 * 同一需求单的多条行挂钩到本行时单号去重（demandLineCount 仍是真实行数）。
 * </p>
 *
 * @author bory
 * @date 2026-12-09
 */
public class PmcMpsLineVO extends PmcMpsLine
{
    private static final long serialVersionUID = 1L;

    /** 本行挂钩的需求单号（去重，按需求优先级 → 需求日期排序） */
    private List<String> demandNos;

    /** 本行挂钩的需求明细行数 */
    private Integer demandLineCount;

    public List<String> getDemandNos() { return demandNos; }
    public void setDemandNos(List<String> demandNos) { this.demandNos = demandNos; }

    public Integer getDemandLineCount() { return demandLineCount; }
    public void setDemandLineCount(Integer demandLineCount) { this.demandLineCount = demandLineCount; }
}
