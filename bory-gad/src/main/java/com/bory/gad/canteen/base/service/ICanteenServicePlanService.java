package com.bory.gad.canteen.base.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.canteen.base.dto.CanteenActionRequest;
import com.bory.gad.canteen.base.dto.CanteenServicePlanQuery;
import com.bory.gad.canteen.base.dto.CanteenServicePlanUpsertRequest;
import com.bory.gad.canteen.base.vo.CanteenServicePlanVO;

/** 员工餐厅供餐计划服务（计划编号由编号规则生成，PLANNED→READY→SERVING→COMPLETED/CANCELLED）。 */
public interface ICanteenServicePlanService {

    IPage<CanteenServicePlanVO> page(CanteenServicePlanQuery query);

    CanteenServicePlanVO detail(Long companyId, Long id);

    String create(CanteenServicePlanUpsertRequest request, String rawKey);

    void update(CanteenServicePlanUpsertRequest request, String rawKey);

    void ready(Long companyId, Long id, CanteenActionRequest request, String rawKey);

    void serve(Long companyId, Long id, CanteenActionRequest request, String rawKey);

    void complete(Long companyId, Long id, CanteenActionRequest request, String rawKey);

    void cancel(Long companyId, Long id, CanteenActionRequest request, String rawKey);
}
