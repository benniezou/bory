package com.bory.mes.production.domain.dto;

import java.util.List;

import jakarta.validation.Valid;

/**
 * 巡检任务提交/暂存入参
 * <p>
 * 暂存只落实测值与备注，不改任务生命周期；正式提交做必检/异常描述校验，
 * 有不合格项时联动品保模块生成 NCR。defectLevel/defectSummary 缺省按 MAJOR / 自动汇总。
 * </p>
 *
 * @author bory
 * @date 2026-12-02
 */
public class ProdInspTaskSubmitDTO
{
    /** 明细提交行（必须覆盖当前任务全部明细） */
    private List<@Valid ProdInspTaskItemSubmitDTO> items;

    /** 现场执行备注/异常总述 */
    private String execRemark;

    /** NCR 缺陷等级（CR/MAJOR/MINOR，空则 MAJOR） */
    private String defectLevel;

    /** NCR 不合格现象描述（空则按不合格项自动汇总） */
    private String defectSummary;

    public List<ProdInspTaskItemSubmitDTO> getItems() { return items; }
    public void setItems(List<ProdInspTaskItemSubmitDTO> items) { this.items = items; }

    public String getExecRemark() { return execRemark; }
    public void setExecRemark(String execRemark) { this.execRemark = execRemark; }

    public String getDefectLevel() { return defectLevel; }
    public void setDefectLevel(String defectLevel) { this.defectLevel = defectLevel; }

    public String getDefectSummary() { return defectSummary; }
    public void setDefectSummary(String defectSummary) { this.defectSummary = defectSummary; }
}
