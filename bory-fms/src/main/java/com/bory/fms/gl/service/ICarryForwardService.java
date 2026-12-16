package com.bory.fms.gl.service;

/** 期末结转服务（账结法：损益类科目余额结转至本年利润） */
public interface ICarryForwardService
{
    /**
     * 执行本期期末结转：生成结转凭证并直接过账。
     * <p>
     * 期间必须为进行中且无未过账凭证；已存在已过账结转凭证时拒绝重复结转。
     *
     * @param periodId 期间ID
     * @return 结转凭证ID
     */
    Long carryForward(Long periodId);
}
