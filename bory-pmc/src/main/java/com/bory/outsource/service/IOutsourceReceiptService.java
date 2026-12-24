package com.bory.outsource.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.outsource.domain.OsReceipt;
import com.bory.outsource.domain.dto.OsReceiptSaveDTO;
import com.bory.outsource.domain.vo.OsReceiptDetailVO;

/**
 * 委外收货服务：草稿 CRUD 与确认报检/入库。
 * <p>确认时按 IQC 基线分流：需检行进 IQC_PENDING 并建待判记录；免检行直接 AVAILABLE
 * 并由统一放行处理器完成倒冲、进度、模次与费用。</p>
 *
 * @author bory
 * @date 2026-12-02
 */
public interface IOutsourceReceiptService
{
    /**
     * 分页查询：订单/状态/日期范围（params.beginTime/endTime）/收货单号关键字。
     */
    IPage<OsReceipt> selectReceiptPage(Page<OsReceipt> page, OsReceipt query);

    /**
     * 聚合详情：主档 + 明细 + 质检记录。
     */
    OsReceiptDetailVO selectReceiptDetail(Long id);

    /**
     * 保存草稿：新建生成收货单号；修改仅限草稿，明细整单重建；只落单不动库存。
     *
     * @return 收货单 ID
     * @throws com.bory.common.exception.ServiceException 订单状态不符 / 明细不属于订单 / 数量或库位非法
     */
    Long saveReceipt(OsReceiptSaveDTO dto, String operator);

    /**
     * 删除草稿：物理删明细、逻辑删主档。
     */
    void removeReceipt(Long id, String operator);

    /**
     * 确认收货：一次入库过账 + 基线分流建质检记录 + 免检行自动放行 + 订单行累计 + 状态刷新。
     *
     * @throws com.bory.common.exception.ServiceException 累计收货超计划（OS_RECEIPT_QTY_EXCEED）/
     *         库存流水重放（OS_RECEIPT_POSTING_REPLAY）等
     */
    void confirmReceipt(Long id, String operator);
}
