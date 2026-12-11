package com.bory.supplier.service.impl;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.common.utils.SecurityUtils;
import com.bory.common.utils.StringUtils;
import com.bory.common.utils.UpdateFieldUtils;
import com.bory.supplier.domain.Supplier;
import com.bory.supplier.domain.SupplierBankAccount;
import com.bory.supplier.domain.SupplierContact;
import com.bory.supplier.mapper.SupplierBankAccountMapper;
import com.bory.supplier.mapper.SupplierContactMapper;
import com.bory.supplier.mapper.SupplierMapper;
import com.bory.supplier.service.ISupplierService;
import com.bory.system.service.IBusinessCodeService;
import com.bory.system.service.ISysDeleteLogService;

/**
 * 供应商基本信息Service业务层处理
 * <p>
 * 单表 CRUD 全走 MyBatis-Plus BaseMapper。供应商编码由编码中心按 SUPPLIER 规则发号
 * （取号即占号，保存失败也不回退，见 IBusinessCodeService 约定），前端传入的编码一律忽略；
 * 创建人/更新人的 ID 与姓名快照在写入时由当前登录用户填充，审计时间列由库端维护。
 * 删除是逻辑删除，并在同一事务内级联软删联系人、银行账户。
 * </p>
 *
 * @author bory
 * @date 2026-11-28
 */
@Service
public class SupplierServiceImpl implements ISupplierService
{
    /** 供应商编码规则标识（sys_code_rule.rule_code） */
    private static final String RULE_SUPPLIER = "SUPPLIER";

    /** 状态：启用 */
    private static final String STATUS_ENABLED = "0";

    /** 状态：停用 */
    private static final String STATUS_DISABLED = "1";

    /** 默认币种 */
    private static final String DEFAULT_CURRENCY = "CNY";

    /** 默认国家/地区代码 */
    private static final String DEFAULT_COUNTRY = "ROC";

    /** 企业登记状态默认值（字典 supplier_company_status） */
    private static final String DEFAULT_COMPANY_STATUS = "营业中";

    @Autowired
    private SupplierMapper supplierMapper;

    @Autowired
    private SupplierContactMapper contactMapper;

    @Autowired
    private SupplierBankAccountMapper bankAccountMapper;

    @Autowired
    private IBusinessCodeService businessCodeService;

    @Autowired
    private ISysDeleteLogService deleteLogService;

    @Override
    public Supplier selectSupplierById(Long id)
    {
        return supplierMapper.selectById(id);
    }

    @Override
    public List<Supplier> selectSupplierByIds(Collection<Long> ids)
    {
        if (ids == null || ids.isEmpty())
        {
            return List.of();
        }
        return supplierMapper.selectBatchIds(ids);
    }

    @Override
    public Supplier selectSupplierDetailById(Long id)
    {
        Supplier supplier = supplierMapper.selectById(id);
        if (supplier == null)
        {
            return null;
        }
        supplier.setContacts(contactMapper.selectList(new LambdaQueryWrapper<SupplierContact>()
                .eq(SupplierContact::getSupplierId, id)
                .orderByDesc(SupplierContact::getIsPrimary)
                .orderByAsc(SupplierContact::getGmtCreate)));
        supplier.setBankAccounts(bankAccountMapper.selectList(new LambdaQueryWrapper<SupplierBankAccount>()
                .eq(SupplierBankAccount::getSupplierId, id)
                .orderByDesc(SupplierBankAccount::getIsDefault)
                .orderByAsc(SupplierBankAccount::getGmtCreate)));
        return supplier;
    }

    @Override
    public List<Supplier> selectSupplierList(Supplier supplier)
    {
        return supplierMapper.selectList(supplierWrapper(supplier));
    }

    @Override
    public IPage<Supplier> selectSupplierPage(Page<Supplier> page, Supplier supplier)
    {
        return supplierMapper.selectPage(page, supplierWrapper(supplier));
    }

    @Override
    public List<Supplier> selectSupplierOptions(Supplier supplier)
    {
        Supplier query = supplier == null ? new Supplier() : supplier;
        return supplierMapper.selectList(new LambdaQueryWrapper<Supplier>()
                .select(Supplier::getId, Supplier::getSupplierCode, Supplier::getSupplierName, Supplier::getShortName)
                .like(StringUtils.isNotEmpty(query.getSupplierCode()), Supplier::getSupplierCode, query.getSupplierCode())
                .like(StringUtils.isNotEmpty(query.getSupplierName()), Supplier::getSupplierName, query.getSupplierName())
                .like(StringUtils.isNotEmpty(query.getShortName()), Supplier::getShortName, query.getShortName())
                .eq(Supplier::getStatus, STATUS_ENABLED)
                .orderByAsc(Supplier::getSupplierCode)
                .last("LIMIT 200"));
    }

