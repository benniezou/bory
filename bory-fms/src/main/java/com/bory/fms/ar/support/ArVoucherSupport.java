package com.bory.fms.ar.support;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Map;
import com.bory.common.exception.ServiceException;
import com.bory.fms.constant.FinanceConstants;
import com.bory.fms.gl.domain.dto.VoucherGenerateCommand;
import com.bory.fms.gl.service.IVoucherGenerateService;
import com.bory.fms.gl.service.IVoucherService;
import org.springframework.stereotype.Component;

import com.bory.fms.support.AmountUtils;
/**
 * 业务单据过账的凭证通道：生成 DRAFT → 审核 → 过账，全程复用既有凭证口径
 * （模板匹配、期间行锁、以前期间已结账、借贷平衡），不绕过任何校验。
 * <p>
 * 幂等：凭证生成的 sourceKey（sourceSystem:sourceType:sourceNo）由生成器保证，
 * 且只有归属与金额都与本单一致的命中才复用；单据层重复过账由 AR 服务的行锁 + 状态 CAS 拦截。
 */
@Component
public class ArVoucherSupport
{
    private final IVoucherGenerateService voucherGenerateService;

    private final IVoucherService voucherService;

    public ArVoucherSupport(IVoucherGenerateService voucherGenerateService,
            IVoucherService voucherService)
    {
        this.voucherGenerateService = voucherGenerateService;
        this.voucherService = voucherService;
    }

    public Long postBusinessVoucher(String sourceType, Long sourceId, String sourceNo,
            LocalDate voucherDate, String summary, Map<String, BigDecimal> variables,
            BigDecimal expectedAmount)
    {
        VoucherGenerateCommand command = new VoucherGenerateCommand();
        command.setSourceSystem(FinanceConstants.SOURCE_SYSTEM);
        command.setSourceType(sourceType);
        command.setSourceId(sourceId);
        command.setSourceNo(sourceNo);
        command.setVoucherDate(voucherDate);
        command.setSummary(summary);
        command.setVariables(variables);
        command.setExpectedAmount(expectedAmount == null ? null : AmountUtils.scale(expectedAmount));
        // 来源键归属、凭证状态与单据金额一致性由 generate 兜底，不一致直接抛错，本方法不再背书
        Long voucherId = voucherGenerateService.generate(command);
        voucherService.review(voucherId);
        voucherService.post(voucherId);
        return voucherId;
    }

    /** 红冲单据已关联的 GL 凭证；冲销凭证由既有 reverse 逻辑同期间直接过账 */
    public Long reverseVoucher(Long voucherId, String reason)
    {
        if (voucherId == null)
        {
            throw new ServiceException("单据未关联 GL 凭证，无法红冲");
        }
        return voucherService.reverse(voucherId, reason);
    }
}
