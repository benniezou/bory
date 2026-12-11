package com.bory.fms.support;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.StringUtils;
import com.bory.fms.constant.FmsConstants;
import com.bory.fms.domain.FmApInvoice;
import com.bory.fms.domain.FmApInvoiceLine;
import com.bory.fms.domain.FmAuxiliaryItem;
import com.bory.fms.domain.FmAuxiliaryType;
import com.bory.fms.domain.FmGlSubject;
import com.bory.fms.domain.dto.VoucherGenerateCommand;
import com.bory.fms.domain.dto.VoucherSaveRequest;
import com.bory.fms.mapper.FmAuxiliaryItemMapper;
import com.bory.fms.mapper.FmAuxiliaryTypeMapper;
import com.bory.fms.mapper.FmGlSubjectMapper;
import com.bory.fms.service.IFmVoucherGenerateService;
import com.bory.fms.service.IFmVoucherService;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Component;

/**
 * 应付单据过账的凭证通道：
 * <p>
 * 发票的借方科目随行变化，模板引擎每条规则只认固定科目，故发票凭证按行科目分组
 * 「装配」后走手工凭证 save（与手工录入共用校验栈），再 review+post；
 * 付款单科目固定（2202/1002+OO01），仍走模板 AP_PAYMENT，保留财务可配置性。
 * 两条通道最终都复用既有凭证过账（期间行锁、以前期间已结账、借贷平衡），不绕过任何校验。
 */
@Component
public class ApVoucherSupport
{
    private static final int SUMMARY_MAX_LENGTH = 500;

    private static final String AUX_TYPE_SUPPLIER = "SUPPLIER";

    private static final int AUX_ITEM_CODE_MAX_LENGTH = 50;

    private static final int AUX_ITEM_NAME_MAX_LENGTH = 150;

    private final IFmVoucherGenerateService voucherGenerateService;

    private final IFmVoucherService voucherService;

    private final FmGlSubjectMapper subjectMapper;

    private final FmAuxiliaryTypeMapper auxiliaryTypeMapper;

    private final FmAuxiliaryItemMapper auxiliaryItemMapper;

    public ApVoucherSupport(IFmVoucherGenerateService voucherGenerateService,
            IFmVoucherService voucherService, FmGlSubjectMapper subjectMapper,
            FmAuxiliaryTypeMapper auxiliaryTypeMapper, FmAuxiliaryItemMapper auxiliaryItemMapper)
    {
        this.voucherGenerateService = voucherGenerateService;
        this.voucherService = voucherService;
        this.subjectMapper = subjectMapper;
        this.auxiliaryTypeMapper = auxiliaryTypeMapper;
        this.auxiliaryItemMapper = auxiliaryItemMapper;
    }

    /** 发票装配过账：借 Σ行科目不含税 + 借进项税（>0 时）+ 贷应付账款含税合计 */
    public Long postInvoiceVoucher(FmApInvoice invoice, List<FmApInvoiceLine> lines)
    {
        if (lines == null || lines.isEmpty())
        {
            throw new ServiceException("发票明细不存在，无法生成凭证");
        }
        VoucherSaveRequest request = new VoucherSaveRequest();
        request.setVoucherDate(invoice.getInvoiceDate());
        request.setVoucherType(FmsConstants.VOUCHER_TYPE_GENERAL);
        request.setSummary(truncate("应付发票 " + invoice.getInvoiceNo() + " " + invoice.getSupplierName()));

        List<VoucherSaveRequest.VoucherLineRequest> voucherLines = new ArrayList<>();
        Map<Long, BigDecimal> debitBySubject = new LinkedHashMap<>();
        BigDecimal totalTax = BigDecimal.ZERO;
        BigDecimal totalInclTax = BigDecimal.ZERO;
        for (FmApInvoiceLine line : lines)
        {
            debitBySubject.merge(line.getExpenseSubjectId(), AmountUtils.scale(line.getAmountExclTax()),
                    AmountUtils::add);
            totalTax = AmountUtils.add(totalTax, line.getTaxAmount());
            totalInclTax = AmountUtils.add(totalInclTax, line.getAmountInclTax());
        }
        int lineNo = 0;
        for (Map.Entry<Long, BigDecimal> entry : debitBySubject.entrySet())
        {
            if (!AmountUtils.isPositive(entry.getValue()))
            {
                continue;
            }
            lineNo++;
            voucherLines.add(debitLine(lineNo, entry.getKey(), entry.getValue(),
                    "采购入账 " + invoice.getSupplierName()));
        }
        if (AmountUtils.isPositive(totalTax))
        {
            lineNo++;
            voucherLines.add(debitLine(lineNo, requireSubjectId(FmsConstants.SUBJECT_CODE_INPUT_TAX),
                    totalTax, "进项税额"));
        }
        if (!AmountUtils.isPositive(totalInclTax))
        {
            throw new ServiceException("发票含税金额不能为零，无法生成凭证");
        }
        lineNo++;
        VoucherSaveRequest.VoucherLineRequest payableLine = creditLine(lineNo,
                requireSubjectId(FmsConstants.SUBJECT_CODE_AP_PAYABLE), totalInclTax, "确认应付");
        payableLine.setAuxList(List.of(supplierAux(invoice)));
        voucherLines.add(payableLine);
        if (voucherLines.size() < 2)
        {
            throw new ServiceException("发票凭证至少需要两条分录");
        }
        request.setLines(voucherLines);

        VoucherSaveRequest.VoucherSourceRequest source = new VoucherSaveRequest.VoucherSourceRequest();
        source.setSourceSystem(FmsConstants.SOURCE_SYSTEM);
        source.setSourceType(FmsConstants.SOURCE_TYPE_AP_INVOICE);
        source.setSourceId(invoice.getId());
        source.setSourceNo(invoice.getInvoiceNo());
        source.setSourceKey(invoiceSourceKey(invoice.getInvoiceNo()));
        request.setSource(source);

        Long voucherId = voucherService.save(request);
        voucherService.review(voucherId);
        voucherService.post(voucherId);
        return voucherId;
    }

