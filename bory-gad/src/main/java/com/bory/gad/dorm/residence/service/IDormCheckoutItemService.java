package com.bory.gad.dorm.residence.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.dorm.residence.dto.DormCheckoutItemCheckRequest;
import com.bory.gad.dorm.residence.dto.DormCheckoutItemQuery;
import com.bory.gad.dorm.residence.dto.DormCheckoutItemReplaceRequest;
import com.bory.gad.dorm.residence.vo.DormCheckoutItemVO;

/** GAD-06 批次6B 退宿物品核对明细服务。 */
public interface IDormCheckoutItemService {

    IPage<DormCheckoutItemVO> page(DormCheckoutItemQuery query);

    DormCheckoutItemVO detail(Long companyId, Long id);

    int replace(DormCheckoutItemReplaceRequest request, String rawKey);

    void delete(Long companyId, Long id, String rawKey);

    void check(Long companyId, Long id, DormCheckoutItemCheckRequest request, String rawKey);
}
