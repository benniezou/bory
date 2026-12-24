package com.bory.weaver.pojo.eb.params.datasetv2;

import java.io.Serializable;
import java.util.List;
import java.util.Map;

/**
 * E2 saveFormData / E3 updateFormData 的 datajson。
 *
 * <p>对齐 E10 文档：header 必选；datas 为请求数据列表，主表 mainTable 与明细表
 * detail+明细表顺序均为动态 k-v 容器（key 为表单 dataKey，非固定字段名），
 * 故用 {@code List<Map<String,Object>>} 承载，不凭经验构造字段名；
 * operationinfo 因 E2/E3 字段不同，以 Object 传入对应的 E10SaveOperation / E10UpdateOperation。</p>
 */
public class E10FormDataJson implements Serializable
{
    private static final long serialVersionUID = 1L;

    /** eb 表单信息（必选） */
    private E10FormHeader header;

    /** 请求数据（必选）：每项含 mainTable、detailN 等动态字段 */
    private List<Map<String, Object>> datas;

    /** 操作信息：E10SaveOperation 或 E10UpdateOperation */
    private Object operationinfo;

    public E10FormDataJson()
    {
    }

    public E10FormDataJson(E10FormHeader header, List<Map<String, Object>> datas, Object operationinfo)
    {
        this.header = header;
        this.datas = datas;
        this.operationinfo = operationinfo;
    }

    public E10FormHeader getHeader()
    {
        return header;
    }

    public void setHeader(E10FormHeader header)
    {
        this.header = header;
    }

    public List<Map<String, Object>> getDatas()
    {
        return datas;
    }

    public void setDatas(List<Map<String, Object>> datas)
    {
        this.datas = datas;
    }

    public Object getOperationinfo()
    {
        return operationinfo;
    }

    public void setOperationinfo(Object operationinfo)
    {
        this.operationinfo = operationinfo;
    }
}
