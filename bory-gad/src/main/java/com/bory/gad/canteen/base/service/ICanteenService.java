package com.bory.gad.canteen.base.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.canteen.base.dto.CanteenQuery;
import com.bory.gad.canteen.base.dto.CanteenStatusRequest;
import com.bory.gad.canteen.base.dto.CanteenUpsertRequest;
import com.bory.gad.canteen.base.vo.CanteenVO;

/** 员工餐厅基础档案服务（餐厅编码用户录入、公司内唯一且不可修改）。 */
public interface ICanteenService {

    IPage<CanteenVO> page(CanteenQuery query);

    CanteenVO detail(Long companyId, Long id);

    String create(CanteenUpsertRequest request, String rawKey);

    void update(CanteenUpsertRequest request, String rawKey);

    void changeStatus(Long companyId, Long id, CanteenStatusRequest request, String rawKey);
}
