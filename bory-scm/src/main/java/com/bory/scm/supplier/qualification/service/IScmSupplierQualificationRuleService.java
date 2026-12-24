package com.bory.scm.supplier.qualification.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.scm.supplier.qualification.domain.ScmSupplierQualificationRule;
import com.bory.scm.supplier.qualification.dto.ScmSupplierQualificationDtos;
import com.bory.scm.supplier.qualification.vo.ScmSupplierQualificationVOs;

public interface IScmSupplierQualificationRuleService
{
    IPage<ScmSupplierQualificationVOs.RuleVO> page(Page<ScmSupplierQualificationRule> page,
            ScmSupplierQualificationDtos.RuleQuery query);

    ScmSupplierQualificationVOs.RuleDetailVO detail(Long ruleId);

    ScmSupplierQualificationVOs.RuleDetailVO create(ScmSupplierQualificationDtos.RuleSaveRequest request,
            Long operatorId);

    ScmSupplierQualificationVOs.RuleDetailVO update(Long ruleId,
            ScmSupplierQualificationDtos.RuleSaveRequest request, Long operatorId);

    ScmSupplierQualificationVOs.RuleDetailVO activate(Long ruleId);

    ScmSupplierQualificationVOs.RuleDetailVO deactivate(Long ruleId);
}
