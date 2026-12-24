
package com.bory.weaver.pojo.flow.res.vo;

import java.io.Serializable;
import java.util.List;

public class FlowPageResult
implements Serializable {
    private Integer pageSize;
    private Integer total;
    private Integer current;
    private List<ForwardBackData> data;
    private String module;
    private Integer maxPage;
    private List<BatchAgentResult> batchResult;

    public List<BatchAgentResult> getBatchResult() {
        return this.batchResult;
    }

    public void setBatchResult(List<BatchAgentResult> batchResult) {
        this.batchResult = batchResult;
    }

    public Integer getMaxPage() {
        return this.maxPage;
    }

    public void setMaxPage(Integer maxPage) {
        this.maxPage = maxPage;
    }

    public Integer getPageSize() {
        return this.pageSize;
    }

    public void setPageSize(Integer pageSize) {
        this.pageSize = pageSize;
    }

    public Integer getTotal() {
        return this.total;
    }

    public void setTotal(Integer total) {
        this.total = total;
    }

    public Integer getCurrent() {
        return this.current;
    }

    public void setCurrent(Integer current) {
        this.current = current;
    }

    public List<ForwardBackData> getData() {
        return this.data;
    }

    public void setData(List<ForwardBackData> data) {
        this.data = data;
    }

    public String getModule() {
        return this.module;
    }

    public void setModule(String module) {
        this.module = module;
    }
}

