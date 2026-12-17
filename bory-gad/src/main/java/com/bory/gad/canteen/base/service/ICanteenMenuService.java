package com.bory.gad.canteen.base.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.canteen.base.dto.CanteenActionRequest;
import com.bory.gad.canteen.base.dto.CanteenMenuQuery;
import com.bory.gad.canteen.base.dto.CanteenMenuUpsertRequest;
import com.bory.gad.canteen.base.vo.CanteenMenuVO;

/** 员工餐厅菜单服务（草稿→发布→失效/作废，发布保留版本快照）。 */
public interface ICanteenMenuService {

    IPage<CanteenMenuVO> page(CanteenMenuQuery query);

    CanteenMenuVO detail(Long companyId, Long id);

    String create(CanteenMenuUpsertRequest request, String rawKey);

    void update(CanteenMenuUpsertRequest request, String rawKey);

    void publish(Long companyId, Long id, CanteenActionRequest request, String rawKey);

    void expire(Long companyId, Long id, CanteenActionRequest request, String rawKey);

    void cancel(Long companyId, Long id, CanteenActionRequest request, String rawKey);
}
