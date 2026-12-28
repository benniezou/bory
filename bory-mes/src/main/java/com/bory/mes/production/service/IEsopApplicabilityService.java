package com.bory.mes.production.service;

import java.util.List;

import com.bory.mes.production.domain.MesEsopApplicability;
import com.bory.mes.production.domain.MesEsopMatchItemRule;
import com.bory.mes.production.domain.vo.EsopRuleCheckVO;

/**
 * ESOP 适用规则服务（§3.2.2 / §7 M01-M06）。
 * <p>
 * 不可变行链：条件字段修改 = 新行 supersede（同 applicability_code、version_seq+1、DRAFT），
 * 禁 UPDATE 已发布行的条件字段——服务层只有"新增行/状态迁移"两类写路径。
 * </p>
 *
 * @author bory
 * @date 2026-12-28
 */
public interface IEsopApplicabilityService
{
    /** 新建规则行（发号 ESOP_RULE，versionSeq=1，DRAFT） */
    Long create(MesEsopApplicability rule);

    /** 修订：基于基行复制条件字段生成新行（同 code，versionSeq+1，DRAFT）；禁原地改条件 */
    Long revise(Long baseRuleId, MesEsopApplicability changes);

    /** 发布前静态预检（冲突区间重叠阻断；SOP 指向缺失阻断；软维度缺主档仅警告） */
    EsopRuleCheckVO check(Long ruleId);

    /** 发布（仅 DRAFT；预检通过；同 code 旧 ACTIVE 行关段 expire=新 effective，左闭右开，同事务） */
    int publish(Long ruleId);

    /** 停用（ACTIVE→INACTIVE） */
    int disable(Long ruleId);

    /** 某 SOP 的适用关系只读列表（FE-01 X04 跨域只读，写路径仍在规则管理） */
    List<MesEsopApplicability> listBySop(Long sopId);

    /** 行链历史（同 code 全版本，versionSeq 倒序） */
    List<MesEsopApplicability> versions(String applicabilityCode);

    /** 该规则被哪些正式匹配命中过（match_item_rule 追加引用，解释用途 M12） */
    List<MesEsopMatchItemRule> hits(Long applicabilityId);

    /** 分页查询（startPage() 产出的 MP Page 直接进 mapper，total 来自分页拦截器） */
    com.baomidou.mybatisplus.core.metadata.IPage<MesEsopApplicability> selectPage(
            com.baomidou.mybatisplus.extension.plugins.pagination.Page<MesEsopApplicability> page, MesEsopApplicability query);

    MesEsopApplicability selectById(Long id);
}
