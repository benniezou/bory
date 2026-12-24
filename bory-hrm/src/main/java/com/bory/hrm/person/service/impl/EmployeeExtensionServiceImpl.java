package com.bory.hrm.person.service.impl;

import java.util.Date;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.StringUtils;
import com.bory.hrm.person.domain.Employee;
import com.bory.hrm.person.domain.EmployeeExtension;
import com.bory.hrm.person.dto.PersonDtos.EmployeeExtensionSaveDTO;
import com.bory.hrm.person.dto.PersonDtos.EmployeeSaveDTO;
import com.bory.hrm.person.mapper.EmployeeExtensionMapper;
import com.bory.hrm.person.mapper.EmployeeMapper;
import com.bory.hrm.person.service.IEmployeeExtensionService;
import com.bory.hrm.person.vo.EmployeeExtensionVo;
import com.bory.hrm.support.IdHmacSupport;

/**
 * 员工扩展资料服务实现（独立表 hr_employee_extension）。
 * <p>
 * 审计口径（Ruling L）：create_by/update_by 为 BIGINT，显式写数字串操作人并推进 update_time；
 * 证件 HMAC 全局唯一冲突翻译为业务异常；银行账号/证件号回填留空时保留原值。
 * </p>
 *
 * @author bory
 * @date 2026-12-21
 */
@Service
public class EmployeeExtensionServiceImpl implements IEmployeeExtensionService
{
    private static final String DUPLICATE_ID_NO_MESSAGE = "证件号已存在，禁止重复建档";

    private final EmployeeExtensionMapper extensionMapper;

    private final EmployeeMapper employeeMapper;

    private final IdHmacSupport hmacSupport;

    public EmployeeExtensionServiceImpl(EmployeeExtensionMapper extensionMapper,
                                        EmployeeMapper employeeMapper,
                                        IdHmacSupport hmacSupport)
    {
        this.extensionMapper = extensionMapper;
        this.employeeMapper = employeeMapper;
        this.hmacSupport = hmacSupport;
    }

    @Override
    public EmployeeExtension getByEmployeeId(Long employeeId)
    {
        if (employeeId == null)
        {
            return null;
        }
        EmployeeExtension extension = extensionMapper.selectByEmployeeId(employeeId);
        if (extension == null || !hasAnyExtensionValue(extension))
        {
            return null;
        }
        return extension;
    }

