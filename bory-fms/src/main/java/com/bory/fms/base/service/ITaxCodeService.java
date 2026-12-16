package com.bory.fms.base.service;

import java.util.List;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.fms.base.domain.TaxCode;

/** 税码档案服务 */
public interface ITaxCodeService
{
    /** 启用税码（下拉用），按 tax_code 升序 */
    List<TaxCode> selectEnabledList();

    IPage<TaxCode> selectPage(Page<TaxCode> page, TaxCode query);

    TaxCode selectById(Long id);

    Long create(TaxCode taxCode);

    void update(TaxCode taxCode);

    void delete(Long id);
}
