package com.bory.qms.Inspection.service;

import java.util.List;
import java.util.Map;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.qms.Inspection.domain.InspectionPlan;
import com.bory.qms.Inspection.domain.InspectionPlanItem;
import com.bory.qms.Inspection.domain.InspectionPlanScope;

/**
 * 检验方案服务（版本化；发布后不可变，改版新建版本）
 *
 * @author bory
 * @date 2026-12-09
 */
public interface IInspectionPlanService
{
    IPage<InspectionPlan> selectPage(Page<InspectionPlan> page, InspectionPlan query);

    Map<String, Object> detail(Long id);

    Long create(InspectionPlan plan, List<InspectionPlanScope> scopes,
            List<InspectionPlanItem> items, Long userId);

    void update(InspectionPlan plan, List<InspectionPlanScope> scopes,
            List<InspectionPlanItem> items, Long userId);

    void delete(Long id);

    void publish(Long id, Long userId);

    void obsolete(Long id, Long userId);

    Long createNewVersion(Long id, Long userId);

    List<InspectionPlanItem> selectItems(Long planId);

    List<InspectionPlanScope> selectScopes(Long planId);

    /**
     * 按检验类型与业务对象匹配唯一适用方案（已发布、生效期内、优先级数字小者优先，
     * 具体对象优先于通配 0，找不到必须失败）
     */
    InspectionPlan findApplicablePlan(String inspectionType, Long materialId, Long productId,
            Long processId, Long supplierId, Long equipmentId);
}