    /** 付款模板过账：sourceType=AP_PAYMENT，变量 amount，模板 AP_PAYMENT 负责科目与现金流量项目 */
    public Long postPaymentVoucher(Long paymentId, String paymentNo, LocalDate paymentDate,
            String supplierName, BigDecimal amount)
    {
        VoucherGenerateCommand command = new VoucherGenerateCommand();
        command.setSourceSystem(FmsConstants.SOURCE_SYSTEM);
        command.setSourceType(FmsConstants.SOURCE_TYPE_AP_PAYMENT);
        command.setSourceId(paymentId);
        command.setSourceNo(paymentNo);
        command.setVoucherDate(paymentDate);
        command.setSummary("应付付款 " + paymentNo + " " + supplierName);
        Map<String, BigDecimal> variables = new HashMap<>();
        variables.put("amount", AmountUtils.scale(amount));
        command.setVariables(variables);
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

    private VoucherSaveRequest.VoucherLineRequest debitLine(int lineNo, Long subjectId,
            BigDecimal amount, String summary)
    {
        VoucherSaveRequest.VoucherLineRequest line = baseLine(lineNo, subjectId, summary);
        line.setDebitAmount(AmountUtils.scale(amount));
        return line;
    }

    private VoucherSaveRequest.VoucherLineRequest creditLine(int lineNo, Long subjectId,
            BigDecimal amount, String summary)
    {
        VoucherSaveRequest.VoucherLineRequest line = baseLine(lineNo, subjectId, summary);
        line.setCreditAmount(AmountUtils.scale(amount));
        return line;
    }

    private VoucherSaveRequest.VoucherLineRequest baseLine(int lineNo, Long subjectId, String summary)
    {
        VoucherSaveRequest.VoucherLineRequest line = new VoucherSaveRequest.VoucherLineRequest();
        line.setLineNo(lineNo);
        line.setSubjectId(subjectId);
        line.setSummary(truncate(summary));
        line.setCurrencyCode(FmsConstants.CURRENCY_CNY);
        line.setExchangeRate(BigDecimal.ONE);
        return line;
    }

    /**
     * 2202 应付账款配置了必填辅助核算【供应商】：自动过账没有手工凭证的辅助档案选择步骤，
     * 故按供应商主数据懒补建辅助档案（source_type=SUPPLIER），保证装配凭证能通过 save 校验且辅助账可追溯。
     */
    private VoucherSaveRequest.VoucherAuxRequest supplierAux(FmApInvoice invoice)
    {
        Long typeId = requireSupplierAuxTypeId();
        FmAuxiliaryItem item = findSupplierAuxItem(typeId, invoice);
        if (item == null)
        {
            item = createSupplierAuxItem(typeId, invoice);
            if (item == null)
            {
                item = findSupplierAuxItem(typeId, invoice);
            }
        }
        if (item == null)
        {
            throw new ServiceException(String.format("无法建立供应商【%s】的辅助核算档案，无法生成应付凭证",
                    invoice.getSupplierName()));
        }
        if (!Integer.valueOf(1).equals(item.getEnabled())
                || (item.getIsDeleted() != null && item.getIsDeleted() != 0))
        {
            throw new ServiceException(String.format("供应商【%s】的辅助核算档案已停用，无法生成应付凭证",
                    invoice.getSupplierName()));
        }
        VoucherSaveRequest.VoucherAuxRequest aux = new VoucherSaveRequest.VoucherAuxRequest();
        aux.setAuxiliaryTypeId(typeId);
        aux.setAuxiliaryItemId(item.getId());
        return aux;
    }

    private Long requireSupplierAuxTypeId()
    {
        List<FmAuxiliaryType> types = auxiliaryTypeMapper.selectList(
                new LambdaQueryWrapper<FmAuxiliaryType>()
                        .eq(FmAuxiliaryType::getTypeCode, AUX_TYPE_SUPPLIER)
                        .eq(FmAuxiliaryType::getIsDeleted, 0)
                        .last("LIMIT 1"));
        if (types.isEmpty() || !Integer.valueOf(1).equals(types.get(0).getEnabled()))
        {
            throw new ServiceException("辅助核算类型【供应商】不存在或已停用，无法生成应付凭证");
        }
        return types.get(0).getId();
    }

    private FmAuxiliaryItem findSupplierAuxItem(Long typeId, FmApInvoice invoice)
    {
        if (invoice.getSupplierId() != null)
        {
            List<FmAuxiliaryItem> bySource = auxiliaryItemMapper.selectList(
                    new LambdaQueryWrapper<FmAuxiliaryItem>()
                            .eq(FmAuxiliaryItem::getTypeId, typeId)
                            .eq(FmAuxiliaryItem::getSourceType, AUX_TYPE_SUPPLIER)
                            .eq(FmAuxiliaryItem::getSourceId, invoice.getSupplierId())
                            .eq(FmAuxiliaryItem::getIsDeleted, 0)
                            .last("LIMIT 1"));
            if (!bySource.isEmpty())
            {
                return bySource.get(0);
            }
        }
        String itemCode = supplierAuxItemCode(invoice);
        if (itemCode == null)
        {
            return null;
        }
        List<FmAuxiliaryItem> byCode = auxiliaryItemMapper.selectList(
                new LambdaQueryWrapper<FmAuxiliaryItem>()
                        .eq(FmAuxiliaryItem::getTypeId, typeId)
                        .eq(FmAuxiliaryItem::getItemCode, itemCode)
                        .eq(FmAuxiliaryItem::getIsDeleted, 0)
                        .last("LIMIT 1"));
        return byCode.isEmpty() ? null : byCode.get(0);
    }

    private FmAuxiliaryItem createSupplierAuxItem(Long typeId, FmApInvoice invoice)
    {
        String itemCode = supplierAuxItemCode(invoice);
        if (itemCode == null)
        {
            throw new ServiceException("供应商缺少编码，无法建立辅助核算档案");
        }
        FmAuxiliaryItem item = new FmAuxiliaryItem();
        item.setTypeId(typeId);
        item.setItemCode(itemCode);
        String name = StringUtils.isEmpty(invoice.getSupplierName())
                ? itemCode : invoice.getSupplierName().trim();
        item.setItemName(name.length() > AUX_ITEM_NAME_MAX_LENGTH
                ? name.substring(0, AUX_ITEM_NAME_MAX_LENGTH) : name);
        item.setSourceType(AUX_TYPE_SUPPLIER);
        item.setSourceId(invoice.getSupplierId());
        item.setEnabled(1);
        item.setIsDeleted(0);
        FmsAuditSupport.stampCreate(item);
        try
        {
            auxiliaryItemMapper.insert(item);
            return item;
        }
        catch (DuplicateKeyException exception)
        {
            // 并发过账时档案被另一事务抢先建立，重查复用
            return null;
        }
    }

    private String supplierAuxItemCode(FmApInvoice invoice)
    {
        String code;
        if (StringUtils.isNotEmpty(invoice.getSupplierCode()))
        {
            code = invoice.getSupplierCode().trim();
        }
        else if (invoice.getSupplierId() != null)
        {
            code = "SUP-" + invoice.getSupplierId();
        }
        else if (StringUtils.isNotEmpty(invoice.getSupplierName()))
        {
            // 设计允许仅名称的供应商快照（supplier_id/code 可为空），按名称建档案兜底
            code = "SUP-" + invoice.getSupplierName().trim();
        }
        else
        {
            return null;
        }
        return code.length() > AUX_ITEM_CODE_MAX_LENGTH
                ? code.substring(0, AUX_ITEM_CODE_MAX_LENGTH) : code;
    }

    private Long requireSubjectId(String subjectCode)
    {
        List<FmGlSubject> subjects = subjectMapper.selectList(new LambdaQueryWrapper<FmGlSubject>()
                .eq(FmGlSubject::getSubjectCode, subjectCode)
                .eq(FmGlSubject::getIsDeleted, 0)
                .last("LIMIT 1"));
        if (subjects.isEmpty())
        {
            throw new ServiceException(String.format("科目 %s 不存在，无法生成应付凭证", subjectCode));
        }
        return subjects.get(0).getId();
    }

    private String invoiceSourceKey(String invoiceNo)
    {
        return FmsConstants.SOURCE_SYSTEM + ":" + FmsConstants.SOURCE_TYPE_AP_INVOICE + ":" + invoiceNo;
    }

    private String truncate(String text)
    {
        if (StringUtils.isEmpty(text))
        {
            return text;
        }
        return text.length() <= SUMMARY_MAX_LENGTH ? text : text.substring(0, SUMMARY_MAX_LENGTH);
    }
}
