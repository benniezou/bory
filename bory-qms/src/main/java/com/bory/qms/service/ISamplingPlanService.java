package com.bory.qms.service;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.qms.domain.QmSamplingPlan;
import com.bory.qms.domain.QmSamplingRule;

/**
 * 自定义抽样方案服务（版本化；发布后不可变，改版新建版本）
 *
 * @author bory
 * @date 2026-12-09
 */
public interface ISamplingPlanService
{
    IPage<QmSamplingPlan> selectPage(Page<QmSamplingPlan> page, QmSamplingPlan query);

    List<QmSamplingPlan> selectPublished();

    Map<String, Object> detail(Long planId);

    List<QmSamplingRule> selectRules(Long planId);

    Long create(QmSamplingPlan plan, List<QmSamplingRule> rules, Long userId);

    void update(QmSamplingPlan plan, List<QmSamplingRule> rules, Long userId);

    void delete(Long id);

    void publish(Long id, Long userId);

    void obsolete(Long id, Long userId);

    Long createNewVersion(Long id, Long userId);

    Map<String, Object> preview(Long planId, BigDecimal lotQty);
}
