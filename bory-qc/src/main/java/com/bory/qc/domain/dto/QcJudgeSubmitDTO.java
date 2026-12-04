package com.bory.qc.domain.dto;

import java.util.ArrayList;
import java.util.List;

/**
 * 检验判定提交：一次判定结清一个检验批的全部待检库存
 * <p>
 * decisions 必须覆盖该批所有 quality_insp_stock_link 行，每行数量守恒；
 * items 为实测结果（可空）。判定、库存状态转换、NCR 生成同事务完成。
 * </p>
 *
 * @author bory
 * @date 2026-12-01
 */
public class QcJudgeSubmitDTO
{
    /** 检验批ID */
    private Long inspId;

    /** 质量判定结论：PASS/PARTIAL_PASS/REJECT/CONCESSION */
    private String inspResult;

    /** 缺陷等级：CR/MAJOR/MINOR（有冻结数量时使用，缺省 MAJOR） */
    private String defectLevel;

    /** 不合格现象描述（NCR 摘要，缺省使用系统文案） */
    private String defectSummary;

    /** 各待检库存行的合格/冻结拆分 */
    private List<QcJudgeDecision> decisions = new ArrayList<>();

    /** 实测结果（可空） */
    private List<QcResultItem> items = new ArrayList<>();

    public Long getInspId() { return inspId; }
    public void setInspId(Long inspId) { this.inspId = inspId; }

    public String getInspResult() { return inspResult; }
    public void setInspResult(String inspResult) { this.inspResult = inspResult; }

    public String getDefectLevel() { return defectLevel; }
    public void setDefectLevel(String defectLevel) { this.defectLevel = defectLevel; }

    public String getDefectSummary() { return defectSummary; }
    public void setDefectSummary(String defectSummary) { this.defectSummary = defectSummary; }

    public List<QcJudgeDecision> getDecisions() { return decisions; }
    public void setDecisions(List<QcJudgeDecision> decisions) { this.decisions = decisions; }

    public List<QcResultItem> getItems() { return items; }
    public void setItems(List<QcResultItem> items) { this.items = items; }
}
