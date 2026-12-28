
package com.bory.weaver.pojo.file.res.vo;

import java.io.Serializable;
import java.util.List;

public class DocLogResult
implements Serializable {
    private Integer pageSize;
    private String pageUid;
    private String tableType;
    private boolean showCheck;
    private boolean ellipsis;
    private Integer total;
    private Integer current;
    private List<DocLogColumn> columns;
    private List<String> operates;
    private List<DocLogData> data;
    private boolean hasMore;
    private Integer pageSizeFromPageUid;

    public Integer getPageSize() {
        return this.pageSize;
    }

    public void setPageSize(Integer pageSize) {
        this.pageSize = pageSize;
    }

    public String getPageUid() {
        return this.pageUid;
    }

    public void setPageUid(String pageUid) {
        this.pageUid = pageUid;
    }

    public String getTableType() {
        return this.tableType;
    }

    public void setTableType(String tableType) {
        this.tableType = tableType;
    }

    public boolean isShowCheck() {
        return this.showCheck;
    }

    public void setShowCheck(boolean showCheck) {
        this.showCheck = showCheck;
    }

    public boolean isEllipsis() {
        return this.ellipsis;
    }

    public void setEllipsis(boolean ellipsis) {
        this.ellipsis = ellipsis;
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

    public List<DocLogColumn> getColumns() {
        return this.columns;
    }

    public void setColumns(List<DocLogColumn> columns) {
        this.columns = columns;
    }

    public List<String> getOperates() {
        return this.operates;
    }

    public void setOperates(List<String> operates) {
        this.operates = operates;
    }

    public List<DocLogData> getData() {
        return this.data;
    }

    public void setData(List<DocLogData> data) {
        this.data = data;
    }

    public boolean isHasMore() {
        return this.hasMore;
    }

    public void setHasMore(boolean hasMore) {
        this.hasMore = hasMore;
    }

    public Integer getPageSizeFromPageUid() {
        return this.pageSizeFromPageUid;
    }

    public void setPageSizeFromPageUid(Integer pageSizeFromPageUid) {
        this.pageSizeFromPageUid = pageSizeFromPageUid;
    }
}

