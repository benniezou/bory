package com.bory.outsource.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.outsource.domain.OsMoldTransfer;
import com.bory.outsource.domain.dto.OsMoldTransferDTO;

/**
 * 委外模具流转服务：企业模具借出到供应商、归还验收，流转单追加不可改。
 * <p>状态机：AT_COMPANY/RETURNED → AT_SUPPLIER → RETURNED；模次累计只发生在质检放行。</p>
 *
 * @author bory
 * @date 2026-12-02
 */
public interface IOutsourceMoldService
{
    /**
     * 分页查询：订单 / 流转类型 / 日期范围（params.beginTime/endTime）。
     */
    IPage<OsMoldTransfer> selectTransferPage(Page<OsMoldTransfer> page, OsMoldTransfer query);

    /**
     * 借出：锁订单模具行，校验企业所有且在本厂/已归还，生成 OUT 流水并置 AT_SUPPLIER。
     *
     * @return 流转单 ID
     * @throws com.bory.common.exception.ServiceException 模具不存在 / 非企业所有 / 状态不允许 / 已有未归还借出
     */
    Long transferOut(OsMoldTransferDTO dto, String operator);

    /**
     * 归还：仅最新一笔未归还 OUT 可归还，shotsAfter 取当前累计与 before 的较大者，置 RETURNED。
     *
     * @throws com.bory.common.exception.ServiceException 流转单不存在或非 OUT / 模具状态不允许 / 非最新借出
     */
    void returnBack(Long transferId, String operator);
}
