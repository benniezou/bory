
package com.bory.weaver.pojo.form.params;

import com.bory.weaver.pojo.form.params.vo.DataMapDetail;

import java.io.Serializable;
import java.util.List;

public class DataInfoDataMapVo
implements Serializable {
    private List<DataMapDetail> dataDetails;

    public List<DataMapDetail> getDataDetails() {
        return this.dataDetails;
    }

    public void setDataDetails(List<DataMapDetail> dataDetails) {
        this.dataDetails = dataDetails;
    }
}

