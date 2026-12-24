package com.bory.scm.supplier.allocation.service;

import java.util.List;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.scm.supplier.allocation.domain.ScmSupplierPurchaseAllocationPolicy;
import com.bory.scm.supplier.allocation.dto.ScmSupplierAllocationDtos.PolicyCreateRequest;
import com.bory.scm.supplier.allocation.dto.ScmSupplierAllocationDtos.PolicyQuery;
import com.bory.scm.supplier.allocation.dto.ScmSupplierAllocationDtos.PolicyVersionCreateRequest;
import com.bory.scm.supplier.allocation.vo.ScmSupplierAllocationVOs.PolicyDetailVO;
import com.bory.scm.supplier.allocation.vo.ScmSupplierAllocationVOs.PolicyVersionDetailVO;
import com.bory.scm.supplier.allocation.vo.ScmSupplierAllocationVOs.PolicyVersionVO;
import com.bory.scm.supplier.allocation.vo.ScmSupplierAllocationVOs.PolicyVO;

public interface IScmSupplierPurchaseAllocationService
{
    IPage<PolicyVO> pagePolicies(Page<ScmSupplierPurchaseAllocationPolicy> page, PolicyQuery query);

    PolicyDetailVO policyDetail(Long policyId);

    List<PolicyVersionVO> policyVersions(Long policyId);

    PolicyVersionDetailVO policyVersionDetail(Long versionId);

    PolicyDetailVO createPolicy(PolicyCreateRequest request, Long operatorId);

    PolicyDetailVO createPolicyVersion(Long policyId, PolicyVersionCreateRequest request,
            Long operatorId);

    PolicyDetailVO publishPolicyVersion(Long policyId, Long versionId, Long operatorId);
}
