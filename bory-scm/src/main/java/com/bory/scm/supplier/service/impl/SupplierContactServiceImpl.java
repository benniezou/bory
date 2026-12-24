package com.bory.scm.supplier.service.impl;

import java.util.List;
import java.util.regex.Pattern;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.common.utils.SecurityUtils;
import com.bory.common.utils.StringUtils;
import com.bory.common.utils.UpdateFieldUtils;
import com.bory.scm.supplier.domain.SupplierContact;
import com.bory.scm.supplier.mapper.SupplierContactMapper;
import com.bory.scm.supplier.mapper.SupplierMapper;
import com.bory.scm.supplier.service.ISupplierContactService;
import com.bory.scm.supplier.support.SupplierMaskUtils;

/**
 * 供应商联系人Service业务层处理
 * <p>
 * 「每个供应商最多一个启用的主要联系人」由两层保证：写入前先把同供应商其他主要联系人
 * 降级（is_primary = 0），并发漏网时由库端 uk_contact_primary（active_primary_supplier_id）拦下，
 * 服务层再把唯一键冲突转成可读的业务提示。停用的联系人不能设为主要联系人。
 * </p>
 *
 * @author bory
 * @date 2026-11-28
 */
@Service
public class SupplierContactServiceImpl implements ISupplierContactService
{
    /** 状态/标记：启用 */
    private static final String STATUS_ENABLED = "0";
    private static final String STATUS_DISABLED = "1";

    /** 是否标记：是 */
    private static final Integer FLAG_YES = 1;

    /** 是否标记：否 */
    private static final Integer FLAG_NO = 0;

    /** 邮箱格式（与 Profile 校验口径一致；部分更新不触发 bean @Valid，服务层兜底） */
    private static final Pattern EMAIL_PATTERN = Pattern.compile("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");

    @Autowired
    private SupplierContactMapper contactMapper;

    @Autowired
    private SupplierMapper supplierMapper;

    @Override
    public List<SupplierContact> selectContactListBySupplierId(Long supplierId, boolean unmask)
    {
        requireSupplierId(supplierId);
        List<SupplierContact> contacts = contactMapper.selectList(new LambdaQueryWrapper<SupplierContact>()
                .eq(SupplierContact::getSupplierId, supplierId)
                .orderByDesc(SupplierContact::getIsPrimary)
                .orderByAsc(SupplierContact::getGmtCreate));
        if (!unmask)
        {
            contacts.forEach(SupplierMaskUtils::maskSensitive);
        }
        return contacts;
    }

