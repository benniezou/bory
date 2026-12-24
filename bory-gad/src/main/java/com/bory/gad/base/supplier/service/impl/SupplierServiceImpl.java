package com.bory.gad.base.supplier.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.gad.base.supplier.constants.SupplierConstants;
import com.bory.gad.base.supplier.domain.Supplier;
import com.bory.gad.base.supplier.domain.SupplierBankAccount;
import com.bory.gad.base.supplier.domain.SupplierContact;
import com.bory.gad.base.supplier.dto.SupplierQuery;
import com.bory.gad.base.supplier.dto.SupplierStatusRequest;
import com.bory.gad.base.supplier.dto.SupplierUpsertRequest;
import com.bory.gad.base.supplier.mapper.GadSupplierBankAccountMapper;
import com.bory.gad.base.supplier.mapper.GadSupplierContactMapper;
import com.bory.gad.base.supplier.mapper.GadSupplierMapper;
import com.bory.gad.base.supplier.mapper.SupplierReferenceQueryMapper;
import com.bory.gad.base.supplier.service.ISupplierService;
import com.bory.gad.base.supplier.support.SupplierJsonSupport;
import com.bory.gad.base.supplier.vo.SupplierOptionVO;
import com.bory.gad.base.supplier.vo.SupplierVO;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.BusinessNumberGenerator;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.common.support.RequestFingerprint;
import com.bory.gad.common.support.ValueFormats;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/** GAD 独立供应商主档服务（编码自动生成、状态启停、引用保护删除与级联软删）。 */
@Service("gadSupplierServiceImpl")
public class SupplierServiceImpl implements ISupplierService {

    private static final String BIZ = SupplierConstants.BIZ_SUPPLIER;

    private static final String LABEL = "供应商档案";

    private static final BigDecimal MAX_REGISTERED_CAPITAL = new BigDecimal("9999999999999999.99");

    private final GadSupplierMapper supplierMapper;

    private final GadSupplierContactMapper contactMapper;

    private final GadSupplierBankAccountMapper bankAccountMapper;

    private final SupplierReferenceQueryMapper referenceMapper;

    private final BusinessNumberGenerator numberGenerator;

    private final AuditTrail auditTrail;

    private final IdempotencyGuard idempotencyGuard;

    public SupplierServiceImpl(GadSupplierMapper supplierMapper, GadSupplierContactMapper contactMapper,
                               GadSupplierBankAccountMapper bankAccountMapper,
                               SupplierReferenceQueryMapper referenceMapper,
                               BusinessNumberGenerator numberGenerator, AuditTrail auditTrail,
                               IdempotencyGuard idempotencyGuard) {
        this.supplierMapper = supplierMapper;
        this.contactMapper = contactMapper;
        this.bankAccountMapper = bankAccountMapper;
        this.referenceMapper = referenceMapper;
        this.numberGenerator = numberGenerator;
        this.auditTrail = auditTrail;
        this.idempotencyGuard = idempotencyGuard;
    }

