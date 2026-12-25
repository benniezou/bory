package com.bory.scm.supplier.control.service;

import com.bory.scm.supplier.control.ScmSupplierControlBizType;
import com.bory.scm.supplier.control.ScmSupplierControlResult;

/**
 * SCM 供应商控制只读守卫（N-226）。bory-erp / bory-pmc 只注入本接口，
 * 不得跨模块直接访问 SCM Mapper；参数为旧主档 supplier.id 与业务类型。
 */
public interface IScmSupplierControlGuard
{
    /**
     * 按旧供应商主档 ID 返回 SCM 控制决策。
     * 查无映射返回 MAPPING_MISSING（显式数据缺口），绝不因查不到而默认放行。
     * OBSERVE/ENFORCE 模式与拦截动作由调用方经 ScmSupplierControlModeSupport 处理，
     * 本接口只做只读决策、不抛拦截异常。
     */
    ScmSupplierControlResult decide(Long legacySupplierId, ScmSupplierControlBizType bizType);
}
