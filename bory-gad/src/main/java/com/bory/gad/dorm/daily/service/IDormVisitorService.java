package com.bory.gad.dorm.daily.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.dorm.daily.dto.DormVisitorActionRequest;
import com.bory.gad.dorm.daily.dto.DormVisitorArriveRequest;
import com.bory.gad.dorm.daily.dto.DormVisitorLeaveRequest;
import com.bory.gad.dorm.daily.dto.DormVisitorQuery;
import com.bory.gad.dorm.daily.dto.DormVisitorUpsertRequest;
import com.bory.gad.dorm.daily.vo.DormVisitorVO;

/** 宿舍访客登记服务。 */
public interface IDormVisitorService {

    IPage<DormVisitorVO> page(DormVisitorQuery query);

    DormVisitorVO detail(Long companyId, Long id);

    String create(DormVisitorUpsertRequest request, String rawKey);

    void update(Long id, DormVisitorUpsertRequest request, String rawKey);

    void confirm(Long companyId, Long id, DormVisitorActionRequest request, String rawKey);

    void reject(Long companyId, Long id, DormVisitorActionRequest request, String rawKey);

    void cancel(Long companyId, Long id, DormVisitorActionRequest request, String rawKey);

    void arrive(Long companyId, Long id, DormVisitorArriveRequest request, String rawKey);

    void leave(Long companyId, Long id, DormVisitorLeaveRequest request, String rawKey);
}
