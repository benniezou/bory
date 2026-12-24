package com.bory.scm.supplier.risk.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.scm.supplier.risk.domain.ScmSupplierRiskHardTriggerRule;
import com.bory.scm.supplier.risk.domain.ScmSupplierRiskRule;
import com.bory.scm.supplier.risk.dto.ScmSupplierRiskDtos.HardTriggerCreateRequest;
import com.bory.scm.supplier.risk.dto.ScmSupplierRiskDtos.RuleCreateRequest;
import com.bory.scm.supplier.risk.dto.ScmSupplierRiskDtos.RuleQuery;
import com.bory.scm.supplier.risk.dto.ScmSupplierRiskDtos.TriggerQuery;
import com.bory.scm.supplier.risk.vo.ScmSupplierRiskVOs.HardTriggerRuleVO;
import com.bory.scm.supplier.risk.vo.ScmSupplierRiskVOs.RuleDetailVO;
import com.bory.scm.supplier.risk.vo.ScmSupplierRiskVOs.RuleVO;

public interface IScmSupplierRiskRuleService
{
    IPage<RuleVO> pageRules(Page<ScmSupplierRiskRule> page, RuleQuery query);

    RuleDetailVO ruleDetail(Long ruleId);

    RuleDetailVO createRule(RuleCreateRequest request, Long operatorId);

    RuleDetailVO activateRule(Long ruleId, Long operatorId);

    IPage<HardTriggerRuleVO> pageHardTriggers(Page<ScmSupplierRiskHardTriggerRule> page, TriggerQuery query);

    HardTriggerRuleVO createHardTrigger(HardTriggerCreateRequest request, Long operatorId);

    HardTriggerRuleVO activateHardTrigger(Long triggerId, Long operatorId);
}
