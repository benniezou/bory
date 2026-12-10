package com.bory.fms.service.impl;

import java.util.List;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.common.utils.StringUtils;
import com.bory.fms.constant.FmsConstants;
import com.bory.fms.domain.FmTaxCode;
import com.bory.fms.mapper.FmTaxCodeMapper;
import com.bory.fms.service.IFmTaxCodeService;
import com.bory.fms.support.FmsAuditSupport;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class FmTaxCodeServiceImpl implements IFmTaxCodeService
{
    private final FmTaxCodeMapper taxCodeMapper;

    public FmTaxCodeServiceImpl(FmTaxCodeMapper taxCodeMapper)
    {
        this.taxCodeMapper = taxCodeMapper;
    }

    @Override
    public List<FmTaxCode> selectEnabledList()
    {
        return taxCodeMapper.selectList(new LambdaQueryWrapper<FmTaxCode>()
                .eq(FmTaxCode::getEnabled, 1)
                .orderByAsc(FmTaxCode::getTaxCode));
    }

    @Override
    public IPage<FmTaxCode> selectPage(Page<FmTaxCode> page, FmTaxCode query)
    {
        LambdaQueryWrapper<FmTaxCode> wrapper = new LambdaQueryWrapper<FmTaxCode>()
                .like(StringUtils.isNotEmpty(query.getTaxCode()), FmTaxCode::getTaxCode, query.getTaxCode())
                .like(StringUtils.isNotEmpty(query.getTaxName()), FmTaxCode::getTaxName, query.getTaxName())
                .eq(StringUtils.isNotEmpty(query.getTaxCategory()), FmTaxCode::getTaxCategory, query.getTaxCategory())
                .eq(query.getEnabled() != null, FmTaxCode::getEnabled, query.getEnabled())
                .orderByAsc(FmTaxCode::getTaxCode)
                .orderByAsc(FmTaxCode::getEffectiveDate);
        return taxCodeMapper.selectPage(page, wrapper);
    }

    @Override
    public FmTaxCode selectById(Long id)
    {
        FmTaxCode taxCode = taxCodeMapper.selectById(id);
        if (taxCode == null)
        {
            throw new ServiceException("税码不存在或已被删除");
        }
        return taxCode;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(FmTaxCode taxCode)
    {
        validate(taxCode, null);
        taxCode.setId(null);
        taxCode.setIsDeleted(0);
        FmsAuditSupport.stampCreate(taxCode);
        taxCodeMapper.insert(taxCode);
        return taxCode.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(FmTaxCode taxCode)
    {
        if (taxCode == null || taxCode.getId() == null)
        {
            throw new ServiceException("税码主键不能为空");
        }
        OptimisticLockUtils.requireVersion(taxCode.getVersion(), "税码");
        selectById(taxCode.getId());
        validate(taxCode, taxCode.getId());
        FmsAuditSupport.stampUpdate(taxCode);
        OptimisticLockUtils.checkUpdated(taxCodeMapper.updateById(taxCode), "税码");
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id)
    {
        if (selectById(id) == null)
        {
            return;
        }
        taxCodeMapper.deleteById(id);
    }

    private void validate(FmTaxCode taxCode, Long excludeId)
    {
        if (StringUtils.isEmpty(taxCode.getTaxCode()))
        {
            throw new ServiceException("税码不能为空");
        }
        if (StringUtils.isEmpty(taxCode.getTaxName()))
        {
            throw new ServiceException("税种名称不能为空");
        }
        if (!FmsConstants.TAX_CATEGORIES.contains(taxCode.getTaxCategory()))
        {
            throw new ServiceException("税种分类只能是 INPUT（进项）或 OUTPUT（销项）");
        }
        if (taxCode.getTaxRate() == null || taxCode.getTaxRate().signum() < 0
                || taxCode.getTaxRate().compareTo(java.math.BigDecimal.ONE) > 0)
        {
            throw new ServiceException("税率必须在 0 到 1 之间（如 13% 填 0.13）");
        }
        if (taxCode.getEffectiveDate() == null)
        {
            throw new ServiceException("生效日期不能为空");
        }
        if (taxCode.getExpiryDate() != null && taxCode.getExpiryDate().isBefore(taxCode.getEffectiveDate()))
        {
            throw new ServiceException("失效日期不能早于生效日期");
        }
        Long duplicated = taxCodeMapper.selectCount(new LambdaQueryWrapper<FmTaxCode>()
                .eq(FmTaxCode::getTaxCode, taxCode.getTaxCode().trim())
                .eq(FmTaxCode::getEffectiveDate, taxCode.getEffectiveDate())
                .ne(excludeId != null, FmTaxCode::getId, excludeId));
        if (duplicated != null && duplicated > 0)
        {
            throw new ServiceException(String.format("税码【%s】在生效日期 %s 已存在",
                    taxCode.getTaxCode(), taxCode.getEffectiveDate()));
        }
        taxCode.setTaxCode(taxCode.getTaxCode().trim());
    }
}
