package com.bory.weaver.pojo.eb.params.datasetv2;

import java.io.Serializable;

/**
 * E10 ebuilder 数据集 v2 请求 datajson.header：eb 表单信息。
 *
 * <p>对齐 E10 文档：objId 必选，标注 Long，但示例为字符串
 * {@code "899353039264980992"}（已超 JavaScript 安全整数范围），
 * 故按 String 建模以保持序列化精度，不凭经验改成数值类型。</p>
 */
public class E10FormHeader implements Serializable
{
    private static final long serialVersionUID = 1L;

    /** eb 表单 id（必选） */
    private String objId;

    public E10FormHeader()
    {
    }

    public E10FormHeader(String objId)
    {
        this.objId = objId;
    }

    public String getObjId()
    {
        return objId;
    }

    public void setObjId(String objId)
    {
        this.objId = objId;
    }
}
