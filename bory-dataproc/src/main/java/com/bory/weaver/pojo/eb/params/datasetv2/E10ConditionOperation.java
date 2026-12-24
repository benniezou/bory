package com.bory.weaver.pojo.eb.params.datasetv2;

import java.io.Serializable;

/**
 * E1 getAllDataCount / E4 deleteData / E5 getDataById 的 datajson.operationinfo。
 *
 * <p>对齐 E10 文档：fieldNoFindIgnore 传入字段不存在是否忽略（默认忽略；n/false 不忽略）；
 * E5 增加 isReturnDetail 是否返回明细表（默认不返回；y/true 返回）。</p>
 *
 * <p>字段为可选，null 时 fastjson2 不序列化该键，因此 E1/E4 请求体不会多出 isReturnDetail。</p>
 */
public class E10ConditionOperation implements Serializable
{
    private static final long serialVersionUID = 1L;

    /** 传入字段不存在是否忽略（默认忽略；n/false 不忽略） */
    private String fieldNoFindIgnore;

    /** E5：是否返回明细表（默认不返回；y/true 返回） */
    private String isReturnDetail;

    public E10ConditionOperation()
    {
    }

    public E10ConditionOperation(String fieldNoFindIgnore)
    {
        this.fieldNoFindIgnore = fieldNoFindIgnore;
    }

    public E10ConditionOperation(String fieldNoFindIgnore, String isReturnDetail)
    {
        this.fieldNoFindIgnore = fieldNoFindIgnore;
        this.isReturnDetail = isReturnDetail;
    }

    public String getFieldNoFindIgnore()
    {
        return fieldNoFindIgnore;
    }

    public void setFieldNoFindIgnore(String fieldNoFindIgnore)
    {
        this.fieldNoFindIgnore = fieldNoFindIgnore;
    }

    public String getIsReturnDetail()
    {
        return isReturnDetail;
    }

    public void setIsReturnDetail(String isReturnDetail)
    {
        this.isReturnDetail = isReturnDetail;
    }
}
