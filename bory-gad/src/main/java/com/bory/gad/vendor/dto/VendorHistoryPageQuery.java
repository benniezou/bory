package com.bory.gad.vendor.dto;

import com.bory.common.exception.ServiceException;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;

/**
 * 历史分页参数（状态历史与操作历史共用）。
 *
 * <p>不用 jakarta.validation：仓库没有 pom，无法确认校验器在 classpath；
 * 三条硬约束在 {@link #resolveOffset()} 里显式做：
 * <ol>
 *   <li>pageSize 上限 100 —— 历史页是审计视图，一次拉 1 万行业务上没人看，只会打满数据库；</li>
 *   <li>offset 溢出检查 —— `(pageNum - 1) * pageSize` 在 pageNum 极大时会溢出成负数，
 *       负 offset 在 MySQL 里不是报错而是语法错误，报错信息完全不可读；</li>
 *   <li>offset 上限 —— 超大 OFFSET 会全表扫，超过上限改用游标（B-03）。</li>
 * </ol>
 *
 * <p>游标是把上一页最后一行的排序键（{@code operated_at}, {@code id}）编码成一个不透明串：
 * {@code LocalDateTime.toString() + "_" + id}。排序键里带下划线分隔是因为 ISO-8601 本身不含下划线，
 * 解析时按最后一个下划线切分即可，不必再引一层 Base64。
 */
public class VendorHistoryPageQuery {

    public static final long MAX_PAGE_SIZE = 100L;

    public static final long MAX_OFFSET = 100000L;

    private long pageNum = 1;

    private long pageSize = 20;

    /** 上一页末行的排序键编码；为空表示走 OFFSET 首页/浅翻页。 */
    private String cursor;

    public VendorHistoryPageQuery() {
    }

    public VendorHistoryPageQuery(long pageNum, long pageSize) {
        this.pageNum = pageNum;
        this.pageSize = pageSize;
    }

    public VendorHistoryPageQuery(long pageNum, long pageSize, String cursor) {
        this.pageNum = pageNum;
        this.pageSize = pageSize;
        this.cursor = cursor;
    }

    /** 游标解码结果：与 {@code ORDER BY operated_at DESC, id DESC} 的两个键一一对应。 */
    public record HistoryCursor(LocalDateTime operatedAt, Long id) {
    }

    /** 编码游标，供响应侧回填；行内排序键缺失时返回 null（该页不再可续翻）。 */
    public static String encodeCursor(LocalDateTime operatedAt, Long id) {
        if (operatedAt == null || id == null) {
            return null;
        }
        return operatedAt.toString() + "_" + id;
    }

    /** 有游标时页码不再参与取数，只作为响应的展示字段。 */
    public boolean hasCursor() {
        return cursor != null && !cursor.isBlank();
    }

    /**
     * 解析游标。非法值直接拒绝而不是退回 OFFSET：退回会让"游标传错"表现为
     * "从第一页重新开始"，客户端翻不到底却看不出原因。
     */
    public HistoryCursor resolveCursor() {
        if (!hasCursor()) {
            return null;
        }
        int split = cursor.lastIndexOf('_');
        if (split <= 0 || split == cursor.length() - 1) {
            throw new ServiceException("历史游标格式不正确，请从第一页重新加载");
        }
        long id;
        LocalDateTime operatedAt;
        try {
            id = Long.parseLong(cursor.substring(split + 1));
            operatedAt = LocalDateTime.parse(cursor.substring(0, split));
        } catch (NumberFormatException | DateTimeParseException ex) {
            throw new ServiceException("历史游标格式不正确，请从第一页重新加载");
        }
        return new HistoryCursor(operatedAt, id);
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
                    + (MAX_OFFSET / limit + 1L) + " 页，请改用上一页返回的 cursor 续翻");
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

    public String getCursor() {
        return cursor;
    }

    public void setCursor(String cursor) {
        this.cursor = cursor;
    }
}
