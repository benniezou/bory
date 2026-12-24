package com.bory.scm.supplier.master.service.impl;

import static com.bory.scm.supplier.master.constants.ScmSupplierConstants.CONTACT_TYPE_STATUSES;
import static com.bory.scm.supplier.master.constants.ScmSupplierConstants.CONTACT_TYPE_STATUS_ACTIVE;
import static com.bory.scm.supplier.master.constants.ScmSupplierConstants.FLAG_NO;
import static com.bory.scm.supplier.master.constants.ScmSupplierConstants.FLAG_YES;
import static com.bory.scm.supplier.master.constants.ScmSupplierConstants.optionalOneOf;
import static com.bory.scm.supplier.master.constants.ScmSupplierConstants.requireFlag;
import static com.bory.scm.supplier.master.constants.ScmSupplierConstants.trimToNull;
import static com.bory.scm.supplier.master.constants.ScmSupplierConstants.upperOrNull;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.bory.common.constant.HttpStatus;
import com.bory.common.exception.ServiceException;
import com.bory.scm.supplier.master.domain.ScmSupplier;
import com.bory.scm.supplier.master.domain.ScmSupplierContact;
import com.bory.scm.supplier.master.domain.ScmSupplierContactType;
import com.bory.scm.supplier.master.domain.ScmSupplierContactTypeRel;
import com.bory.scm.supplier.master.domain.ScmSupplierContactVersion;
import com.bory.scm.supplier.master.dto.ScmSupplierContactDtos;
import com.bory.scm.supplier.master.mapper.ScmSupplierContactMapper;
import com.bory.scm.supplier.master.mapper.ScmSupplierContactTypeMapper;
import com.bory.scm.supplier.master.mapper.ScmSupplierContactTypeRelMapper;
import com.bory.scm.supplier.master.mapper.ScmSupplierContactVersionMapper;
import com.bory.scm.supplier.master.mapper.ScmSupplierMapper;
import com.bory.scm.supplier.master.service.IScmSupplierContactService;
import com.bory.scm.supplier.master.support.ScmNumberService;
import com.bory.scm.supplier.master.support.ScmSnapshotSupport;
import com.bory.scm.supplier.master.vo.ScmSupplierVOs.ContactRoleVO;
import com.bory.scm.supplier.master.vo.ScmSupplierVOs.ContactTypeVO;
import com.bory.scm.supplier.master.vo.ScmSupplierVOs.ContactVO;

@Service
public class ScmSupplierContactServiceImpl implements IScmSupplierContactService
{
    private static final int SNAPSHOT_SCHEMA_VERSION = 1;
    private static final DateTimeFormatter SNAPSHOT_TIME_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final ScmSupplierMapper supplierMapper;
    private final ScmSupplierContactMapper contactMapper;
    private final ScmSupplierContactVersionMapper contactVersionMapper;
    private final ScmSupplierContactTypeMapper contactTypeMapper;
    private final ScmSupplierContactTypeRelMapper contactTypeRelMapper;
    private final ScmNumberService numberService;

    public ScmSupplierContactServiceImpl(ScmSupplierMapper supplierMapper,
            ScmSupplierContactMapper contactMapper,
            ScmSupplierContactVersionMapper contactVersionMapper,
            ScmSupplierContactTypeMapper contactTypeMapper,
            ScmSupplierContactTypeRelMapper contactTypeRelMapper,
            ScmNumberService numberService)
    {
        this.supplierMapper = supplierMapper;
        this.contactMapper = contactMapper;
        this.contactVersionMapper = contactVersionMapper;
        this.contactTypeMapper = contactTypeMapper;
        this.contactTypeRelMapper = contactTypeRelMapper;
        this.numberService = numberService;
    }

