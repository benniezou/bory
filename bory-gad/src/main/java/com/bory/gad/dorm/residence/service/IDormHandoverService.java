package com.bory.gad.dorm.residence.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.dorm.residence.dto.DormHandoverConfirmRequest;
import com.bory.gad.dorm.residence.dto.DormHandoverCreateRequest;
import com.bory.gad.dorm.residence.dto.DormHandoverQuery;
import com.bory.gad.dorm.residence.vo.DormHandoverVO;

/** GAD-06 批次6B 入住交接服务。 */
public interface IDormHandoverService {

    IPage<DormHandoverVO> page(DormHandoverQuery query);

    DormHandoverVO detail(Long companyId, Long id);

    String create(DormHandoverCreateRequest request, String rawKey);

    void confirm(Long companyId, Long id, DormHandoverConfirmRequest request, String rawKey);
}
