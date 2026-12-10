package com.bory.fms.service;

import java.util.List;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.fms.domain.FmTaxCode;

/** 税码档案服务 */
public interface IFmTaxCodeService
{
    /** 启用税码（下拉用），按 tax_code 升序 */
    List<FmTaxCode> selectEnabledList();

    IPage<FmTaxCode> selectPage(Page<FmTaxCode> page, FmTaxCode query);

    FmTaxCode selectById(Long id);

    Long create(FmTaxCode taxCode);

    void update(FmTaxCode taxCode);

    void delete(Long id);
}
