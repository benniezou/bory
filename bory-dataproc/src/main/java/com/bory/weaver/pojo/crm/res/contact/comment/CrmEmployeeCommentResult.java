
package com.bory.weaver.pojo.crm.res.contact.comment;

import java.io.Serializable;
import java.util.List;

public class CrmEmployeeCommentResult
implements Serializable {
    private Long pageNo;
    private Long pageSize;
    private Long totalCount;
    private boolean hasNext;
    private Long totalPages;
    private Long nextPage;
    private boolean hasPre;
    private Long prePage;
    private Long first;
    private List<CrmEmployeeComment> result;

    public Long getPageNo() {
        return this.pageNo;
    }

    public void setPageNo(Long pageNo) {
        this.pageNo = pageNo;
    }

    public Long getPageSize() {
        return this.pageSize;
    }

    public void setPageSize(Long pageSize) {
        this.pageSize = pageSize;
    }

    public Long getTotalCount() {
        return this.totalCount;
    }

    public void setTotalCount(Long totalCount) {
        this.totalCount = totalCount;
    }

    public boolean isHasNext() {
        return this.hasNext;
    }

    public void setHasNext(boolean hasNext) {
        this.hasNext = hasNext;
    }

    public Long getTotalPages() {
        return this.totalPages;
    }

    public void setTotalPages(Long totalPages) {
        this.totalPages = totalPages;
    }

    public Long getNextPage() {
        return this.nextPage;
    }

    public void setNextPage(Long nextPage) {
        this.nextPage = nextPage;
    }

    public boolean isHasPre() {
        return this.hasPre;
    }

    public void setHasPre(boolean hasPre) {
        this.hasPre = hasPre;
    }

    public Long getPrePage() {
        return this.prePage;
    }

    public void setPrePage(Long prePage) {
        this.prePage = prePage;
    }

    public Long getFirst() {
        return this.first;
    }

    public void setFirst(Long first) {
        this.first = first;
    }

    public List<CrmEmployeeComment> getResult() {
        return this.result;
    }

    public void setResult(List<CrmEmployeeComment> result) {
        this.result = result;
    }
}

