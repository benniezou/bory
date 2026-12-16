package com.bory.gad.vendor.dto;

import com.bory.common.exception.ServiceException;

/**
 * 历史分页参数（状态历史与操作历史共用）。
 *
 * <p>不用 jakarta.validation：仓库没有 pom，无法确认校验器在 classpath；
 * 三条硬约束在 {@link #resolveOffset()} 里显式做：
 * <ol>
 *   <li>pageSize 上限 100 —— 历史页是审计视图，一次拉 1 万行业务上没人看，只会打满数据库；</li>
 *   <li>offset 溢出检查 —— `(pageNum - 1) * pageSize` 在 pageNum 极大时会溢出成负数，
 *       负 offset 在 MySQL 里不是报错而是语法错误，报错信息完全不可读；</li>
 *   <li>offset 上限 —— 超大 OFFSET 会全表扫，超过上限要求改用游标分页。</li>
 * </ol>
 */
public class VendorHistoryPageQuery {

    public static final long MAX_PAGE_SIZE = 100L;

    public static final long MAX_OFFSET = 100000L;

    private long pageNum = 1;

    private long pageSize = 20;

    public VendorHistoryPageQuery() {
    }

    public VendorHistoryPageQuery(long pageNum, long pageSize) {
        this.pageNum = pageNum;
        this.pageSize = pageSize;
    }

    /** 归一化后的每页条数，落在 [1, 100]。 */
    public int resolveLimit() {
        long size = pageSize;
        if (size < 1L) {
            size = 20L;
        }
        if (size > MAX_PAGE_SIZE) {
            size = MAX_PAGE_SIZE;
        }
        return (int) size;
    }

    /** 归一化后的页码，最小 1。 */
    public long resolvePageNum() {
        return pageNum < 1L ? 1L : pageNum;
    }

    public long resolveOffset() {
        long page = resolvePageNum();
        long limit = resolveLimit();
        long offset;
        try {
            offset = Math.multiplyExact(page - 1L, limit);
        } catch (ArithmeticException ex) {
            throw new ServiceException("页码过大，请缩小范围后重试");
        }
        if (offset > MAX_OFFSET) {
            throw new ServiceException("页码过大，历史记录最多可翻到第 "
                    + (MAX_OFFSET / limit + 1L) + " 页，请缩小时间范围后重试");
        }
        return offset;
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
}
