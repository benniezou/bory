package com.bory.gad.dorm.daily.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.dorm.daily.dto.DormCommonAreaUsageActionRequest;
import com.bory.gad.dorm.daily.dto.DormCommonAreaUsageCompleteRequest;
import com.bory.gad.dorm.daily.dto.DormCommonAreaUsageQuery;
import com.bory.gad.dorm.daily.dto.DormCommonAreaUsageStartRequest;
import com.bory.gad.dorm.daily.dto.DormCommonAreaUsageUpsertRequest;
import com.bory.gad.dorm.daily.vo.DormCommonAreaUsageVO;

/** 宿舍公共区域使用记录服务。 */
public interface IDormCommonAreaUsageService {

    IPage<DormCommonAreaUsageVO> page(DormCommonAreaUsageQuery query);

    DormCommonAreaUsageVO detail( Long id);

    String create(DormCommonAreaUsageUpsertRequest request, String rawKey);

    void update(Long id, DormCommonAreaUsageUpsertRequest request, String rawKey);

    void confirm( Long id, DormCommonAreaUsageActionRequest request, String rawKey);

    void reject( Long id, DormCommonAreaUsageActionRequest request, String rawKey);

    void cancel( Long id, DormCommonAreaUsageActionRequest request, String rawKey);

    void start( Long id, DormCommonAreaUsageStartRequest request, String rawKey);

    void complete( Long id, DormCommonAreaUsageCompleteRequest request, String rawKey);
}
