package com.bory.gad.purchase.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.purchase.dto.RequisitionQuery;
import com.bory.gad.purchase.vo.PurchaseRequestChangeVO;
import com.bory.gad.purchase.vo.RequisitionVO;

import java.util.List;

/** 请购单读侧（GAD-02.1.3）：查询强制带公司范围，动作列表由服务端计算。 */
public interface RequisitionQueryService {

    IPage<RequisitionVO> page(RequisitionQuery query);

    /** 详情含明细行（物品快照按建单时点展示，物品停用后仍可见，F5）。 */
    RequisitionVO detail(Long companyId, Long id);

    List<String> availableActions(Long companyId, Long id);

    /** 变更留痕列表（02.1.3 §6）：倒序，含前后 JSON 快照。 */
    List<PurchaseRequestChangeVO> changes(Long companyId, Long id);
}
