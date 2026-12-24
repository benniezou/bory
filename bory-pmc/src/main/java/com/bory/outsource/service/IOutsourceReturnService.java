package com.bory.outsource.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.outsource.domain.OsMaterialReturn;
import com.bory.outsource.domain.dto.OsReturnSaveDTO;
import com.bory.outsource.domain.vo.OsMaterialReturnDetailVO;

/**
 * 委外退补料服务：余料退回、不良退修、客供补发三类单据的草稿与确认。
 * <p>确认即按类型成对过账，不可作废：余料退回为外协台账 RETURN_OUT + 本厂入库；
 * 客供补发为本厂出库 + 外协台账 REPLENISH_IN；不良退修只做本厂 HOLD 出库并回减收货量。</p>
 *
 * @author bory
 * @date 2026-12-02
 */
public interface IOutsourceReturnService
{
    /**
     * 分页查询：订单/类型/状态/日期范围（params.beginTime/endTime）/单据号关键字。
     */
    IPage<OsMaterialReturn> selectReturnPage(Page<OsMaterialReturn> page, OsMaterialReturn query);

    /**
     * 聚合详情：主档 + 明细 + 订单用料快照。
     */
    OsMaterialReturnDetailVO selectReturnDetail(Long id);

    /**
     * 保存草稿：新建生成退补料单号；修改仅限草稿，明细整单重建；只落单不动库存。
     *
     * @return 退补料单 ID
     * @throws com.bory.common.exception.ServiceException 订单状态不符 / 明细不属于订单 / 数量或库位非法
     */
    Long saveReturn(OsReturnSaveDTO dto, String operator);

    /**
     * 删除草稿：物理删明细、逻辑删主档。
     */
    void removeReturn(Long id, String operator);

    /**
     * 确认退补料：按单据类型执行成对过账并回写用料/订单行。
     *
     * @throws com.bory.common.exception.ServiceException 可退/可补量超限（OS_RETURN_QTY_EXCEED）/
     *         库存流水重放（OS_RETURN_POSTING_REPLAY）等
     */
    void confirmReturn(Long id, String operator);
}
