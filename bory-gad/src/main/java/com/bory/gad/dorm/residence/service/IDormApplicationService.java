package com.bory.gad.dorm.residence.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.dorm.residence.dto.DormApplicationActionRequest;
import com.bory.gad.dorm.residence.dto.DormApplicationConfirmRequest;
import com.bory.gad.dorm.residence.dto.DormApplicationQuery;
import com.bory.gad.dorm.residence.dto.DormApplicationUpsertRequest;
import com.bory.gad.dorm.residence.vo.DormApplicationVO;

/** GAD-06 批次6B 住宿申请服务。 */
public interface IDormApplicationService {

    IPage<DormApplicationVO> page(DormApplicationQuery query);

    DormApplicationVO detail(Long companyId, Long id);

    String create(DormApplicationUpsertRequest request, String rawKey);

    void update(Long id, DormApplicationUpsertRequest request, String rawKey);

    void submit(Long companyId, Long id, String rawKey);

    void confirm(Long companyId, Long id, DormApplicationConfirmRequest request, String rawKey);

    void cancel(Long companyId, Long id, DormApplicationActionRequest request, String rawKey);
}
