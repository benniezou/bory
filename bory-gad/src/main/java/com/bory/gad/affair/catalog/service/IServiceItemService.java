package com.bory.gad.affair.catalog.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.affair.catalog.dto.ServiceItemQuery;
import com.bory.gad.affair.catalog.dto.ServiceItemRequirementInput;
import com.bory.gad.affair.catalog.dto.ServiceItemUpsertRequest;
import com.bory.gad.affair.catalog.vo.ServiceItemRequirementVO;
import com.bory.gad.affair.catalog.vo.ServiceItemVO;

import java.util.List;

/** 行政服务项目服务（GAD-09.2）。 */
public interface IServiceItemService {

    IPage<ServiceItemVO> page(ServiceItemQuery query);

    ServiceItemVO detail(Long companyId, Long id);

    String create(ServiceItemUpsertRequest request, String rawKey);

    void update(ServiceItemUpsertRequest request, String rawKey);

    void enable(Long companyId, Long id, String reason, String rawKey);

    void disable(Long companyId, Long id, String reason, String rawKey);

    List<ServiceItemRequirementVO> requirements(Long companyId, Long itemId);

    void replaceRequirements(Long companyId, Long itemId, List<ServiceItemRequirementInput> requirements,
                             String rawKey);
}