    @Override
    public EmployeeExtensionVo getVoByEmployeeId(Long employeeId)
    {
        return EmployeeExtensionVo.from(getByEmployeeId(employeeId));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public EmployeeExtension save(EmployeeExtensionSaveDTO dto, Long operatorId)
    {
        requireOperator(operatorId);
        if (dto == null || dto.getEmployeeId() == null)
        {
            throw new ServiceException("员工ID不能为空");
        }
        Employee employee = employeeMapper.selectById(dto.getEmployeeId());
        if (employee == null)
        {
            throw new ServiceException("员工不存在");
        }
        EmployeeSaveDTO wrapper = new EmployeeSaveDTO();
        wrapper.setId(dto.getEmployeeId());
        wrapper.setExtension(dto);
        return saveForEmployee(dto.getEmployeeId(), wrapper, operatorId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public EmployeeExtension saveForEmployee(Long employeeId, EmployeeSaveDTO dto, Long operatorId)
    {
        String operator = requireOperator(operatorId);
        if (employeeId == null)
        {
            throw new ServiceException("员工ID不能为空");
        }
        EmployeeExtension existing = extensionMapper.selectByEmployeeId(employeeId);
        EmployeeExtensionSaveDTO extDto = dto == null ? null : dto.getExtension();
        String topIdType = dto == null ? null : blankToNull(dto.getIdType());
        String topIdNo = dto == null ? null : trimToNull(dto.getIdNo());
        String topNationality = dto == null ? null : blankToNull(dto.getNationality());

        if (extDto == null)
        {
            // 未携带扩展对象：仅在存在顶层证件/国籍输入时更新，其余保持原值
            if (existing == null && topIdType == null && topIdNo == null && topNationality == null)
            {
                return null;
            }
            if (existing != null && topIdType == null && topIdNo == null && topNationality == null)
            {
                return existing;
            }
            EmployeeExtension target = existing == null ? newExtension(employeeId) : copyOf(existing);
            if (topIdType != null)
            {
                target.setIdType(topIdType);
            }
            if (topNationality != null)
            {
                target.setNationality(topNationality);
            }
            applyIdNo(target, existing, topIdNo);
            return persist(target, existing, operator);
        }

        EmployeeExtension target = existing == null ? newExtension(employeeId) : copyOf(existing);
        target.setIdType(topIdType != null ? topIdType : blankToNull(extDto.getIdType()));
        target.setNationality(topNationality != null ? topNationality : blankToNull(extDto.getNationality()));
        target.setIdExpireDate(extDto.getIdExpireDate());
        target.setMaritalStatus(blankToNull(extDto.getMaritalStatus()));
        target.setLunarBirthDate(extDto.getLunarBirthDate());
        target.setEthnicity(blankToNull(extDto.getEthnicity()));
        target.setPoliticalStatus(blankToNull(extDto.getPoliticalStatus()));
        target.setNativePlace(blankToNull(extDto.getNativePlace()));
        target.setHouseholdType(blankToNull(extDto.getHouseholdType()));
        target.setHouseholdAddress(blankToNull(extDto.getHouseholdAddress()));
        target.setPostalCode(blankToNull(extDto.getPostalCode()));
        target.setResidencePostalCode(blankToNull(extDto.getResidencePostalCode()));
        target.setAddress(blankToNull(extDto.getAddress()));
        target.setOfficePhone(blankToNull(extDto.getOfficePhone()));
        target.setHomePhone(blankToNull(extDto.getHomePhone()));
        target.setEnterDate(extDto.getEnterDate());
        target.setResidenceExpireDate(extDto.getResidenceExpireDate());
        target.setHealthStatus(blankToNull(extDto.getHealthStatus()));
        target.setDiseaseHistory(blankToNull(extDto.getDiseaseHistory()));
        target.setPersonalityTraits(blankToNull(extDto.getPersonalityTraits()));
        target.setCharacterTest(blankToNull(extDto.getCharacterTest()));
        target.setInterest(blankToNull(extDto.getInterest()));
        target.setHobbies(blankToNull(extDto.getHobbies()));
        target.setEducationLevel(blankToNull(extDto.getEducationLevel()));
        target.setGraduateSchool(blankToNull(extDto.getGraduateSchool()));
        target.setMajor(blankToNull(extDto.getMajor()));
        target.setEmergencyContact(blankToNull(extDto.getEmergencyContact()));
        target.setEmergencyPhone(blankToNull(extDto.getEmergencyPhone()));
        target.setBankName(blankToNull(extDto.getBankName()));
        target.setRemark(blankToNull(extDto.getRemark()));
        String idNoCandidate = topIdNo != null ? topIdNo : trimToNull(extDto.getIdNo());
        applyIdNo(target, existing, idNoCandidate);
        String bankAccount = blankToNull(extDto.getBankAccountEncrypted());
        if (bankAccount != null)
        {
            target.setBankAccountEncrypted(bankAccount);
        }
        // 银行账号留空时保留原值（copyOf 已带出原值；新增则为 null）
        if (existing == null && !hasAnyExtensionValue(target))
        {
            return null;
        }
        return persist(target, existing, operator);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteByEmployeeId(Long employeeId, Long operatorId)
    {
        String operator = requireOperator(operatorId);
        if (employeeId == null)
        {
            return;
        }
        extensionMapper.logicalDeleteByEmployeeId(employeeId, operator, new Date());
    }

    private EmployeeExtension persist(EmployeeExtension target, EmployeeExtension existing, String operator)
    {
        Date now = new Date();
        target.setUpdateBy(operator);
        target.setGmtModified(now);
        try
        {
            if (existing == null)
            {
                target.setCreateBy(operator);
                target.setGmtCreate(now);
                target.setDelFlag("0");
                extensionMapper.insertExtension(target);
            }
            else
            {
                int updated = extensionMapper.updateExtension(target);
                if (updated == 0)
                {
                    throw new ServiceException("员工不存在");
                }
            }
        }
        catch (DuplicateKeyException e)
        {
            throw new ServiceException(DUPLICATE_ID_NO_MESSAGE);
        }
        return target;
    }

    private void applyIdNo(EmployeeExtension target, EmployeeExtension existing, String idNoCandidate)
    {
        if (idNoCandidate == null)
        {
            return;
        }
        if (existing == null || !idNoCandidate.equals(existing.getIdNoEncrypted()))
        {
            target.setIdNoEncrypted(idNoCandidate);
            target.setIdNoHmac(hmacSupport.hmacOrNull(idNoCandidate));
        }
    }

    private static EmployeeExtension newExtension(Long employeeId)
    {
        EmployeeExtension extension = new EmployeeExtension();
        extension.setId(IdWorker.getId());
        extension.setEmployeeId(employeeId);
        return extension;
    }

    private static EmployeeExtension copyOf(EmployeeExtension source)
    {
        EmployeeExtension target = new EmployeeExtension();
        target.setId(source.getId());
        target.setEmployeeId(source.getEmployeeId());
        target.setIdType(source.getIdType());
        target.setIdNoEncrypted(source.getIdNoEncrypted());
        target.setIdNoHmac(source.getIdNoHmac());
        target.setIdExpireDate(source.getIdExpireDate());
        target.setNationality(source.getNationality());
        target.setMaritalStatus(source.getMaritalStatus());
        target.setLunarBirthDate(source.getLunarBirthDate());
        target.setEthnicity(source.getEthnicity());
        target.setPoliticalStatus(source.getPoliticalStatus());
        target.setNativePlace(source.getNativePlace());
        target.setHouseholdType(source.getHouseholdType());
        target.setHouseholdAddress(source.getHouseholdAddress());
        target.setPostalCode(source.getPostalCode());
        target.setResidencePostalCode(source.getResidencePostalCode());
        target.setAddress(source.getAddress());
        target.setOfficePhone(source.getOfficePhone());
        target.setHomePhone(source.getHomePhone());
        target.setEnterDate(source.getEnterDate());
        target.setResidenceExpireDate(source.getResidenceExpireDate());
        target.setHealthStatus(source.getHealthStatus());
        target.setDiseaseHistory(source.getDiseaseHistory());
        target.setPersonalityTraits(source.getPersonalityTraits());
        target.setCharacterTest(source.getCharacterTest());
        target.setInterest(source.getInterest());
        target.setHobbies(source.getHobbies());
        target.setEducationLevel(source.getEducationLevel());
        target.setGraduateSchool(source.getGraduateSchool());
        target.setMajor(source.getMajor());
        target.setEmergencyContact(source.getEmergencyContact());
        target.setEmergencyPhone(source.getEmergencyPhone());
        target.setBankAccountEncrypted(source.getBankAccountEncrypted());
        target.setBankName(source.getBankName());
        target.setRemark(source.getRemark());
        target.setCreateBy(source.getCreateBy());
        target.setGmtCreate(source.getGmtCreate());
        target.setUpdateBy(source.getUpdateBy());
        target.setGmtModified(source.getGmtModified());
        target.setDelFlag(source.getDelFlag());
        return target;
    }

    private static boolean hasAnyExtensionValue(EmployeeExtension e)
    {
        return StringUtils.hasText(e.getIdType())
                || StringUtils.hasText(e.getIdNoEncrypted())
                || StringUtils.hasText(e.getIdNoHmac())
                || e.getIdExpireDate() != null
                || StringUtils.hasText(e.getNationality())
                || StringUtils.hasText(e.getMaritalStatus())
                || e.getLunarBirthDate() != null
                || StringUtils.hasText(e.getEthnicity())
                || StringUtils.hasText(e.getPoliticalStatus())
                || StringUtils.hasText(e.getNativePlace())
                || StringUtils.hasText(e.getHouseholdType())
                || StringUtils.hasText(e.getHouseholdAddress())
                || StringUtils.hasText(e.getPostalCode())
                || StringUtils.hasText(e.getResidencePostalCode())
                || StringUtils.hasText(e.getAddress())
                || StringUtils.hasText(e.getOfficePhone())
                || StringUtils.hasText(e.getHomePhone())
                || e.getEnterDate() != null
                || e.getResidenceExpireDate() != null
                || StringUtils.hasText(e.getHealthStatus())
                || StringUtils.hasText(e.getDiseaseHistory())
                || StringUtils.hasText(e.getPersonalityTraits())
                || StringUtils.hasText(e.getCharacterTest())
                || StringUtils.hasText(e.getInterest())
                || StringUtils.hasText(e.getHobbies())
                || StringUtils.hasText(e.getEducationLevel())
                || StringUtils.hasText(e.getGraduateSchool())
                || StringUtils.hasText(e.getMajor())
                || StringUtils.hasText(e.getEmergencyContact())
                || StringUtils.hasText(e.getEmergencyPhone())
                || StringUtils.hasText(e.getBankAccountEncrypted())
                || StringUtils.hasText(e.getBankName())
                || StringUtils.hasText(e.getRemark());
    }

    private static String blankToNull(String value)
    {
        return StringUtils.hasText(value) ? value : null;
    }

    private static String trimToNull(String value)
    {
        return StringUtils.hasText(value) ? value.trim() : null;
    }

    private static String requireOperator(Long operatorId)
    {
        if (operatorId == null)
        {
            throw new ServiceException("操作人不能为空");
        }
        return String.valueOf(operatorId);
    }
}
