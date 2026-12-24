package com.bory.weaver.pojo.eb.params.datasetv2;

import java.io.Serializable;
import java.util.List;
import java.util.Map;

/**
 * E3 updateFormData 的 datajson.operationinfo。
 *
 * <p>对齐 E10 文档五个可选字段；updateField 示例结构为
 * {@code {"mainTable":["sz"],"detail1":["dxwbdt1"]}}，operateType 示例为
 * {@code {"detail1":"cover"}}。updateType 说明的枚举为 ids / updatePolicy，
 * 但示例字面值为 {@code "ids/updatePolicy"}，故此处不做取值枚举校验，交调用方按实际 E10 版本确认。</p>
 */
public class E10UpdateOperation implements Serializable
{
    private static final long serialVersionUID = 1L;

    /** 执行当前操作数据对应 action 动作（默认不执行；y/true 执行） */
    private String doAction;

    /** 更新数据不存在是否需要新增数据（默认不新增；y/true 新增） */
    private String needAdd;

    /** 更新方式（只针对主表：ids 数据id更新；updatePolicy 字段策略更新；空或错误默认 ids） */
    private String updateType;

    /** 更新字段，updatePolicy 字段策略更新字段配置：key=mainTable/detailN，value=字段名列表 */
    private Map<String, List<String>> updateField;

    /** key=detail+明细表顺序，value=cover 将明细操作转为覆盖操作 */
    private Map<String, String> operateType;

    public E10UpdateOperation()
    {
    }

    public String getDoAction()
    {
        return doAction;
    }

    public void setDoAction(String doAction)
    {
        this.doAction = doAction;
    }

    public String getNeedAdd()
    {
        return needAdd;
    }

    public void setNeedAdd(String needAdd)
    {
        this.needAdd = needAdd;
    }

    public String getUpdateType()
    {
        return updateType;
    }

    public void setUpdateType(String updateType)
    {
        this.updateType = updateType;
    }

    public Map<String, List<String>> getUpdateField()
    {
        return updateField;
    }

    public void setUpdateField(Map<String, List<String>> updateField)
    {
        this.updateField = updateField;
    }

    public Map<String, String> getOperateType()
    {
        return operateType;
    }

    public void setOperateType(Map<String, String> operateType)
    {
        this.operateType = operateType;
    }
}