    @Override
    public SupplierContact selectContactById(Long id, boolean unmask)
    {
        SupplierContact contact = contactMapper.selectById(id);
        if (contact != null && !unmask)
        {
            SupplierMaskUtils.maskSensitive(contact);
        }
        return contact;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int insertContact(SupplierContact contact)
    {
        requireSupplierId(contact.getSupplierId());
        if (supplierMapper.selectById(contact.getSupplierId()) == null)
        {
            throw new ServiceException("供应商不存在或已删除");
        }
        contact.setId(null);
        contact.setDeleted(null);
        contact.setContactName(StringUtils.trim(contact.getContactName()));
        contact.setContactPosition(StringUtils.trimToNull(contact.getContactPosition()));
        contact.setContactRole(StringUtils.trimToNull(contact.getContactRole()));
        contact.setDepartmentName(StringUtils.trimToNull(contact.getDepartmentName()));
        contact.setRemark(StringUtils.trimToNull(contact.getRemark()));
        contact.setContactStatus(StringUtils.isEmpty(contact.getContactStatus())
                ? STATUS_ENABLED : contact.getContactStatus());
        contact.setIsPrimary(contact.getIsPrimary() == null ? FLAG_NO : contact.getIsPrimary());
        if (FLAG_YES.equals(contact.getIsPrimary()))
        {
            if (!STATUS_ENABLED.equals(contact.getContactStatus()))
            {
                throw new ServiceException("停用的联系人不能设为主要联系人");
            }
            clearPrimary(contact.getSupplierId(), null);
        }
        fillCreateAudit(contact);
        try
        {
            return contactMapper.insert(contact);
        }
        catch (DuplicateKeyException e)
        {
            throw new ServiceException("该供应商已存在启用的主要联系人，请刷新后重试");
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int updateContact(SupplierContact contact)
    {
        if (contact.getId() == null)
        {
            throw new ServiceException("联系人ID不能为空");
        }
        SupplierContact existing = contactMapper.selectById(contact.getId());
        if (existing == null)
        {
            throw new ServiceException("联系人不存在或已删除");
        }
        // 无明文权限的前端把列表/详情里的掩码原样回传时不得覆盖库中真实值：
        // 提交值与现库掩码形态完全一致即视为「未修改」，置空后 updateById 跳过该列
        if (contact.getMobile() != null
                && contact.getMobile().equals(SupplierMaskUtils.maskMobile(existing.getMobile())))
        {
            contact.setMobile(null);
        }
        if (contact.getEmail() != null
                && contact.getEmail().equals(SupplierMaskUtils.maskEmail(existing.getEmail())))
        {
            contact.setEmail(null);
        }
        // 归属供应商不允许通过修改接口变更
        contact.setSupplierId(existing.getSupplierId());
        contact.setDeleted(null);
        // 部分字段更新：显式提交空姓名视为非法，未提交（null）则保持原值
        if (contact.getContactName() != null && StringUtils.isBlank(contact.getContactName()))
        {
            throw new ServiceException("联系人姓名不能为空");
        }
        // email 掩码回传已在上方置空；空白串是清空意图，不拦。显式新值须过长度与格式
        if (contact.getEmail() != null && StringUtils.isNotBlank(contact.getEmail()))
        {
            String email = contact.getEmail().trim();
            if (email.length() > 120)
            {
                throw new ServiceException("邮箱长度不能超过120个字符");
            }
            if (!EMAIL_PATTERN.matcher(email).matches())
            {
                throw new ServiceException("邮箱格式不正确");
            }
        }
        // 空串 = 显式清空：必须在下面 trimToNull 把空串吞成 null 之前记下来（DEF-019）
        boolean clearRemark = UpdateFieldUtils.isClearIntent(contact.getRemark());
        contact.setContactName(StringUtils.trimToNull(contact.getContactName()));
        if (contact.getContactStatus() != null
                && !STATUS_ENABLED.equals(contact.getContactStatus()) && !STATUS_DISABLED.equals(contact.getContactStatus()))
        {
            throw new ServiceException("联系人状态只能是0（启用）或1（停用）");
        }
        contact.setContactPosition(StringUtils.trimToNull(contact.getContactPosition()));
        contact.setContactRole(StringUtils.trimToNull(contact.getContactRole()));
        contact.setDepartmentName(StringUtils.trimToNull(contact.getDepartmentName()));
        contact.setRemark(StringUtils.trimToNull(contact.getRemark()));

        // 未提交的字段以库中原值为准，避免「只改主要标记」时误判状态
        String effectiveStatus = contact.getContactStatus() != null
                ? contact.getContactStatus() : existing.getContactStatus();
        Integer effectivePrimary = contact.getIsPrimary() != null
                ? contact.getIsPrimary() : existing.getIsPrimary();
        if (FLAG_YES.equals(effectivePrimary) && !STATUS_ENABLED.equals(effectiveStatus))
        {
            throw new ServiceException("停用的联系人不能设为主要联系人");
        }
        if (FLAG_YES.equals(contact.getIsPrimary()))
        {
            clearPrimary(existing.getSupplierId(), contact.getId());
        }
        fillUpdateAudit(contact);
        try
        {
            int rows = contactMapper.updateById(contact);
            // 版本不一致会更新 0 行。必须先判再补置空，否则表头没写进去、remark 却被清了（DEF-005）
            OptimisticLockUtils.checkUpdated(rows, "供应商联系人");
            if (clearRemark)
            {
                // updateById 跳过 null 字段，清空意图得单独落一条 SET remark = NULL（DEF-019）
                contactMapper.update(null, Wrappers.<SupplierContact>lambdaUpdate()
                        .set(SupplierContact::getRemark, null)
                        .eq(SupplierContact::getId, contact.getId()));
            }
            return rows;
        }
        catch (DuplicateKeyException e)
        {
            throw new ServiceException("该供应商已存在启用的主要联系人，请刷新后重试");
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int deleteContactByIds(Long[] ids)
    {
        if (ids == null || ids.length == 0)
        {
            return 0;
        }
        return contactMapper.deleteByIds(List.of(ids));
    }

    /** 降级该供应商的其他主要联系人；excludeId 用于修改场景排除自己 */
    private void clearPrimary(Long supplierId, Long excludeId)
    {
        SupplierContact update = new SupplierContact();
        update.setIsPrimary(FLAG_NO);
        fillUpdateAudit(update);
        contactMapper.update(update, new LambdaUpdateWrapper<SupplierContact>()
                .eq(SupplierContact::getSupplierId, supplierId)
                .eq(SupplierContact::getIsPrimary, FLAG_YES)
                .ne(excludeId != null, SupplierContact::getId, excludeId));
    }

    private void requireSupplierId(Long supplierId)
    {
        if (supplierId == null)
        {
            throw new ServiceException("供应商ID不能为空");
        }
    }

    private void fillCreateAudit(SupplierContact contact)
    {
        contact.setCreateBy(SecurityUtils.getUserId());
        contact.setCreateName(currentUserName());
        contact.setUpdateBy(SecurityUtils.getUserId());
        contact.setUpdateName(currentUserName());
    }

    private void fillUpdateAudit(SupplierContact contact)
    {
        contact.setUpdateBy(SecurityUtils.getUserId());
        contact.setUpdateName(currentUserName());
    }

    /** 当前登录用户的中文姓名快照（create_name / update_name） */
    private String currentUserName()
    {
        return SecurityUtils.getLoginUser().getUser().getCnName();
    }
}