    @Override
    public IPage<SupplierVO> page(SupplierQuery query) {
        SupplierQuery q = query == null ? new SupplierQuery() : query;
        long pageNum = q.getPageNum() == null || q.getPageNum() <= 0L ? 1L : q.getPageNum();
        long pageSize = q.getPageSize() == null || q.getPageSize() <= 0L ? 10L : Math.min(q.getPageSize(), 200L);
        Page<Supplier> page = new Page<>(pageNum, pageSize);
        var wrapper = Wrappers.<Supplier>lambdaQuery()
                .like(StringUtils.hasText(q.getSupplierCode()), Supplier::getSupplierCode, trim(q.getSupplierCode()))
                .like(StringUtils.hasText(q.getSupplierName()), Supplier::getSupplierName, trim(q.getSupplierName()))
                .like(StringUtils.hasText(q.getShortName()), Supplier::getShortName, trim(q.getShortName()))
                .like(StringUtils.hasText(q.getCreditCode()), Supplier::getCreditCode, trim(q.getCreditCode()))
                .eq(StringUtils.hasText(q.getSupplierType()), Supplier::getSupplierType, trim(q.getSupplierType()))
                .eq(StringUtils.hasText(q.getSupplierLevel()), Supplier::getSupplierLevel, trim(q.getSupplierLevel()))
                .eq(StringUtils.hasText(q.getStatus()), Supplier::getStatus, upperOrNull(q.getStatus()))
                .orderByDesc(Supplier::getCreatedAt)
                .orderByDesc(Supplier::getId);
        if (StringUtils.hasText(q.getKeyword())) {
            String kw = q.getKeyword().trim();
            wrapper.and(w -> w.like(Supplier::getSupplierCode, kw)
                    .or().like(Supplier::getSupplierName, kw)
                    .or().like(Supplier::getShortName, kw)
                    .or().like(Supplier::getCreditCode, kw));
        }
        IPage<Supplier> source = supplierMapper.selectPage(page, wrapper);
        Page<SupplierVO> result = new Page<>(source.getCurrent(), source.getSize(), source.getTotal());
        result.setRecords(source.getRecords().stream().map(this::toVO).collect(Collectors.toList()));
        return result;
    }

    @Override
    public SupplierVO detail(Long id) {
        return toVO(requireSupplier(id));
    }

