package com.bory.scm.supplier.control;

/**
 * 控制决策查询的业务类型。以旧主档 ID 为入口参数，编号不参与关联判定（N-227 双号域）。
 */
public enum ScmSupplierControlBizType
{
    /** 采购下单/审核链路 */
    PURCHASE,
    /** 委外订单链路 */
    OUTSOURCE
}
