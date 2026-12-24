package com.bory.gad.affair.seal.vo;

import java.util.ArrayList;
import java.util.List;

/** 用印申请详情视图（主档 + 文件明细 + 申请级附件 + 实际用印记录）。 */
public class SealApplicationDetailVO extends SealApplicationVO {

    private List<SealApplicationDetailRowVO> details = new ArrayList<>();

    private List<SealFileVO> applicationFiles = new ArrayList<>();

    private List<SealUsageRecordVO> usages = new ArrayList<>();

    public List<SealApplicationDetailRowVO> getDetails() { return details; }
    public void setDetails(List<SealApplicationDetailRowVO> details) { this.details = details; }
    public List<SealFileVO> getApplicationFiles() { return applicationFiles; }
    public void setApplicationFiles(List<SealFileVO> applicationFiles) { this.applicationFiles = applicationFiles; }
    public List<SealUsageRecordVO> getUsages() { return usages; }
    public void setUsages(List<SealUsageRecordVO> usages) { this.usages = usages; }
}
