package com.bory.weaver.pojo.eb.params.datasetv2;

import java.io.Serializable;

/**
 * E2 saveFormData 的 datajson.operationinfo。
 *
 * <p>对齐 E10 文档：doAction 执行当前操作数据对应 action 动作（默认不执行；y/true 执行）。</p>
 */
public class E10SaveOperation implements Serializable
{
    private static final long serialVersionUID = 1L;

    /** 执行当前操作数据对应 action 动作（默认不执行；y/true 执行） */
    private String doAction;

    public E10SaveOperation()
    {
    }

    public E10SaveOperation(String doAction)
    {
        this.doAction = doAction;
    }

    public String getDoAction()
    {
        return doAction;
    }

    public void setDoAction(String doAction)
    {
        this.doAction = doAction;
    }
}
