package com.bory.fms.service.impl;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.common.utils.StringUtils;
import com.bory.fms.constant.FmsConstants;
import com.bory.fms.domain.FmApPayment;
import com.bory.fms.domain.dto.ApPaymentDetail;
import com.bory.fms.domain.dto.ApPaymentSaveRequest;
import com.bory.fms.mapper.FmApPaymentMapper;
import com.bory.fms.service.IFmApPaymentService;
import com.bory.fms.service.IFmApWriteoffService;
import com.bory.fms.support.AmountUtils;
import com.bory.fms.support.ApVoucherSupport;
import com.bory.fms.support.FmsAuditSupport;
import com.bory.system.number.service.BusinessNumberService;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 应付付款单：过账 DR 2202 / CR 1002+OO01（模板 AP_PAYMENT）；红冲要求零核销 */
@Service
public class FmApPaymentServiceImpl implements IFmApPaymentService
{
    private final FmApPaymentMapper paymentMapper;
    private final IFmApWriteoffService writeoffService;
    private final ApVoucherSupport apVoucherSupport;
    private final BusinessNumberService businessNumberService;

    public FmApPaymentServiceImpl(FmApPaymentMapper paymentMapper, IFmApWriteoffService writeoffService,
            ApVoucherSupport apVoucherSupport, BusinessNumberService businessNumberService)
    {
        this.paymentMapper = paymentMapper;
        this.writeoffService = writeoffService;
        this.apVoucherSupport = apVoucherSupport;
        this.businessNumberService = businessNumberService;
    }

    @Override
    public IPage<FmApPayment> selectPage(Page<FmApPayment> page, FmApPayment query,
            LocalDate beginDate, LocalDate endDate)
    {
        LambdaQueryWrapper<FmApPayment> wrapper = new LambdaQueryWrapper<FmApPayment>()
                .eq(FmApPayment::getIsDeleted, 0)
                .like(StringUtils.isNotEmpty(query.getPaymentNo()), FmApPayment::getPaymentNo,
                        query.getPaymentNo())
                .like(StringUtils.isNotEmpty(query.getSupplierName()), FmApPayment::getSupplierName,
                        query.getSupplierName())
                .eq(StringUtils.isNotEmpty(query.getStatus()), FmApPayment::getStatus, query.getStatus())
                .ge(beginDate != null, FmApPayment::getPaymentDate, beginDate)
                .le(endDate != null, FmApPayment::getPaymentDate, endDate)
                .orderByDesc(FmApPayment::getPaymentDate)
                .orderByDesc(FmApPayment::getPaymentNo);
        return paymentMapper.selectPage(page, wrapper);
    }

