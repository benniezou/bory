
package com.bory.weaver.pojo.message.res;

import com.bory.weaver.pojo.message.res.vo.WatchData;

import java.io.Serializable;
import java.util.List;

public class WatchResultVo
implements Serializable {
    private Long pageSize;
    private Long pageNo;
    private Long total;
    private Long totalPage;
    private List<WatchData> data;
    private Long initiationCount;
    private Long doingCount;
    private Long delayCount;
    private Long unReadCount;
    private Long allCount;

    public Long getInitiationCount() {
        return this.initiationCount;
    }

    public void setInitiationCount(Long initiationCount) {
        this.initiationCount = initiationCount;
    }

    public Long getDoingCount() {
        return this.doingCount;
    }

    public void setDoingCount(Long doingCount) {
        this.doingCount = doingCount;
    }

    public Long getDelayCount() {
        return this.delayCount;
    }

    public void setDelayCount(Long delayCount) {
        this.delayCount = delayCount;
    }

    public Long getUnReadCount() {
        return this.unReadCount;
    }

    public void setUnReadCount(Long unReadCount) {
        this.unReadCount = unReadCount;
    }

    public Long getAllCount() {
        return this.allCount;
    }

    public void setAllCount(Long allCount) {
        this.allCount = allCount;
    }

    public Long getPageSize() {
        return this.pageSize;
    }

    public void setPageSize(Long pageSize) {
        this.pageSize = pageSize;
    }

    public Long getPageNo() {
        return this.pageNo;
    }

    public void setPageNo(Long pageNo) {
        this.pageNo = pageNo;
    }

    public Long getTotal() {
        return this.total;
    }

    public void setTotal(Long total) {
        this.total = total;
    }

    public Long getTotalPage() {
        return this.totalPage;
    }

    public void setTotalPage(Long totalPage) {
        this.totalPage = totalPage;
    }

    public List<WatchData> getData() {
        return this.data;
    }

    public void setData(List<WatchData> data) {
        this.data = data;
    }
}

