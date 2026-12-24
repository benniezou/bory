
package com.bory.weaver.pojo.flow.res.vo;

import java.io.Serializable;

public class RequestFlowChart
implements Serializable {
    private String chartUrl;

    public String getChartUrl() {
        return this.chartUrl;
    }

    public void setChartUrl(String chartUrl) {
        this.chartUrl = chartUrl;
    }
}

