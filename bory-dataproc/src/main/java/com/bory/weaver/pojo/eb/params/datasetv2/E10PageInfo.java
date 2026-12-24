package com.bory.weaver.pojo.eb.params.datasetv2;

import java.io.Serializable;

/**
 * E6 getAllData 的 datajson.pageInfo（分页参数）。
 *
 * <p>对齐 E10 文档《获取分页数据》：pageNo 当前页码、pageSize 分页大小（最大支持 1000）。
 * 文档把两者标为 String，示例中为数字 1/10，因此用 Object 承载以保持与实际示例一致的数字序列化；
 * 客户端不凭经验构造其他分页字段。</p>
 */
public class E10PageInfo implements Serializable
{
    private static final long serialVersionUID = 1L;

    /** pageSize 上限（文档：最大支持 1000） */
    public static final int MAX_PAGE_SIZE = 1000;

    /** 当前页码（示例为数字 1，文档标 String） */
    private Object pageNo;

    /** 分页大小（示例为数字 10，文档标 String，最大 1000） */
    private Object pageSize;

    public E10PageInfo()
    {
    }

    public E10PageInfo(Object pageNo, Object pageSize)
    {
        this.pageNo = pageNo;
        this.pageSize = pageSize;
    }

    /** 按示例的数字形态构造 */
    public static E10PageInfo of(int pageNo, int pageSize)
    {
        return new E10PageInfo(pageNo, pageSize);
    }

    public Object getPageNo()
    {
        return pageNo;
    }

    public void setPageNo(Object pageNo)
    {
        this.pageNo = pageNo;
    }

    public Object getPageSize()
    {
        return pageSize;
    }

    public void setPageSize(Object pageSize)
    {
        this.pageSize = pageSize;
    }

    /** 页码整数值；缺失或非法返回 -1 */
    public int getPageNoAsInt()
    {
        return toInt(pageNo);
    }

    /** 分页大小整数值；缺失或非法返回 -1 */
    public int getPageSizeAsInt()
    {
        return toInt(pageSize);
    }

    private static int toInt(Object value)
    {
        if (value instanceof Number)
        {
            return ((Number) value).intValue();
        }
        if (value == null)
        {
            return -1;
        }
        try
        {
            return Integer.parseInt(String.valueOf(value).trim());
        }
        catch (NumberFormatException e)
        {
            return -1;
        }
    }
}
