package com.bory.fms.base.service;

import java.util.List;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.fms.base.domain.AccountingPolicy;

/** 核算政策服务 */
public interface IAccountingPolicyService
{
    List<AccountingPolicy> selectEnabledList();

    IPage<AccountingPolicy> selectPage(Page<AccountingPolicy> page, AccountingPolicy query);

    Long create(AccountingPolicy policy);

    void update(AccountingPolicy policy);

    void delete(Long id);
}
