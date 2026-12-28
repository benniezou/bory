
package com.bory.weaver.pojo.workreport.res;

import com.bory.weaver.pojo.MessageResult;
import com.bory.weaver.pojo.workreport.res.vo.ReportVo;

import java.util.List;

public class WorkReportResultVo
extends MessageResult {
    private String reportId;
    private List<ReportVo> data;

    public String getReportId() {
        return this.reportId;
    }

    public void setReportId(String reportId) {
        this.reportId = reportId;
    }

    public List<ReportVo> getData() {
        return this.data;
    }

    public void setData(List<ReportVo> data) {
        this.data = data;
    }
}

