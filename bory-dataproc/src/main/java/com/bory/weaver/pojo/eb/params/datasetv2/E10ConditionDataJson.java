package com.bory.weaver.pojo.eb.params.datasetv2;

import java.io.Serializable;
import java.util.Map;

/**
 * E1 getAllDataCount / E4 deleteData / E5 getDataById / E6 getAllData 的 datajson（按条件读 / 按条件删 / 分页读）。
 *
 * <p>对齐 E10 文档：header 必选；mainTable 为条件（E1 过滤条件、E4 删除条件，
 * E5/E6 过滤条件，多个条件之间且的关系），是动态 k-v 容器，key 为表单 dataKey、value 为 dataValue；
 * operationinfo 可选（E5/E6 支持 isReturnDetail）；pageInfo 仅 E6 使用，为可选分页参数。
 * 四个接口的请求结构同构，仅路径、语义与可选字段不同。</p>
 */
public class E10ConditionDataJson implements Serializable
{
    private static final long serialVersionUID = 1L;

    /** eb 表单信息（必选） */
    private E10FormHeader header;

    /** 条件（动态 dataKey k-v；E1 过滤条件 / E4 删除条件） */
    private Map<String, Object> mainTable;

    /** 操作信息 */
    private E10ConditionOperation operationinfo;

    /** E6 分页参数（可选；null 时不序列化，E1/E4/E5 请求体不含 pageInfo） */
    private E10PageInfo pageInfo;

    public E10ConditionDataJson()
    {
    }

    public E10ConditionDataJson(E10FormHeader header, Map<String, Object> mainTable,
                               E10ConditionOperation operationinfo)
    {
        this(header, mainTable, operationinfo, null);
    }

    public E10ConditionDataJson(E10FormHeader header, Map<String, Object> mainTable,
                               E10ConditionOperation operationinfo, E10PageInfo pageInfo)
    {
        this.header = header;
        this.mainTable = mainTable;
        this.operationinfo = operationinfo;
        this.pageInfo = pageInfo;
    }

    public E10FormHeader getHeader()
    {
        return header;
    }

    public void setHeader(E10FormHeader header)
    {
        this.header = header;
    }

    public Map<String, Object> getMainTable()
    {
        return mainTable;
    }

    public void setMainTable(Map<String, Object> mainTable)
    {
        this.mainTable = mainTable;
    }

    public E10ConditionOperation getOperationinfo()
    {
        return operationinfo;
    }

    public void setOperationinfo(E10ConditionOperation operationinfo)
    {
        this.operationinfo = operationinfo;
    }

    public E10PageInfo getPageInfo()
    {
        return pageInfo;
    }

    public void setPageInfo(E10PageInfo pageInfo)
    {
        this.pageInfo = pageInfo;
    }
}
