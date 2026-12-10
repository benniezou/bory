package com.bory.fms.service;

import java.util.List;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.fms.domain.FmAccountingPolicy;

/** 核算政策服务 */
public interface IFmAccountingPolicyService
{
    List<FmAccountingPolicy> selectEnabledList();

    IPage<FmAccountingPolicy> selectPage(Page<FmAccountingPolicy> page, FmAccountingPolicy query);

    Long create(FmAccountingPolicy policy);

    void update(FmAccountingPolicy policy);

    void delete(Long id);
}