    @Override
    public List<SupplierOptionVO> options() {
        List<Supplier> suppliers = supplierMapper.selectList(Wrappers.<Supplier>lambdaQuery()
                .eq(Supplier::getStatus, SupplierConstants.STATUS_ACTIVE)
                .orderByAsc(Supplier::getSupplierCode)
                .orderByAsc(Supplier::getId)
                .last("LIMIT 200"));
        return suppliers.stream().map(supplier -> {
            SupplierOptionVO vo = new SupplierOptionVO();
            vo.setId(ValueFormats.id(supplier.getId()));
            vo.setSupplierCode(supplier.getSupplierCode());
            vo.setSupplierName(supplier.getSupplierName());
            vo.setShortName(supplier.getShortName());
            return vo;
        }).collect(Collectors.toList());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String create(SupplierUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = upsertFingerprint(SupplierConstants.ACTION_CREATE, null, request);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        Supplier supplier = new Supplier();
        applyFields(supplier, request);
        ensureUnique(supplier.getSupplierName(), supplier.getCreditCode(), null);
        LocalDateTime now = LocalDateTime.now();
        supplier.setSupplierCode(numberGenerator.next(SupplierConstants.NUMBER_RULE_SUPPLIER, null));
        supplier.setStatus(SupplierConstants.STATUS_ACTIVE);
        supplier.setDelFlag("0");
        supplier.setCreatedBy(operator.getOperatorId());
        supplier.setUpdatedBy(operator.getOperatorId());
        supplier.setCreatedAt(now);
        supplier.setUpdatedAt(now);
        try {
            supplierMapper.insert(supplier);
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("供应商编码、名称或统一社会信用代码已存在，请重试");
        }
        auditTrail.logStatus(BIZ, supplier.getId(), StatusLog.DIM_BUSINESS,
                null, SupplierConstants.STATUS_ACTIVE, SupplierConstants.ACTION_CREATE, operator, null);
        idempotencyGuard.record(BIZ, key, fingerprint, supplier.getId(), operator.getOperatorId());
        return String.valueOf(supplier.getId());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(Long id, SupplierUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        Long supplierId = ValueFormats.requireId(id, "供应商ID");
        OperatorContext operator = OperatorContext.current();
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = upsertFingerprint(SupplierConstants.ACTION_UPDATE, supplierId, request);
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        Supplier current = requireSupplier(supplierId);
        Supplier patch = new Supplier();
        applyFields(patch, request);
        ensureUnique(patch.getSupplierName(), patch.getCreditCode(), supplierId);
        int rows;
        try {
            rows = supplierMapper.update(null, Wrappers.<Supplier>lambdaUpdate()
                    .set(Supplier::getSupplierName, patch.getSupplierName())
                    .set(Supplier::getShortName, patch.getShortName())
                    .set(Supplier::getSupplierType, patch.getSupplierType())
                    .set(Supplier::getSupplierLevel, patch.getSupplierLevel())
                    .set(Supplier::getCreditCode, patch.getCreditCode())
                    .set(Supplier::getCompanyStatus, patch.getCompanyStatus())
                    .set(Supplier::getEstablishedDate, patch.getEstablishedDate())
                    .set(Supplier::getRegisteredCapital, patch.getRegisteredCapital())
                    .set(Supplier::getRegisteredCapitalCurrency, patch.getRegisteredCapitalCurrency())
                    .set(Supplier::getRegAddress, patch.getRegAddress())
                    .set(Supplier::getOfficeAddress, patch.getOfficeAddress())
                    .set(Supplier::getWebsite, patch.getWebsite())
                    .set(Supplier::getZipCode, patch.getZipCode())
                    .set(Supplier::getCountryCode, patch.getCountryCode())
                    .set(Supplier::getTaxpayerId, patch.getTaxpayerId())
                    .set(Supplier::getTaxpayerType, patch.getTaxpayerType())
                    .set(Supplier::getSettlementCurrency, patch.getSettlementCurrency())
                    .set(Supplier::getPaymentTerms, patch.getPaymentTerms())
                    .set(Supplier::getFreightPay, patch.getFreightPay())
                    .set(Supplier::getTransportMode, patch.getTransportMode())
                    .set(Supplier::getTradeTerms, patch.getTradeTerms())
                    .set(Supplier::getMaterialCategories, patch.getMaterialCategories())
                    .set(Supplier::getCoreProductsDesc, patch.getCoreProductsDesc())
                    .set(Supplier::getDeliveryLeadTime, patch.getDeliveryLeadTime())
                    .set(Supplier::getRemark, patch.getRemark())
                    .set(Supplier::getUpdatedBy, operator.getOperatorId())
                    .set(Supplier::getUpdatedAt, LocalDateTime.now())
                    .eq(Supplier::getId, supplierId)
                    .eq(Supplier::getStatus, current.getStatus()));
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("供应商名称或统一社会信用代码已存在，请重试");
        }
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(BIZ, supplierId, StatusLog.DIM_BUSINESS,
                current.getStatus(), current.getStatus(), SupplierConstants.ACTION_UPDATE, operator, null);
        idempotencyGuard.record(BIZ, key, fingerprint, supplierId, operator.getOperatorId());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void changeStatus(Long id, SupplierStatusRequest request, String rawKey) {
        Long supplierId = ValueFormats.requireId(id, "供应商ID");
        OperatorContext operator = OperatorContext.current();
        String key = idempotencyGuard.requireKey(rawKey);
        String target = normalizeStatus(request == null ? null : request.getTargetStatus());
        String reason = trimReason(request == null ? null : request.getReason());
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, SupplierConstants.ACTION_STATUS,
                str(supplierId), target, str(reason)));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        Supplier current = requireSupplier(supplierId);
        String fromStatus = current.getStatus();
        if (target.equals(fromStatus)) {
            throw new ServiceException("供应商当前已是 " + target + " 状态，无需重复变更");
        }
        int rows = supplierMapper.update(null, Wrappers.<Supplier>lambdaUpdate()
                .set(Supplier::getStatus, target)
                .set(Supplier::getUpdatedBy, operator.getOperatorId())
                .set(Supplier::getUpdatedAt, LocalDateTime.now())
                .eq(Supplier::getId, supplierId)
                .eq(Supplier::getStatus, fromStatus));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(BIZ, supplierId, StatusLog.DIM_BUSINESS,
                fromStatus, target, SupplierConstants.ACTION_STATUS, operator, truncate(reason));
        idempotencyGuard.record(BIZ, key, fingerprint, supplierId, operator.getOperatorId());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id, String rawKey) {
        Long supplierId = ValueFormats.requireId(id, "供应商ID");
        OperatorContext operator = OperatorContext.current();
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, SupplierConstants.ACTION_DELETE,
                str(supplierId)));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        Supplier current = requireSupplier(supplierId);
        if (referenceMapper.countBusinessReferences(supplierId) > 0L) {
            throw new ServiceException("该供应商已被业务单据引用，不能删除，请改为停用");
        }
        LocalDateTime now = LocalDateTime.now();
        contactMapper.update(null, Wrappers.<SupplierContact>lambdaUpdate()
                .set(SupplierContact::getDelFlag, "2")
                .set(SupplierContact::getUpdatedBy, operator.getOperatorId())
                .set(SupplierContact::getUpdatedAt, now)
                .eq(SupplierContact::getSupplierId, supplierId));
        bankAccountMapper.update(null, Wrappers.<SupplierBankAccount>lambdaUpdate()
                .set(SupplierBankAccount::getDelFlag, "2")
                .set(SupplierBankAccount::getUpdatedBy, operator.getOperatorId())
                .set(SupplierBankAccount::getUpdatedAt, now)
                .eq(SupplierBankAccount::getSupplierId, supplierId));
        int rows = supplierMapper.update(null, Wrappers.<Supplier>lambdaUpdate()
                .set(Supplier::getDelFlag, "2")
                .set(Supplier::getUpdatedBy, operator.getOperatorId())
                .set(Supplier::getUpdatedAt, now)
                .eq(Supplier::getId, supplierId)
                .eq(Supplier::getStatus, current.getStatus()));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(BIZ, supplierId, StatusLog.DIM_BUSINESS,
                current.getStatus(), SupplierConstants.STATUS_DELETED,
                SupplierConstants.ACTION_DELETE, operator, null);
        idempotencyGuard.record(BIZ, key, fingerprint, supplierId, operator.getOperatorId());
    }

    private void applyFields(Supplier target, SupplierUpsertRequest request) {
        target.setSupplierName(ValueFormats.requireText(request.getSupplierName(), "供应商名称", 200));
        target.setShortName(ValueFormats.trimToNull(request.getShortName(), 100, "供应商简称"));
        target.setSupplierType(ValueFormats.trimToNull(request.getSupplierType(), 30, "供应商类型"));
        target.setSupplierLevel(ValueFormats.trimToNull(request.getSupplierLevel(), 20, "供应商等级"));
        target.setCreditCode(ValueFormats.trimToNull(request.getCreditCode(), 18, "统一社会信用代码"));
        String companyStatus = ValueFormats.trimToNull(request.getCompanyStatus(), 30, "企业登记状态");
        target.setCompanyStatus(companyStatus == null ? SupplierConstants.DEFAULT_COMPANY_STATUS : companyStatus);
        target.setEstablishedDate(request.getEstablishedDate());
        validateRegisteredCapital(request.getRegisteredCapital());
        target.setRegisteredCapital(request.getRegisteredCapital());
        target.setRegisteredCapitalCurrency(normalizeCurrency(request.getRegisteredCapitalCurrency(),
                "注册资本币种"));
        target.setRegAddress(ValueFormats.trimToNull(request.getRegAddress(), 500, "注册地址"));
        target.setOfficeAddress(ValueFormats.trimToNull(request.getOfficeAddress(), 500, "办公地址"));
        target.setWebsite(ValueFormats.trimToNull(request.getWebsite(), 255, "官方网站"));
        target.setZipCode(ValueFormats.trimToNull(request.getZipCode(), 12, "邮政编码"));
        target.setCountryCode(normalizeCountryCode(request.getCountryCode()));
        target.setTaxpayerId(ValueFormats.trimToNull(request.getTaxpayerId(), 30, "纳税人识别号"));
        target.setTaxpayerType(ValueFormats.trimToNull(request.getTaxpayerType(), 30, "纳税人类型"));
        target.setSettlementCurrency(normalizeCurrency(request.getSettlementCurrency(), "结算币种"));
        target.setPaymentTerms(ValueFormats.trimToNull(request.getPaymentTerms(), 100, "付款条件"));
        target.setFreightPay(ValueFormats.trimToNull(request.getFreightPay(), 10, "运费支付方式"));
        target.setTransportMode(ValueFormats.trimToNull(request.getTransportMode(), 10, "运输方式"));
        target.setTradeTerms(ValueFormats.trimToNull(request.getTradeTerms(), 20, "贸易条款"));
        target.setMaterialCategories(SupplierJsonSupport.normalizeMaterialCategories(request.getMaterialCategories()));
        target.setCoreProductsDesc(ValueFormats.trimToNull(request.getCoreProductsDesc(), 2000, "主要产品/服务描述"));
        Integer leadTime = request.getDeliveryLeadTime();
        if (leadTime != null && leadTime < 0) {
            throw new ServiceException("交货周期（天）不能为负数");
        }
        target.setDeliveryLeadTime(leadTime);
        target.setRemark(ValueFormats.trimToNull(request.getRemark(), 1000, "备注"));
    }

    private static void validateRegisteredCapital(BigDecimal value) {
        if (value == null) {
            return;
        }
        ValueFormats.requireNotNegative(value, "注册资本");
        if (value.stripTrailingZeros().scale() > 2) {
            throw new ServiceException("注册资本最多保留 2 位小数");
        }
        if (value.compareTo(MAX_REGISTERED_CAPITAL) > 0) {
            throw new ServiceException("注册资本超出允许范围");
        }
    }

    private String normalizeCurrency(String value, String fieldName) {
        String currency = ValueFormats.requireText(
                StringUtils.hasText(value) ? value : SupplierConstants.DEFAULT_CURRENCY, fieldName, 3).toUpperCase();
        if (referenceMapper.countEnabledCurrency(currency) <= 0) {
            throw new ServiceException(fieldName + "不存在或已停用：" + currency);
        }
        return currency;
    }

    private static String normalizeCountryCode(String value) {
        return ValueFormats.requireText(
                StringUtils.hasText(value) ? value : SupplierConstants.DEFAULT_COUNTRY, "国家/地区", 3).toUpperCase();
    }

    private static String normalizeStatus(String value) {
        String status = ValueFormats.requireText(value, "目标状态", 20).toUpperCase();
        if (!SupplierConstants.STATUSES.contains(status)) {
            throw new ServiceException("不支持的供应商状态：" + status);
        }
        return status;
    }

    private void ensureUnique(String supplierName, String creditCode, Long excludeId) {
        var nameQuery = Wrappers.<Supplier>lambdaQuery().eq(Supplier::getSupplierName, supplierName);
        if (excludeId != null) {
            nameQuery.ne(Supplier::getId, excludeId);
        }
        if (supplierMapper.selectCount(nameQuery) > 0L) {
            throw new ServiceException("供应商名称已存在");
        }
        if (creditCode != null) {
            var creditQuery = Wrappers.<Supplier>lambdaQuery().eq(Supplier::getCreditCode, creditCode);
            if (excludeId != null) {
                creditQuery.ne(Supplier::getId, excludeId);
            }
            if (supplierMapper.selectCount(creditQuery) > 0L) {
                throw new ServiceException("统一社会信用代码已存在");
            }
        }
    }

    private Supplier requireSupplier(Long id) {
        Long supplierId = ValueFormats.requireId(id, "供应商ID");
        Supplier supplier = supplierMapper.selectOne(Wrappers.<Supplier>lambdaQuery()
                .eq(Supplier::getId, supplierId)
                .last("LIMIT 1"));
        if (supplier == null) {
            throw new ServiceException("供应商不存在或已删除");
        }
        return supplier;
    }

    private SupplierVO toVO(Supplier supplier) {
        SupplierVO vo = new SupplierVO();
        vo.setId(ValueFormats.id(supplier.getId()));
        vo.setSupplierCode(supplier.getSupplierCode());
        vo.setSupplierName(supplier.getSupplierName());
        vo.setShortName(supplier.getShortName());
        vo.setSupplierType(supplier.getSupplierType());
        vo.setSupplierLevel(supplier.getSupplierLevel());
        vo.setCreditCode(supplier.getCreditCode());
        vo.setCompanyStatus(supplier.getCompanyStatus());
        vo.setEstablishedDate(supplier.getEstablishedDate() == null ? null : supplier.getEstablishedDate().toString());
        vo.setRegisteredCapital(ValueFormats.decimal(supplier.getRegisteredCapital()));
        vo.setRegisteredCapitalCurrency(supplier.getRegisteredCapitalCurrency());
        vo.setRegAddress(supplier.getRegAddress());
        vo.setOfficeAddress(supplier.getOfficeAddress());
        vo.setWebsite(supplier.getWebsite());
        vo.setZipCode(supplier.getZipCode());
        vo.setCountryCode(supplier.getCountryCode());
        vo.setTaxpayerId(supplier.getTaxpayerId());
        vo.setTaxpayerType(supplier.getTaxpayerType());
        vo.setSettlementCurrency(supplier.getSettlementCurrency());
        vo.setPaymentTerms(supplier.getPaymentTerms());
        vo.setFreightPay(supplier.getFreightPay());
        vo.setTransportMode(supplier.getTransportMode());
        vo.setTradeTerms(supplier.getTradeTerms());
        vo.setMaterialCategories(SupplierJsonSupport.parseMaterialCategories(supplier.getMaterialCategories()));
        vo.setCoreProductsDesc(supplier.getCoreProductsDesc());
        vo.setDeliveryLeadTime(supplier.getDeliveryLeadTime());
        vo.setStatus(supplier.getStatus());
        vo.setRemark(supplier.getRemark());
        vo.setCreatedBy(ValueFormats.id(supplier.getCreatedBy()));
        vo.setCreatedAt(ValueFormats.dateTime(supplier.getCreatedAt()));
        vo.setUpdatedBy(ValueFormats.id(supplier.getUpdatedBy()));
        vo.setUpdatedAt(ValueFormats.dateTime(supplier.getUpdatedAt()));
        return vo;
    }

    private String upsertFingerprint(String action, Long id, SupplierUpsertRequest r) {
        return RequestFingerprint.of(Arrays.asList(BIZ, action, str(id),
                trim(r.getSupplierName()), trim(r.getShortName()), trim(r.getSupplierType()),
                trim(r.getSupplierLevel()), trim(r.getCreditCode()), trim(r.getCompanyStatus()),
                str(r.getEstablishedDate()), str(r.getRegisteredCapital()),
                trim(r.getRegisteredCapitalCurrency()), trim(r.getRegAddress()), trim(r.getOfficeAddress()),
                trim(r.getWebsite()), trim(r.getZipCode()), trim(r.getCountryCode()), trim(r.getTaxpayerId()),
                trim(r.getTaxpayerType()), trim(r.getSettlementCurrency()), trim(r.getPaymentTerms()),
                trim(r.getFreightPay()), trim(r.getTransportMode()), trim(r.getTradeTerms()),
                joinList(r.getMaterialCategories()), trim(r.getCoreProductsDesc()),
                str(r.getDeliveryLeadTime()), trim(r.getRemark())));
    }

    private static String joinList(List<String> values) {
        if (values == null || values.isEmpty()) {
            return "";
        }
        StringBuilder builder = new StringBuilder();
        for (int i = 0; i < values.size(); i++) {
            if (i > 0) {
                builder.append('\u0002');
            }
            builder.append(values.get(i) == null ? "" : values.get(i).trim());
        }
        return builder.toString();
    }

    private static String trimReason(String value) {
        String reason = ValueFormats.trimToNull(value, SupplierConstants.STATUS_REASON_MAX_LENGTH, "变更原因");
        return truncate(reason);
    }

    private static String truncate(String value) {
        if (value == null || value.length() <= SupplierConstants.STATUS_REASON_MAX_LENGTH) {
            return value;
        }
        return value.substring(0, SupplierConstants.STATUS_REASON_MAX_LENGTH);
    }

    private static String upperOrNull(String value) {
        return value == null ? null : value.trim().toUpperCase();
    }

    private static String str(Object value) {
        return value == null ? "" : String.valueOf(value);
    }

    private static String trim(String value) {
        return value == null ? "" : value.trim();
    }
}
