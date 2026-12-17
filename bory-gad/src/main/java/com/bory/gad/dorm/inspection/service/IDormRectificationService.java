package com.bory.gad.dorm.inspection.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.dorm.inspection.dto.DormRectificationActionRequest;
import com.bory.gad.dorm.inspection.dto.DormRectificationCompleteRequest;
import com.bory.gad.dorm.inspection.dto.DormRectificationQuery;
import com.bory.gad.dorm.inspection.dto.DormRectificationStartRequest;
import com.bory.gad.dorm.inspection.dto.DormRectificationUpsertRequest;
import com.bory.gad.dorm.inspection.vo.DormRectificationVO;

/** 宿舍整改任务服务。 */
public interface IDormRectificationService {

    IPage<DormRectificationVO> page(DormRectificationQuery query);

    DormRectificationVO detail(Long companyId, Long id);

    String create(DormRectificationUpsertRequest request, String rawKey);

    void update(Long id, DormRectificationUpsertRequest request, String rawKey);

    void start(Long companyId, Long id, DormRectificationStartRequest request, String rawKey);

    void markOverdue(Long companyId, Long id, DormRectificationActionRequest request, String rawKey);

    void resume(Long companyId, Long id, DormRectificationActionRequest request, String rawKey);

    void complete(Long companyId, Long id, DormRectificationCompleteRequest request, String rawKey);

    void verify(Long companyId, Long id, DormRectificationActionRequest request, String rawKey);

    void cancel(Long companyId, Long id, DormRectificationActionRequest request, String rawKey);
}
