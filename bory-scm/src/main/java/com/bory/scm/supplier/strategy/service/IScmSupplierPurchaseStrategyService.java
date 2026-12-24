package com.bory.scm.supplier.strategy.service;

import java.util.List;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.scm.supplier.strategy.domain.ScmSupplierPurchaseStrategy;
import com.bory.scm.supplier.strategy.dto.ScmSupplierStrategyDtos.StrategyCreateRequest;
import com.bory.scm.supplier.strategy.dto.ScmSupplierStrategyDtos.StrategyQuery;
import com.bory.scm.supplier.strategy.dto.ScmSupplierStrategyDtos.StrategyResolveRequest;
import com.bory.scm.supplier.strategy.dto.ScmSupplierStrategyDtos.StrategyVersionCreateRequest;
import com.bory.scm.supplier.strategy.vo.ScmSupplierStrategyVOs.ResolvedStrategyVO;
import com.bory.scm.supplier.strategy.vo.ScmSupplierStrategyVOs.StrategyDetailVO;
import com.bory.scm.supplier.strategy.vo.ScmSupplierStrategyVOs.StrategyVO;
import com.bory.scm.supplier.strategy.vo.ScmSupplierStrategyVOs.StrategyVersionDetailVO;
import com.bory.scm.supplier.strategy.vo.ScmSupplierStrategyVOs.StrategyVersionVO;

public interface IScmSupplierPurchaseStrategyService
{
    IPage<StrategyVO> pageStrategies(Page<ScmSupplierPurchaseStrategy> page, StrategyQuery query);

    StrategyDetailVO strategyDetail(Long strategyId);

    List<StrategyVersionVO> strategyVersions(Long strategyId);

    StrategyVersionDetailVO strategyVersionDetail(Long versionId);

    StrategyDetailVO createStrategy(StrategyCreateRequest request, Long operatorId);

    StrategyDetailVO createStrategyVersion(Long strategyId, StrategyVersionCreateRequest request,
            Long operatorId);

    StrategyVersionVO publishStrategyVersion(Long versionId, Long operatorId);

    ResolvedStrategyVO resolveStrategy(StrategyResolveRequest request);
}
