package com.bory.gad.affair.inspection.vo;

import java.util.ArrayList;
import java.util.List;

/** 行政巡检记录详情视图（含结果明细）。 */
public class InspectionRecordDetailVO extends InspectionRecordVO {

    private List<InspectionResultVO> results = new ArrayList<>();

    public List<InspectionResultVO> getResults() { return results; }
    public void setResults(List<InspectionResultVO> results) { this.results = results; }
}