    @Override
    public ApPaymentDetail selectDetail(Long id)
    {
        FmApPayment payment = requirePayment(id);
        ApPaymentDetail detail = new ApPaymentDetail();
        detail.setPayment(payment);
        detail.setWriteoffs(writeoffService.selectByPaymentId(id));
        return detail;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long save(ApPaymentSaveRequest request)
    {
        validateHeader(request);
        BigDecimal amount = AmountUtils.scale(request.getAmount());
        if (!AmountUtils.isPositive(amount))
        {
            throw new ServiceException("付款金额必须大于 0");
        }
        if (request.getId() == null)
        {
            return createPayment(request, amount);
        }
        updatePayment(request, amount);
        return request.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id)
    {
        FmApPayment payment = requirePayment(id);
        if (!FmsConstants.VOUCHER_DRAFT.equals(payment.getStatus()))
        {
            throw new ServiceException("只有草稿付款单可以删除；已审核请先弃审（暂不支持），已过账请使用红字冲销");
        }
        int updated = paymentMapper.update(null, Wrappers.<FmApPayment>lambdaUpdate()
                .eq(FmApPayment::getId, id)
                .eq(FmApPayment::getStatus, FmsConstants.VOUCHER_DRAFT)
                .set(FmApPayment::getIsDeleted, 2)
                .set(FmApPayment::getUpdateBy, FmsAuditSupport.currentOperator())
                .set(FmApPayment::getUpdateByName, FmsAuditSupport.currentOperatorName()));
        if (updated == 0)
        {
            throw new ServiceException("付款单状态已被他人变更，删除失败");
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void review(Long id)
    {
        requirePayment(id);
        int updated = paymentMapper.update(null, Wrappers.<FmApPayment>lambdaUpdate()
                .eq(FmApPayment::getId, id)
                .eq(FmApPayment::getStatus, FmsConstants.VOUCHER_DRAFT)
                .set(FmApPayment::getStatus, FmsConstants.VOUCHER_REVIEWED)
                .set(FmApPayment::getUpdateBy, FmsAuditSupport.currentOperator())
                .set(FmApPayment::getUpdateByName, FmsAuditSupport.currentOperatorName()));
        if (updated == 0)
        {
            throw new ServiceException("只有草稿付款单可以审核，付款单状态可能已被他人变更");
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void post(Long id)
    {
        FmApPayment payment = paymentMapper.selectForUpdate(id);
        if (payment == null)
        {
            throw new ServiceException("付款单不存在或已被删除");
        }
        if (!FmsConstants.VOUCHER_REVIEWED.equals(payment.getStatus()))
        {
            throw new ServiceException("只有已审核付款单可以过账，付款单状态可能已被他人变更");
        }
        Long voucherId = apVoucherSupport.postPaymentVoucher(payment.getId(), payment.getPaymentNo(),
                payment.getPaymentDate(), payment.getSupplierName(), payment.getAmount());
        int updated = paymentMapper.update(null, Wrappers.<FmApPayment>lambdaUpdate()
                .eq(FmApPayment::getId, id)
                .eq(FmApPayment::getStatus, FmsConstants.VOUCHER_REVIEWED)
                .set(FmApPayment::getStatus, FmsConstants.VOUCHER_POSTED)
                .set(FmApPayment::getVoucherId, voucherId)
                .set(FmApPayment::getPostedAt, LocalDateTime.now())
                .set(FmApPayment::getUpdateBy, FmsAuditSupport.currentOperator())
                .set(FmApPayment::getUpdateByName, FmsAuditSupport.currentOperatorName()));
        if (updated == 0)
        {
            throw new ServiceException("付款单状态已被他人变更，过账失败");
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long reverse(Long id, String reason)
    {
        FmApPayment payment = paymentMapper.selectForUpdate(id);
        if (payment == null)
        {
            throw new ServiceException("付款单不存在或已被删除");
        }
        if (!FmsConstants.VOUCHER_POSTED.equals(payment.getStatus()))
        {
            throw new ServiceException("只有已过账付款单可以红冲");
        }
        if (!AmountUtils.isZero(payment.getAppliedAmount()))
        {
            throw new ServiceException("付款单已发生核销，需先反核销全部核销记录才能红冲");
        }
        Long reversalVoucherId = apVoucherSupport.reverseVoucher(payment.getVoucherId(), reason);
        int updated = paymentMapper.update(null, Wrappers.<FmApPayment>lambdaUpdate()
                .eq(FmApPayment::getId, id)
                .eq(FmApPayment::getStatus, FmsConstants.VOUCHER_POSTED)
                .set(FmApPayment::getStatus, FmsConstants.VOUCHER_REVERSED)
                .set(FmApPayment::getReversalVoucherId, reversalVoucherId)
                .set(FmApPayment::getReversedAt, LocalDateTime.now())
                .set(FmApPayment::getUpdateBy, FmsAuditSupport.currentOperator())
                .set(FmApPayment::getUpdateByName, FmsAuditSupport.currentOperatorName()));
        if (updated == 0)
        {
            throw new ServiceException("付款单状态已被他人变更，红冲失败");
        }
        return reversalVoucherId;
    }

    private Long createPayment(ApPaymentSaveRequest request, BigDecimal amount)
    {
        String requestId = request.getRequestId() == null ? null : request.getRequestId().trim();
        if (StringUtils.isNotEmpty(requestId))
        {
            FmApPayment existing = findByRequestId(requestId);
            if (existing != null)
            {
                return existing.getId();
            }
        }
        Map<String, Object> numberContext = new HashMap<>();
        numberContext.put("businessDate", request.getPaymentDate());
        String paymentNo = businessNumberService.generate(FmsConstants.NUMBER_AP_PAYMENT, numberContext);

        FmApPayment payment = new FmApPayment();
        payment.setPaymentNo(paymentNo);
        payment.setRequestId(requestId);
        applyHeader(payment, request, amount);
        payment.setStatus(FmsConstants.VOUCHER_DRAFT);
        payment.setIsDeleted(0);
        FmsAuditSupport.stampCreate(payment);
        try
        {
            paymentMapper.insert(payment);
        }
        catch (DataIntegrityViolationException e)
        {
            FmApPayment existing = StringUtils.isNotEmpty(requestId) ? findByRequestId(requestId) : null;
            if (existing != null)
            {
                return existing.getId();
            }
            throw e;
        }
        return payment.getId();
    }

    private FmApPayment findByRequestId(String requestId)
    {
        return paymentMapper.selectOne(new LambdaQueryWrapper<FmApPayment>()
                .eq(FmApPayment::getRequestId, requestId)
                .eq(FmApPayment::getIsDeleted, 0)
                .last("LIMIT 1"));
    }

    private void updatePayment(ApPaymentSaveRequest request, BigDecimal amount)
    {
        FmApPayment existing = requirePayment(request.getId());
        if (!FmsConstants.VOUCHER_DRAFT.equals(existing.getStatus()))
        {
            throw new ServiceException("只有草稿付款单可以编辑；已审核付款单暂不支持修改");
        }
        OptimisticLockUtils.requireVersion(request.getVersion(), "应付付款单");
        FmApPayment update = new FmApPayment();
        update.setId(existing.getId());
        applyHeader(update, request, amount);
        update.setVersion(request.getVersion());
        FmsAuditSupport.stampUpdate(update);
        OptimisticLockUtils.checkUpdated(paymentMapper.updateById(update), "应付付款单");
    }

    private void applyHeader(FmApPayment payment, ApPaymentSaveRequest request, BigDecimal amount)
    {
        payment.setPaymentDate(request.getPaymentDate());
        payment.setSupplierId(request.getSupplierId());
        payment.setSupplierCode(StringUtils.isEmpty(request.getSupplierCode())
                ? null : request.getSupplierCode().trim());
        payment.setSupplierName(request.getSupplierName().trim());
        payment.setPaymentMethod(StringUtils.isEmpty(request.getPaymentMethod())
                ? null : request.getPaymentMethod().trim());
        payment.setCurrencyCode(FmsConstants.CURRENCY_CNY);
        payment.setExchangeRate(BigDecimal.ONE);
        payment.setAmount(amount);
        payment.setAppliedAmount(BigDecimal.ZERO.setScale(FmsConstants.AMOUNT_SCALE));
        payment.setUnappliedAmount(amount);
        payment.setRemark(request.getRemark());
    }

    private FmApPayment requirePayment(Long id)
    {
        FmApPayment payment = id == null ? null : paymentMapper.selectById(id);
        if (payment == null || (payment.getIsDeleted() != null && payment.getIsDeleted() != 0))
        {
            throw new ServiceException("付款单不存在或已被删除");
        }
        return payment;
    }

    private void validateHeader(ApPaymentSaveRequest request)
    {
        if (request == null)
        {
            throw new ServiceException("请求不能为空");
        }
        if (request.getPaymentDate() == null)
        {
            throw new ServiceException("付款日期不能为空");
        }
        if (StringUtils.isEmpty(request.getSupplierName()))
        {
            throw new ServiceException("供应商名称不能为空");
        }
        if (request.getAmount() == null)
        {
            throw new ServiceException("付款金额不能为空");
        }
        if (StringUtils.isNotEmpty(request.getCurrencyCode())
                && !FmsConstants.CURRENCY_CNY.equalsIgnoreCase(request.getCurrencyCode().trim()))
        {
            throw new ServiceException("第一期仅支持本位币 CNY，暂不支持外币付款");
        }
    }
}
