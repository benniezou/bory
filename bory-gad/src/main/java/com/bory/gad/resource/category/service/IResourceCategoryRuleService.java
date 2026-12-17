package com.bory.gad.resource.category.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.resource.category.dto.ResourceCategoryRuleQuery;
import com.bory.gad.resource.category.dto.ResourceCategoryRuleUpsertRequest;
import com.bory.gad.resource.category.dto.ResourceStatusRequest;
import com.bory.gad.resource.category.vo.ResourceCategoryRuleHistoryVO;
import com.bory.gad.resource.category.vo.ResourceCategoryRuleVO;

import java.util.List;

/** 分类业务规则服务（gad_resource_category_rule / rule_history）。 */
public interface IResourceCategoryRuleService {

    IPage<ResourceCategoryRuleVO> page(ResourceCategoryRuleQuery query);

    ResourceCategoryRuleVO detail(Long id);

    String create(ResourceCategoryRuleUpsertRequest request, String rawKey);

    void update(ResourceCategoryRuleUpsertRequest request, String rawKey);

    void changeStatus(Long id, ResourceStatusRequest request, String rawKey);

    List<ResourceCategoryRuleHistoryVO> history(Long id);
}
