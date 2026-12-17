package com.bory.gad.affair.seal.vo;

import java.util.ArrayList;
import java.util.List;

/** 用印申请详情视图（含实际用印记录）。 */
public class SealApplicationDetailVO extends SealApplicationVO {

    private List<SealUsageRecordVO> usages = new ArrayList<>();

    public List<SealUsageRecordVO> getUsages() { return usages; }
    public void setUsages(List<SealUsageRecordVO> usages) { this.usages = usages; }
}
