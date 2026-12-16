package com.bory.fms.gl.service;

import com.bory.fms.gl.domain.dto.VoucherGenerateCommand;

/** 凭证自动生成服务：业务单据按启用模板生成草稿会计凭证（DRAFT） */
public interface IVoucherGenerateService
{
    /**
     * 按来源系统 + 来源业务类型匹配启用模板，用模板规则取数生成草稿凭证并登记来源关系。
     * <p>
     * 幂等：同一 sourceKey 已登记且来源行归属、凭证头来源、凭证状态、单据金额都与本次命令一致时，
     * 返回已关联的凭证ID，不生成第二张；任一不一致视为来源键冲突直接报错（BORY-12-0338）。
     *
     * @return 新建（或幂等命中的）凭证ID
     */
    Long generate(VoucherGenerateCommand command);

    /** 计算来源单据的幂等键，默认 {@code sourceSystem:sourceType:sourceNo} */
    String resolveSourceKey(VoucherGenerateCommand command);
}
