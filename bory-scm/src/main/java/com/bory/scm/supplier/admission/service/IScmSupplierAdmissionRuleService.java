package com.bory.scm.supplier.admission.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.scm.supplier.admission.domain.ScmSupplierAdmissionRule;
import com.bory.scm.supplier.admission.dto.ScmSupplierAdmissionDtos;
import com.bory.scm.supplier.admission.vo.ScmSupplierAdmissionVOs;

public interface IScmSupplierAdmissionRuleService
{
    IPage<ScmSupplierAdmissionVOs.RuleVO> page(Page<ScmSupplierAdmissionRule> page,
            ScmSupplierAdmissionDtos.RuleQuery query);

    ScmSupplierAdmissionVOs.RuleDetailVO detail(Long ruleId);

    ScmSupplierAdmissionVOs.RuleDetailVO create(ScmSupplierAdmissionDtos.RuleSaveRequest request, Long operatorId);

    ScmSupplierAdmissionVOs.RuleDetailVO update(Long ruleId, ScmSupplierAdmissionDtos.RuleSaveRequest request,
            Long operatorId);

    ScmSupplierAdmissionVOs.RuleDetailVO activate(Long ruleId);

    ScmSupplierAdmissionVOs.RuleDetailVO deactivate(Long ruleId);
}
