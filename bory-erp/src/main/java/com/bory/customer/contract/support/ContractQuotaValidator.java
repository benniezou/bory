package com.bory.customer.contract.support;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.Objects;

import com.bory.common.exception.ServiceException;
import com.bory.sales.crm.dto.SalesCrmContract;
import com.bory.sales.crm.dto.SalesCrmContractLine;
import com.bory.sales.crm.mapper.SalesCrmMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * 合约额度并发防超卖校验器（CRM 合约口径）。
 * <p>
 * 销售订单行引用合约明细（crm_contract_item.id）时，在下单事务内：
 * 1. FOR UPDATE 锁合约明细行，串行化同一合约行的并发下单；
 * 2. 对 sales_order_line 做当前读聚合（排除作废订单），校验
 *    已占用 + 本次数量 <= 合约约定数量；
 * 3. 校验合约状态/有效期/客户/物料，以及与合约单价的一致性（含税/未税自动换算）。
 * </p>
 * <p>
 * 合约主档与明细均不存累计列，作废/软删订单天然释放额度，无需回写。
 * </p>
 *
 * @author bory
 * @date 2026-12-01
 */
@Component
public class ContractQuotaValidator
{
    public static final String STATUS_ACTIVE = "ACTIVE";
    public static final String STATUS_DRAFT = "DRAFT";
    public static final String STATUS_EXPIRED = "EXPIRED";
    public static final String STATUS_TERMINATED = "TERMINATED";

    private static final BigDecimal ONE = BigDecimal.ONE;
    private static final BigDecimal ZERO6 = BigDecimal.ZERO.setScale(6);

    @Autowired
    private SalesCrmMapper salesCrmMapper;

    @Value("${bory.crm.company-id:1}")
    private Long companyId = 1L;

    /** 校验通过的合约主档与明细（供调用方回填单价/单位快照） */
    public record QuotaCheck(SalesCrmContract contract, SalesCrmContractLine line) {}

    /**
     * 行锁读取合约明细并校验额度：状态、有效期、客户、物料、剩余数量。
     *
     * @param contractLineId CRM 合约明细ID
     * @param customerId     订单客户ID
     * @param materialId     订单行物料ID
     * @param addQty         本次订购数量（同一订单多行引用同一合约行时应传合计）
     * @return 校验通过的合约主档与明细
     */
    @Transactional(rollbackFor = Exception.class)
    public QuotaCheck lockAndCheck(Long contractLineId, Long customerId, Long materialId, BigDecimal addQty)
    {
        if (contractLineId == null)
        {
            throw new ServiceException("合约明细ID不能为空");
        }
        // 先锁合约明细行：同一合约行的并发送单在此串行
        SalesCrmContractLine line = salesCrmMapper.selectContractLineForUpdate(companyId, contractLineId);
        if (line == null)
        {
            throw new ServiceException("合约明细不存在或已删除，请刷新合约后重试");
        }
        SalesCrmContract contract = salesCrmMapper.selectContractById(companyId, line.getContractId());
        if (contract == null)
        {
            throw new ServiceException("合约主档不存在或已删除，请刷新合约后重试");
        }
        if (!Objects.equals(contract.getCustomerId(), customerId))
        {
            throw new ServiceException(String.format("合约【%s】不属于当前客户，不能引用", contract.getSystemCode()));
        }
        if (!Objects.equals(line.getMaterialId(), materialId))
        {
            throw new ServiceException(String.format("合约【%s】第 %d 行物料与订单行物料不一致",
                    contract.getSystemCode(), displayLineNo(line.getLineNo())));
        }
        requireActive(contract);

        BigDecimal qty = nvl(addQty).setScale(6, RoundingMode.HALF_UP);
        BigDecimal occupied = nvl(salesCrmMapper.sumOrderedQtyForUpdate(contractLineId));
        BigDecimal available = nvl(line.getContractQty()).subtract(occupied);
        if (qty.signum() <= 0)
        {
            throw new ServiceException("本次订购数量必须大于 0");
        }
        if (qty.compareTo(available) > 0)
        {
            throw new ServiceException(String.format(
                    "合约【%s】物料【%s】额度不足：约定数量 %s，已占用 %s，剩余 %s，本次需要 %s",
                    contract.getSystemCode(), line.getMaterialCode(),
                    plain(line.getContractQty()), plain(occupied), plain(available), plain(qty)));
        }
        return new QuotaCheck(contract, line);
    }

