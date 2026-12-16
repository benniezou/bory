package com.bory.fms.gl.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.fms.gl.domain.GlVoucherTemplate;
import com.bory.fms.gl.domain.dto.VoucherTemplateSaveRequest;

/** 凭证模板服务 */
public interface IVoucherTemplateService
{
    IPage<GlVoucherTemplate> selectPage(Page<GlVoucherTemplate> page, GlVoucherTemplate query);

    /** 模板详情（含分录规则） */
    GlVoucherTemplate selectDetail(Long id);

    Long create(VoucherTemplateSaveRequest request);

    void update(VoucherTemplateSaveRequest request);

    void delete(Long id);
}