    /** 条件构造只此一份：分页与不分页必须用同一套条件 */
    private LambdaQueryWrapper<Supplier> supplierWrapper(Supplier supplier)
    {
        Supplier query = supplier == null ? new Supplier() : supplier;
        return new LambdaQueryWrapper<Supplier>()
                .like(StringUtils.isNotEmpty(query.getSupplierCode()), Supplier::getSupplierCode, query.getSupplierCode())
                .like(StringUtils.isNotEmpty(query.getSupplierName()), Supplier::getSupplierName, query.getSupplierName())
                .like(StringUtils.isNotEmpty(query.getShortName()), Supplier::getShortName, query.getShortName())
                .like(StringUtils.isNotEmpty(query.getCreditCode()), Supplier::getCreditCode, query.getCreditCode())
                .eq(StringUtils.isNotEmpty(query.getSupplierType()), Supplier::getSupplierType, query.getSupplierType())
                .eq(StringUtils.isNotEmpty(query.getSupplierLevel()), Supplier::getSupplierLevel, query.getSupplierLevel())
                .eq(StringUtils.isNotEmpty(query.getStatus()), Supplier::getStatus, query.getStatus());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int insertSupplier(Supplier supplier)
    {
        supplier.setId(null);
        supplier.setDeleted(null);
        // 编码只能由编码中心发号，前端传入的值不作数
        supplier.setSupplierCode(null);
        normalizeBaseFields(supplier);
        applyCreateDefaults(supplier);
        checkCreditCodeUnique(supplier.getCreditCode(), null);
        supplier.setSupplierCode(businessCodeService.generate(RULE_SUPPLIER));
        fillCreateAudit(supplier);
        try
        {
            return supplierMapper.insert(supplier);
        }
        catch (DuplicateKeyException e)
        {
            // 唯一索引兜底并发：uk_supplier_code / uk_supplier_credit_code
            throw new ServiceException("供应商编码或统一社会信用代码已存在，请刷新后重试");
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int updateSupplier(Supplier supplier)
    {
        if (supplier.getId() == null)
        {
            throw new ServiceException("供应商ID不能为空");
        }
        Supplier existing = supplierMapper.selectById(supplier.getId());
        if (existing == null)
        {
            throw new ServiceException("供应商不存在或已删除");
        }
        // 部分字段更新：显式提交空全称视为非法，未提交（null）则保持原值
        if (supplier.getSupplierName() != null && StringUtils.isBlank(supplier.getSupplierName()))
        {
            throw new ServiceException("供应商法定全称不能为空");
        }
        // 空串 = 显式清空：必须在 normalizeBaseFields 把空串吞成 null 之前记下来（DEF-019）
        boolean clearRemark = UpdateFieldUtils.isClearIntent(supplier.getRemark());
        normalizeBaseFields(supplier);
        if (supplier.getStatus() != null
                && !STATUS_ENABLED.equals(supplier.getStatus()) && !STATUS_DISABLED.equals(supplier.getStatus()))
        {
            throw new ServiceException("供应商状态只能是0（启用）或1（停用）");
        }
        // 编码永久唯一且不可变更；创建审计字段不允许被回写
        supplier.setSupplierCode(null);
        supplier.setCreateBy(null);
        supplier.setDeleted(null);
        checkCreditCodeUnique(supplier.getCreditCode(), supplier.getId());
        fillUpdateAudit(supplier);
        try
        {
            int rows = supplierMapper.updateById(supplier);
            // 版本不一致会更新 0 行。必须先判再补置空，否则表头没写进去、remark 却被清了（DEF-005）
            OptimisticLockUtils.checkUpdated(rows, "供应商");
            if (clearRemark)
            {
                // updateById 跳过 null 字段，清空意图得单独落一条 SET remark = NULL（DEF-019）
                supplierMapper.update(null, Wrappers.<Supplier>lambdaUpdate()
                        .set(Supplier::getRemark, null)
                        .eq(Supplier::getId, supplier.getId()));
            }
            return rows;
        }
        catch (DuplicateKeyException e)
        {
            throw new ServiceException("统一社会信用代码已被其他供应商使用");
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int deleteSupplierByIds(Long[] ids)
    {
        if (ids == null || ids.length == 0)
        {
            return 0;
        }
        List<Long> idList = List.of(ids);
        for (Supplier supplier : supplierMapper.selectBatchIds(idList))
        {
            Map<String, Object> snapshot = new LinkedHashMap<>();
            snapshot.put("id", supplier.getId());
            snapshot.put("supplierCode", supplier.getSupplierCode());
            snapshot.put("supplierName", supplier.getSupplierName());
            snapshot.put("status", supplier.getStatus());
            deleteLogService.record("ERP", "SUPPLIER", supplier.getId(), supplier.getSupplierCode(),
                    snapshot, null, null);
        }
        // 先级联软删子表，再删主表：外键指向的是物理行，逻辑删除不触发 fk 约束
        contactMapper.delete(new LambdaQueryWrapper<SupplierContact>()
                .in(SupplierContact::getSupplierId, idList));
        bankAccountMapper.delete(new LambdaQueryWrapper<SupplierBankAccount>()
                .in(SupplierBankAccount::getSupplierId, idList));
        return supplierMapper.deleteByIds(idList);
    }

    @Override
    public int changeStatus(Supplier supplier)
    {
        if (supplier.getId() == null)
        {
            throw new ServiceException("供应商ID不能为空");
        }
        if (!STATUS_ENABLED.equals(supplier.getStatus()) && !STATUS_DISABLED.equals(supplier.getStatus()))
        {
            throw new ServiceException("供应商状态只能是0（启用）或1（停用）");
        }
        Supplier update = new Supplier();
        update.setId(supplier.getId());
        update.setStatus(supplier.getStatus());
        fillUpdateAudit(update);
        return supplierMapper.updateById(update);
    }

    /** 去噪与空串归一：单值列留空统一落 null，避免唯一索引把 '' 当成有效值 */
    private void normalizeBaseFields(Supplier supplier)
    {
        supplier.setSupplierName(StringUtils.trimToNull(supplier.getSupplierName()));
        supplier.setShortName(StringUtils.trimToNull(supplier.getShortName()));
        supplier.setCreditCode(StringUtils.trimToNull(supplier.getCreditCode()));
        supplier.setSupplierType(StringUtils.trimToNull(supplier.getSupplierType()));
        supplier.setSupplierLevel(StringUtils.trimToNull(supplier.getSupplierLevel()));
        supplier.setCompanyStatus(StringUtils.trimToNull(supplier.getCompanyStatus()));
        supplier.setRegAddress(StringUtils.trimToNull(supplier.getRegAddress()));
        supplier.setOfficeAddress(StringUtils.trimToNull(supplier.getOfficeAddress()));
        supplier.setWebsite(StringUtils.trimToNull(supplier.getWebsite()));
        supplier.setZipCode(StringUtils.trimToNull(supplier.getZipCode()));
        supplier.setTaxpayerId(StringUtils.trimToNull(supplier.getTaxpayerId()));
        supplier.setTaxpayerType(StringUtils.trimToNull(supplier.getTaxpayerType()));
        supplier.setPaymentTerms(StringUtils.trimToNull(supplier.getPaymentTerms()));
        supplier.setFreightPay(StringUtils.trimToNull(supplier.getFreightPay()));
        supplier.setTransportMode(StringUtils.trimToNull(supplier.getTransportMode()));
        supplier.setTradeTerms(StringUtils.trimToNull(supplier.getTradeTerms()));
        supplier.setRemark(StringUtils.trimToNull(supplier.getRemark()));
    }

    /** 新增时的列默认值：与库端 default 保持一致，前端清空字段时不至于写入空串 */
    private void applyCreateDefaults(Supplier supplier)
    {
        supplier.setStatus(StringUtils.isEmpty(supplier.getStatus()) ? STATUS_ENABLED : supplier.getStatus());
        supplier.setSettlementCurrency(StringUtils.isEmpty(supplier.getSettlementCurrency())
                ? DEFAULT_CURRENCY : supplier.getSettlementCurrency().trim().toUpperCase());
        supplier.setRegisteredCapitalCurrency(StringUtils.isEmpty(supplier.getRegisteredCapitalCurrency())
                ? DEFAULT_CURRENCY : supplier.getRegisteredCapitalCurrency().trim().toUpperCase());
        supplier.setCountryCode(StringUtils.isEmpty(supplier.getCountryCode())
                ? DEFAULT_COUNTRY : supplier.getCountryCode().trim().toUpperCase());
        supplier.setCompanyStatus(StringUtils.isEmpty(supplier.getCompanyStatus())
                ? DEFAULT_COMPANY_STATUS : supplier.getCompanyStatus());
    }

    /**
     * 有效行信用代码唯一：库端 active_credit_code 生成列 + 唯一索引兜底，
     * 这里先查一次是为了把并发之外的重复输入转成可读的业务提示。
     */
    private void checkCreditCodeUnique(String creditCode, Long excludeId)
    {
        if (StringUtils.isEmpty(creditCode))
        {
            return;
        }
        Long count = supplierMapper.selectCount(new LambdaQueryWrapper<Supplier>()
                .eq(Supplier::getCreditCode, creditCode)
                .ne(excludeId != null, Supplier::getId, excludeId));
        if (count != null && count > 0)
        {
            throw new ServiceException(String.format("统一社会信用代码【%s】已被其他供应商使用", creditCode));
        }
    }

    private void fillCreateAudit(Supplier supplier)
    {
        supplier.setCreateBy(SecurityUtils.getUserId());
        supplier.setUpdateBy(SecurityUtils.getUserId());
    }

    private void fillUpdateAudit(Supplier supplier)
    {
        supplier.setUpdateBy(SecurityUtils.getUserId());
    }
}