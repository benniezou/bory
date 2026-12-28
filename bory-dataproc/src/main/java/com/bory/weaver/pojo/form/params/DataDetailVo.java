
package com.bory.weaver.pojo.form.params;

import com.bory.weaver.pojo.form.params.vo.ReportDetail;

import java.io.Serializable;
import java.util.List;

public class DataDetailVo
implements Serializable {
    private List<ReportDetail> dataDetails;

    public List<ReportDetail> getDataDetails() {
        return this.dataDetails;
    }

    public void setDataDetails(List<ReportDetail> dataDetails) {
        this.dataDetails = dataDetails;
    }
}

