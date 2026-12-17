package com.bory.gad.affair.catalog.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.affair.catalog.dto.ServiceCategoryQuery;
import com.bory.gad.affair.catalog.dto.ServiceCategoryUpsertRequest;
import com.bory.gad.affair.catalog.vo.ServiceCategoryVO;

/** 行政服务分类服务（GAD-09.1）。 */
public interface IServiceCategoryService {

    IPage<ServiceCategoryVO> page(ServiceCategoryQuery query);

    ServiceCategoryVO detail(Long companyId, Long id);

    String create(ServiceCategoryUpsertRequest request, String rawKey);

    void update(ServiceCategoryUpsertRequest request, String rawKey);

    void enable(Long companyId, Long id, String reason, String rawKey);

    void disable(Long companyId, Long id, String reason, String rawKey);
}
