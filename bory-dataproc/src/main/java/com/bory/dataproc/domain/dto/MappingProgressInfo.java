package com.bory.dataproc.domain.dto;

/**
 * 流式同步进度快照
 *
 * <p>引擎每完成一批(攒够 batchSize 行并提交一次)回传一次，供异步执行器累积状态、
 * 前端进度条轮询消费。只读快照，不可变语义由调用方保证。</p>
 *
 * @author bory
 */
public class MappingProgressInfo
{
    /** 阶段: PREPARING/READING/WRITING/DONE/CANCELED/FAILED */
    private String phase;

    /** 已从源端读取的行数 */
    private int rowsRead;

    /** 已写入成功的行数 */
    private int rowsWritten;

    /** 已失败的行数 */
    private int failCount;

    /** 已提交批次数 */
    private int batchCount;

    /** 当前已读到的最大水位值(源端原始值字符串化) */
    private String currentWm;

    /** 源端预估/实际总行数(未知时为 0，前端据此显示不定进度) */
    private long totalRows;

    public MappingProgressInfo() { }

    public MappingProgressInfo(String phase, int rowsRead, int rowsWritten, int failCount,
                               int batchCount, String currentWm, long totalRows)
    {
        this.phase = phase;
        this.rowsRead = rowsRead;
        this.rowsWritten = rowsWritten;
        this.failCount = failCount;
        this.batchCount = batchCount;
        this.currentWm = currentWm;
        this.totalRows = totalRows;
    }

    public String getPhase() { return phase; }
    public void setPhase(String phase) { this.phase = phase; }
    public int getRowsRead() { return rowsRead; }
    public void setRowsRead(int rowsRead) { this.rowsRead = rowsRead; }
    public int getRowsWritten() { return rowsWritten; }
    public void setRowsWritten(int rowsWritten) { this.rowsWritten = rowsWritten; }
    public int getFailCount() { return failCount; }
    public void setFailCount(int failCount) { this.failCount = failCount; }
    public int getBatchCount() { return batchCount; }
    public void setBatchCount(int batchCount) { this.batchCount = batchCount; }
    public String getCurrentWm() { return currentWm; }
    public void setCurrentWm(String currentWm) { this.currentWm = currentWm; }
    public long getTotalRows() { return totalRows; }
    public void setTotalRows(long totalRows) { this.totalRows = totalRows; }
}
