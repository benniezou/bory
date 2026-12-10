package com.bory.fms.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.fms.domain.FmGlVoucherTemplate;
import com.bory.fms.domain.dto.VoucherTemplateSaveRequest;

/** 凭证模板服务 */
public interface IFmVoucherTemplateService
{
    IPage<FmGlVoucherTemplate> selectPage(Page<FmGlVoucherTemplate> page, FmGlVoucherTemplate query);

    /** 模板详情（含分录规则） */
    FmGlVoucherTemplate selectDetail(Long id);

    Long create(VoucherTemplateSaveRequest request);

    void update(VoucherTemplateSaveRequest request);

    void delete(Long id);
}