    @Override
    public List<ContactVO> listBySupplier(Long supplierId, boolean unmask)
    {
        if (supplierId == null)
        {
            throw new ServiceException("供应商ID不能为空");
        }
        requireSupplierExists(supplierId);
        List<ScmSupplierContact> contacts = contactMapper.selectList(new LambdaQueryWrapper<ScmSupplierContact>()
                .eq(ScmSupplierContact::getSupplierId, supplierId)
                .orderByDesc(ScmSupplierContact::getIsActive)
                .orderByAsc(ScmSupplierContact::getCreatedAt)
                .orderByAsc(ScmSupplierContact::getId));
        if (contacts == null || contacts.isEmpty())
        {
            return List.of();
        }
        List<Long> contactIds = contacts.stream().map(ScmSupplierContact::getId).toList();
        List<ScmSupplierContactTypeRel> relations = contactTypeRelMapper.selectList(
                new LambdaQueryWrapper<ScmSupplierContactTypeRel>()
                        .in(ScmSupplierContactTypeRel::getContactId, contactIds)
                        .eq(ScmSupplierContactTypeRel::getIsCurrent, FLAG_YES)
                        .orderByDesc(ScmSupplierContactTypeRel::getIsPrimary)
                        .orderByAsc(ScmSupplierContactTypeRel::getContactTypeId));
        Map<Long, ScmSupplierContactType> typeMap = loadTypes(relations == null ? List.of()
                : relations.stream().map(ScmSupplierContactTypeRel::getContactTypeId).toList());
        Map<Long, List<ScmSupplierContactTypeRel>> relsByContact = relations == null ? Map.of()
                : relations.stream().collect(Collectors.groupingBy(ScmSupplierContactTypeRel::getContactId));
        return contacts.stream()
                .map(contact -> ContactVO.from(contact,
                        toRoleVOs(relsByContact.getOrDefault(contact.getId(), List.of()), typeMap), unmask))
                .toList();
    }

