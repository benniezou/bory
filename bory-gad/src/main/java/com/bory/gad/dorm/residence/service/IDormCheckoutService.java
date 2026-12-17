package com.bory.gad.dorm.residence.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.dorm.residence.dto.DormCheckoutActionRequest;
import com.bory.gad.dorm.residence.dto.DormCheckoutConfirmRequest;
import com.bory.gad.dorm.residence.dto.DormCheckoutQuery;
import com.bory.gad.dorm.residence.dto.DormCheckoutUpsertRequest;
import com.bory.gad.dorm.residence.vo.DormCheckoutVO;

/** GAD-06 批次6B 退宿服务。 */
public interface IDormCheckoutService {

    IPage<DormCheckoutVO> page(DormCheckoutQuery query);

    DormCheckoutVO detail(Long companyId, Long id);

    String create(DormCheckoutUpsertRequest request, String rawKey);

    void update(Long id, DormCheckoutUpsertRequest request, String rawKey);

    void submit(Long companyId, Long id, String rawKey);

    void confirm(Long companyId, Long id, DormCheckoutConfirmRequest request, String rawKey);

    void cancel(Long companyId, Long id, DormCheckoutActionRequest request, String rawKey);

    void complete(Long companyId, Long id, DormCheckoutActionRequest request, String rawKey);
}
