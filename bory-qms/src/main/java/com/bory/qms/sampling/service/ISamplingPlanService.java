package com.bory.qms.sampling.service;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.qms.sampling.domain.SamplingPlan;
import com.bory.qms.sampling.domain.SamplingRule;

/**
 * 自定义抽样方案服务（版本化；发布后不可变，改版新建版本）
 *
 * @author bory
 * @date 2026-12-09
 */
public interface ISamplingPlanService
{
    IPage<SamplingPlan> selectPage(Page<SamplingPlan> page, SamplingPlan query);

    List<SamplingPlan> selectPublished();

    Map<String, Object> detail(Long planId);

    List<SamplingRule> selectRules(Long planId);

    Long create(SamplingPlan plan, List<SamplingRule> rules, Long userId);

    void update(SamplingPlan plan, List<SamplingRule> rules, Long userId);

    void delete(Long id);

    void publish(Long id, Long userId);

    void obsolete(Long id, Long userId);

    Long createNewVersion(Long id, Long userId);

    Map<String, Object> preview(Long planId, BigDecimal lotQty);
}
