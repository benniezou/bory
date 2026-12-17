package com.bory.gad.canteen.base.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.canteen.base.dto.CanteenAreaQuery;
import com.bory.gad.canteen.base.dto.CanteenAreaUpsertRequest;
import com.bory.gad.canteen.base.dto.CanteenStatusRequest;
import com.bory.gad.canteen.base.vo.CanteenAreaVO;

/** 员工餐厅区域服务。 */
public interface ICanteenAreaService {

    IPage<CanteenAreaVO> page(CanteenAreaQuery query);

    CanteenAreaVO detail(Long companyId, Long id);

    String create(CanteenAreaUpsertRequest request, String rawKey);

    void update(CanteenAreaUpsertRequest request, String rawKey);

    void changeStatus(Long companyId, Long id, CanteenStatusRequest request, String rawKey);
}
