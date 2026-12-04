
package com.bory.weaver.pojo.calendar.res.vo;

import java.io.Serializable;
import java.util.List;

public class CalendarResultData
implements Serializable {
    private Integer pageNo;
    private Integer pageSize;
    private List<CalendarResult> result;
    private String totalCount;
    private boolean hasNext;
    private Integer first;
    private String totalPages;
    private Integer prePage;
    private boolean hasPre;
    private Integer nextPage;

    public Integer getPageNo() {
        return this.pageNo;
    }

    public void setPageNo(Integer pageNo) {
        this.pageNo = pageNo;
    }

    public Integer getPageSize() {
        return this.pageSize;
    }

    public void setPageSize(Integer pageSize) {
        this.pageSize = pageSize;
    }

    public List<CalendarResult> getResult() {
        return this.result;
    }

    public void setResult(List<CalendarResult> result) {
        this.result = result;
    }

    public String getTotalCount() {
        return this.totalCount;
    }

    public void setTotalCount(String totalCount) {
        this.totalCount = totalCount;
    }

    public boolean isHasNext() {
        return this.hasNext;
    }

    public void setHasNext(boolean hasNext) {
        this.hasNext = hasNext;
    }

    public Integer getFirst() {
        return this.first;
    }

    public void setFirst(Integer first) {
        this.first = first;
    }

    public String getTotalPages() {
        return this.totalPages;
    }

    public void setTotalPages(String totalPages) {
        this.totalPages = totalPages;
    }

    public Integer getPrePage() {
        return this.prePage;
    }

    public void setPrePage(Integer prePage) {
        this.prePage = prePage;
    }

    public boolean isHasPre() {
        return this.hasPre;
    }

    public void setHasPre(boolean hasPre) {
        this.hasPre = hasPre;
    }

    public Integer getNextPage() {
        return this.nextPage;
    }

    public void setNextPage(Integer nextPage) {
        this.nextPage = nextPage;
    }
}