    @Override
    public ContactVO detail(Long contactId, boolean unmask)
    {
        ScmSupplierContact contact = requireContact(contactId);
        return ContactVO.from(contact, loadCurrentRoleVOs(contact.getId()), unmask);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ContactVO create(ScmSupplierContactDtos.SaveRequest request, Long operatorId)
    {
        requireOperator(operatorId);
        if (request == null || request.supplierId() == null)
        {
            throw new ServiceException("供应商ID不能为空");
        }
        ScmSupplier supplier = supplierMapper.selectByIdForUpdate(request.supplierId());
        if (supplier == null)
        {
            throw new ServiceException("供应商不存在或已清理", HttpStatus.NOT_FOUND);
        }
        int active = requireFlag(request.isActive(), "联系人有效状态", FLAG_YES);
        if (active == FLAG_NO && request.roles() != null && !request.roles().isEmpty())
        {
            throw new ServiceException("失效联系人不能设置职责");
        }
        List<RolePlan> plans = active == FLAG_YES && request.roles() != null
                ? prepareRolePlans(request.roles()) : List.of();
        LocalDateTime now = LocalDateTime.now();
        ScmSupplierContact contact = new ScmSupplierContact();
        contact.setId(IdWorker.getId());
        contact.setSupplierId(supplier.getId());
        contact.setContactCode(numberService.next("SCM_CONTACT", contact.getId()));
        applyContactFields(contact, request);
        contact.setIsActive(active);
        contact.setEffectiveAt(now);
        contact.setExpireAt(active == FLAG_YES ? null : now);
        contact.setCreatedAt(now);
        contact.setUpdatedAt(now);
        List<ContactRoleVO> roleVOs = List.of();
        try
        {
            contactMapper.insert(contact);
            if (!plans.isEmpty())
            {
                roleVOs = applyContactRoles(supplier.getId(), contact.getId(), plans, now);
            }
        }
        catch (DuplicateKeyException e)
        {
            throw new ServiceException("联系人编码或职责关系冲突，请刷新后重试", HttpStatus.CONFLICT);
        }
        String changeReason = trimToNull(request.changeReason());
        recordContactVersion(contact, roleVOs, changeReason == null ? "新增联系人" : changeReason, now);
        return ContactVO.from(contact, roleVOs, false);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ContactVO update(Long contactId, ScmSupplierContactDtos.SaveRequest request, Long operatorId)
    {
        requireOperator(operatorId);
        if (contactId == null)
        {
            throw new ServiceException("联系人ID不能为空");
        }
        if (request == null)
        {
            throw new ServiceException("联系人信息不能为空");
        }
        ScmSupplierContact snapshot = contactMapper.selectById(contactId);
        if (snapshot == null)
        {
            throw new ServiceException("联系人不存在", HttpStatus.NOT_FOUND);
        }
        if (request.supplierId() != null && !request.supplierId().equals(snapshot.getSupplierId()))
        {
            throw new ServiceException("联系人归属于其他供应商");
        }
        ScmSupplier supplier = supplierMapper.selectByIdForUpdate(snapshot.getSupplierId());
        if (supplier == null)
        {
            throw new ServiceException("供应商不存在或已清理", HttpStatus.NOT_FOUND);
        }
        ScmSupplierContact contact = contactMapper.selectByIdForUpdate(contactId);
        if (contact == null)
        {
            throw new ServiceException("联系人不存在", HttpStatus.NOT_FOUND);
        }
        int currentActive = contact.getIsActive() == null ? FLAG_NO : contact.getIsActive();
        int newActive = request.isActive() == null ? currentActive
                : requireFlag(request.isActive(), "联系人有效状态", FLAG_NO);
        if (newActive == FLAG_NO && request.roles() != null && !request.roles().isEmpty())
        {
            throw new ServiceException("失效联系人不能设置职责");
        }
        List<RolePlan> plans = newActive == FLAG_YES && request.roles() != null
                ? prepareRolePlans(request.roles()) : null;
        LocalDateTime now = LocalDateTime.now();
        applyContactFields(contact, request);
        contact.setIsActive(newActive);
        if (newActive == FLAG_NO)
        {
            if (contact.getExpireAt() == null)
            {
                contact.setExpireAt(now);
            }
        }
        else
        {
            if (currentActive == FLAG_NO)
            {
                contact.setEffectiveAt(now);
            }
            if (contact.getEffectiveAt() == null)
            {
                contact.setEffectiveAt(now);
            }
            contact.setExpireAt(null);
        }
        contact.setUpdatedAt(now);
        List<ContactRoleVO> roleVOs;
        try
        {
            int rows = contactMapper.updateById(contact);
            if (rows <= 0)
            {
                throw new ServiceException("联系人已被他人修改或删除，请刷新后重试", HttpStatus.CONFLICT);
            }
            if (newActive == FLAG_NO)
            {
                contactTypeRelMapper.expireCurrentByContact(contact.getId(), now);
                roleVOs = List.of();
            }
            else if (plans != null)
            {
                contactTypeRelMapper.expireCurrentByContact(contact.getId(), now);
                roleVOs = applyContactRoles(supplier.getId(), contact.getId(), plans, now);
            }
            else if (currentActive == FLAG_YES)
            {
                roleVOs = loadCurrentRoleVOs(contact.getId());
            }
            else
            {
                roleVOs = List.of();
            }
        }
        catch (DuplicateKeyException e)
        {
            throw new ServiceException("联系人职责关系冲突，请刷新后重试", HttpStatus.CONFLICT);
        }
        String changeReason = trimToNull(request.changeReason());
        recordContactVersion(contact, roleVOs, changeReason == null ? "修改联系人" : changeReason, now);
        return ContactVO.from(contact, roleVOs, false);
    }

    @Override
    public List<ContactTypeVO> listContactTypes(String status)
    {
        String st = optionalOneOf(upperOrNull(status), CONTACT_TYPE_STATUSES, "联系人职责状态");
        List<ScmSupplierContactType> rows = contactTypeMapper.selectList(
                new LambdaQueryWrapper<ScmSupplierContactType>()
                        .eq(st != null, ScmSupplierContactType::getStatus, st)
                        .orderByAsc(ScmSupplierContactType::getSortOrder)
                        .orderByAsc(ScmSupplierContactType::getId));
        return rows.stream().map(ContactTypeVO::from).toList();
    }

    private ScmSupplier requireSupplierExists(Long supplierId)
    {
        ScmSupplier supplier = supplierMapper.selectById(supplierId);
        if (supplier == null)
        {
            throw new ServiceException("供应商不存在或已清理", HttpStatus.NOT_FOUND);
        }
        return supplier;
    }

    private ScmSupplierContact requireContact(Long contactId)
    {
        if (contactId == null)
        {
            throw new ServiceException("联系人ID不能为空");
        }
        ScmSupplierContact contact = contactMapper.selectById(contactId);
        if (contact == null)
        {
            throw new ServiceException("联系人不存在", HttpStatus.NOT_FOUND);
        }
        return contact;
    }

    private void applyContactFields(ScmSupplierContact target, ScmSupplierContactDtos.SaveRequest request)
    {
        String name = trimToNull(request.contactName());
        if (name == null)
        {
            throw new ServiceException("联系人姓名不能为空");
        }
        target.setContactName(name);
        target.setContactNameEn(trimToNull(request.contactNameEn()));
        target.setGenderCode(upperOrNull(request.genderCode()));
        target.setMobile(trimToNull(request.mobile()));
        target.setTelephone(trimToNull(request.telephone()));
        target.setEmail(trimToNull(request.email()));
        target.setPositionName(trimToNull(request.positionName()));
        target.setDepartmentName(trimToNull(request.departmentName()));
        target.setPreferredLanguage(trimToNull(request.preferredLanguage()));
        target.setRemark(trimToNull(request.remark()));
    }

    private List<RolePlan> prepareRolePlans(List<ScmSupplierContactDtos.ContactRoleSelection> selections)
    {
        if (selections == null || selections.isEmpty())
        {
            return List.of();
        }
        Set<Long> seen = new HashSet<>();
        List<Long> typeIds = new ArrayList<>();
        for (ScmSupplierContactDtos.ContactRoleSelection selection : selections)
        {
            if (selection == null || selection.contactTypeId() == null)
            {
                throw new ServiceException("职责ID不能为空");
            }
            if (!seen.add(selection.contactTypeId()))
            {
                throw new ServiceException("同一联系人的职责不能重复");
            }
            typeIds.add(selection.contactTypeId());
        }
        Map<Long, ScmSupplierContactType> typeMap = loadTypes(typeIds);
        List<RolePlan> plans = new ArrayList<>();
        for (ScmSupplierContactDtos.ContactRoleSelection selection : selections)
        {
            ScmSupplierContactType type = typeMap.get(selection.contactTypeId());
            if (type == null)
            {
                throw new ServiceException("联系人职责不存在：" + selection.contactTypeId());
            }
            if (!CONTACT_TYPE_STATUS_ACTIVE.equals(type.getStatus()))
            {
                throw new ServiceException("联系人职责已停用：" + type.getTypeName());
            }
            int primary = requireFlag(selection.isPrimary(), "主要联系人标记", FLAG_NO);
            plans.add(new RolePlan(type, primary));
        }
        return plans;
    }

    private List<ContactRoleVO> applyContactRoles(Long supplierId, Long contactId, List<RolePlan> plans,
            LocalDateTime now)
    {
        List<ContactRoleVO> result = new ArrayList<>();
        for (RolePlan plan : plans)
        {
            if (plan.isPrimary == FLAG_YES)
            {
                ScmSupplierContactTypeRel conflict = contactTypeRelMapper.selectConflictingPrimaryForUpdate(
                        supplierId, plan.type.getId(), contactId);
                if (conflict != null)
                {
                    contactTypeRelMapper.expireById(conflict.getId(), now);
                    ScmSupplierContactTypeRel demoted = new ScmSupplierContactTypeRel();
                    demoted.setId(IdWorker.getId());
                    demoted.setSupplierId(supplierId);
                    demoted.setContactId(conflict.getContactId());
                    demoted.setContactTypeId(plan.type.getId());
                    demoted.setIsPrimary(FLAG_NO);
                    demoted.setIsCurrent(FLAG_YES);
                    demoted.setEffectiveAt(now);
                    demoted.setExpireAt(null);
                    demoted.setCreatedAt(now);
                    contactTypeRelMapper.insert(demoted);
                    ScmSupplierContact conflictContact = contactMapper.selectById(conflict.getContactId());
                    if (conflictContact == null)
                    {
                        throw new ServiceException("联系人数据异常，主要联系人变更失败");
                    }
                    List<ContactRoleVO> conflictRoles = loadCurrentRoleVOs(conflict.getContactId());
                    recordContactVersion(conflictContact, conflictRoles, "主要联系人变更，自动调整为非主要", now);
                }
            }
            ScmSupplierContactTypeRel relation = new ScmSupplierContactTypeRel();
            relation.setId(IdWorker.getId());
            relation.setSupplierId(supplierId);
            relation.setContactId(contactId);
            relation.setContactTypeId(plan.type.getId());
            relation.setIsPrimary(plan.isPrimary);
            relation.setIsCurrent(FLAG_YES);
            relation.setEffectiveAt(now);
            relation.setExpireAt(null);
            relation.setCreatedAt(now);
            contactTypeRelMapper.insert(relation);
            result.add(new ContactRoleVO(relation.getId(), plan.type.getId(), plan.type.getTypeCode(),
                    plan.type.getTypeName(), plan.isPrimary, now));
        }
        return result;
    }

    private List<ContactRoleVO> loadCurrentRoleVOs(Long contactId)
    {
        List<ScmSupplierContactTypeRel> relations = contactTypeRelMapper.selectList(
                new LambdaQueryWrapper<ScmSupplierContactTypeRel>()
                        .eq(ScmSupplierContactTypeRel::getContactId, contactId)
                        .eq(ScmSupplierContactTypeRel::getIsCurrent, FLAG_YES)
                        .orderByDesc(ScmSupplierContactTypeRel::getIsPrimary)
                        .orderByAsc(ScmSupplierContactTypeRel::getContactTypeId));
        if (relations == null || relations.isEmpty())
        {
            return List.of();
        }
        Map<Long, ScmSupplierContactType> typeMap = loadTypes(
                relations.stream().map(ScmSupplierContactTypeRel::getContactTypeId).toList());
        return toRoleVOs(relations, typeMap);
    }

    private List<ContactRoleVO> toRoleVOs(List<ScmSupplierContactTypeRel> relations,
            Map<Long, ScmSupplierContactType> typeMap)
    {
        if (relations == null || relations.isEmpty())
        {
            return List.of();
        }
        return relations.stream().map(relation -> {
            ScmSupplierContactType type = typeMap.get(relation.getContactTypeId());
            return new ContactRoleVO(relation.getId(), relation.getContactTypeId(),
                    type == null ? null : type.getTypeCode(),
                    type == null ? null : type.getTypeName(),
                    relation.getIsPrimary(), relation.getEffectiveAt());
        }).toList();
    }

    private Map<Long, ScmSupplierContactType> loadTypes(Collection<Long> typeIds)
    {
        if (typeIds == null || typeIds.isEmpty())
        {
            return Map.of();
        }
        List<Long> ids = typeIds.stream().filter(Objects::nonNull).distinct().toList();
        if (ids.isEmpty())
        {
            return Map.of();
        }
        List<ScmSupplierContactType> rows = contactTypeMapper.selectBatchIds(ids);
        if (rows == null || rows.isEmpty())
        {
            return Map.of();
        }
        return rows.stream().collect(Collectors.toMap(ScmSupplierContactType::getId, Function.identity()));
    }

    private void recordContactVersion(ScmSupplierContact contact, List<ContactRoleVO> roles, String changeReason,
            LocalDateTime now)
    {
        Map<String, Object> root = new LinkedHashMap<>();
        root.put("snapshotSchemaVersion", SNAPSHOT_SCHEMA_VERSION);
        Map<String, Object> contactMap = new LinkedHashMap<>();
        contactMap.put("id", contact.getId());
        contactMap.put("supplierId", contact.getSupplierId());
        contactMap.put("contactCode", contact.getContactCode());
        contactMap.put("contactName", contact.getContactName());
        contactMap.put("contactNameEn", contact.getContactNameEn());
        contactMap.put("genderCode", contact.getGenderCode());
        contactMap.put("mobile", contact.getMobile());
        contactMap.put("telephone", contact.getTelephone());
        contactMap.put("email", contact.getEmail());
        contactMap.put("positionName", contact.getPositionName());
        contactMap.put("departmentName", contact.getDepartmentName());
        contactMap.put("preferredLanguage", contact.getPreferredLanguage());
        contactMap.put("isActive", contact.getIsActive());
        contactMap.put("effectiveAt", formatTime(contact.getEffectiveAt()));
        contactMap.put("expireAt", formatTime(contact.getExpireAt()));
        contactMap.put("remark", contact.getRemark());
        contactMap.put("createdAt", formatTime(contact.getCreatedAt()));
        contactMap.put("updatedAt", formatTime(contact.getUpdatedAt()));
        root.put("contact", contactMap);
        List<Map<String, Object>> roleList = new ArrayList<>();
        if (roles != null)
        {
            for (ContactRoleVO role : roles)
            {
                Map<String, Object> item = new LinkedHashMap<>();
                item.put("contactTypeId", role.contactTypeId());
                item.put("contactTypeCode", role.contactTypeCode());
                item.put("contactTypeName", role.contactTypeName());
                item.put("isPrimary", role.isPrimary());
                item.put("effectiveAt", formatTime(role.effectiveAt()));
                roleList.add(item);
            }
        }
        root.put("roles", roleList);
        ScmSnapshotSupport.Snapshot snapshot = ScmSnapshotSupport.build(root);
        ScmSupplierContactVersion version = new ScmSupplierContactVersion();
        version.setId(IdWorker.getId());
        version.setContactId(contact.getId());
        version.setVersionNo(contactVersionMapper.selectMaxVersionNo(contact.getId()) + 1);
        version.setSnapshotSchemaVersion(SNAPSHOT_SCHEMA_VERSION);
        version.setContactSnapshot(snapshot.json());
        version.setSnapshotDigest(snapshot.digest());
        version.setChangeReason(changeReason);
        version.setEffectiveAt(now);
        version.setCreatedAt(now);
        contactVersionMapper.insert(version);
    }

    private static void requireOperator(Long operatorId)
    {
        if (operatorId == null)
        {
            throw new ServiceException("操作人不能为空");
        }
    }

    private static String formatTime(LocalDateTime time)
    {
        return time == null ? null : time.format(SNAPSHOT_TIME_FORMAT);
    }

    private static final class RolePlan
    {
        private final ScmSupplierContactType type;
        private final int isPrimary;

        private RolePlan(ScmSupplierContactType type, int isPrimary)
        {
            this.type = type;
            this.isPrimary = isPrimary;
        }
    }
}
