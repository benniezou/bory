package com.bory.gad.vendor.vo;

import java.util.ArrayList;
import java.util.List;

/**
 * 历史分页结果。
 *
 * <p>不用 MyBatis-Plus 的 `Page<T>` 直接对外：`Page` 会带出 `pages`、`orders`、
 * `optimizeCountSql` 等内部字段，前端契约会被框架实现细节绑住。
 * 这里只暴露 records / total / pageNum / pageSize / nextCursor 五项。
 *
 * <p>`nextCursor` 是本页末行的排序键（B-03）：客户端翻下一页时原样回传即可，
 * 服务端据此走 seek 分页而不是 OFFSET。本页取空时为 null，表示没有下一页。
 */
public class VendorHistoryPageVO<T> {

    private List<T> records = new ArrayList<T>();

    private long total;

    private long pageNum;

    private long pageSize;

    private String nextCursor;

    public VendorHistoryPageVO() {
    }

    public List<T> getRecords() {
        return records;
    }

    public void setRecords(List<T> records) {
        this.records = records == null ? new ArrayList<T>() : records;
    }

    public long getTotal() {
        return total;
    }

    public void setTotal(long total) {
        this.total = total;
    }

    public long getPageNum() {
        return pageNum;
    }

    public void setPageNum(long pageNum) {
        this.pageNum = pageNum;
    }

    public long getPageSize() {
        return pageSize;
    }

    public void setPageSize(long pageSize) {
        this.pageSize = pageSize;
    }

    public String getNextCursor() {
        return nextCursor;
    }

    public void setNextCursor(String nextCursor) {
        this.nextCursor = nextCursor;
    }
}
