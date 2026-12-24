package com.bory.gad.dorm.daily.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.dorm.daily.dto.DormExceptionActionRequest;
import com.bory.gad.dorm.daily.dto.DormExceptionAssignRequest;
import com.bory.gad.dorm.daily.dto.DormExceptionQuery;
import com.bory.gad.dorm.daily.dto.DormExceptionResolveRequest;
import com.bory.gad.dorm.daily.dto.DormExceptionUpsertRequest;
import com.bory.gad.dorm.daily.vo.DormExceptionVO;

/** 宿舍业务异常记录服务。 */
public interface IDormExceptionService {

    IPage<DormExceptionVO> page(DormExceptionQuery query);

    DormExceptionVO detail( Long id);

    String create(DormExceptionUpsertRequest request, String rawKey);

    void update(Long id, DormExceptionUpsertRequest request, String rawKey);

    void assign( Long id, DormExceptionAssignRequest request, String rawKey);

    void resolve( Long id, DormExceptionResolveRequest request, String rawKey);

    void verify( Long id, DormExceptionActionRequest request, String rawKey);
}