    /**
     * 校验订单行物料与合约行物料一致。
     */
    public void assertMaterialMatches(QuotaCheck check, Long materialId, int rowNo)
    {
        if (!Objects.equals(check.line().getMaterialId(), materialId))
        {
            throw new ServiceException(String.format("第 %d 行物料与合约【%s】第 %d 行物料不一致",
                    rowNo, check.contract().getSystemCode(), displayLineNo(check.line().getLineNo())));
        }
    }

    /**
     * 校验订单行未税单价与合约单价一致（含税单价按合约明细税率自动还原为未税）。
     * <p>
     * 合约单价是唯一价格基准：下单引用合约行时必须原价执行，避免绕过合约价控。
     * </p>
     */
    public void assertPriceMatches(QuotaCheck check, BigDecimal orderPriceExclTax, int rowNo)
    {
        BigDecimal contractPrice = nvl(check.line().getContractPrice());
        boolean taxIncluded = Integer.valueOf(1).equals(check.contract().getTaxIncluded());
        BigDecimal contractExcl;
        if (taxIncluded)
        {
            BigDecimal rate = nvl(check.line().getTaxRate());
            contractExcl = contractPrice.divide(ONE.add(rate), 6, RoundingMode.HALF_UP);
        }
        else
        {
            contractExcl = contractPrice.setScale(6, RoundingMode.HALF_UP);
        }
        BigDecimal orderPrice = nvl(orderPriceExclTax).setScale(6, RoundingMode.HALF_UP);
        if (contractExcl.compareTo(orderPrice) != 0)
        {
            throw new ServiceException(String.format(
                    "第 %d 行单价与合约价不一致：合约未税单价 %s（%s），订单未税单价 %s；引用合约行的订单必须按合约价执行",
                    rowNo, plain(contractExcl),
                    taxIncluded ? "含税价 " + plain(contractPrice) : "未税价",
                    plain(orderPrice)));
        }
    }

    private void requireActive(SalesCrmContract contract)
    {
        String status = contract.getContractStatus();
        if (!STATUS_ACTIVE.equals(status))
        {
            String hint = switch (status == null ? "" : status)
            {
                case STATUS_DRAFT -> "合约未生效";
                case STATUS_EXPIRED -> "合约已到期";
                case STATUS_TERMINATED -> "合约已终止";
                default -> "合约状态异常（" + status + "）";
            };
            throw new ServiceException(String.format("合约【%s】%s，不能引用下单", contract.getSystemCode(), hint));
        }
        LocalDate today = LocalDate.now();
        LocalDate effectiveDate = contract.getEffectiveDate();
        LocalDate expiryDate = contract.getExpiryDate();
        if (effectiveDate == null || expiryDate == null
                || today.isBefore(effectiveDate) || today.isAfter(expiryDate))
        {
            throw new ServiceException(String.format("合约【%s】不在有效期内（%s ~ %s），不能引用下单",
                    contract.getSystemCode(), effectiveDate, expiryDate));
        }
    }

    private static int displayLineNo(Integer lineNo)
    {
        int value = lineNo == null ? 0 : lineNo;
        return value > 0 && value % 10 == 0 ? value / 10 : value;
    }

    private static BigDecimal nvl(BigDecimal value)
    {
        return value == null ? ZERO6 : value;
    }

    private static String plain(BigDecimal value)
    {
        return nvl(value).stripTrailingZeros().toPlainString();
    }
}
