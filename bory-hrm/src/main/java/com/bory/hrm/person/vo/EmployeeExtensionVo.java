package com.bory.hrm.person.vo;

import java.time.LocalDate;

import com.bory.hrm.person.domain.EmployeeExtension;

import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * 员工扩展资料出参 VO（脱敏）。
 * <p>
 * 绝不包含 idNoEncrypted / idNoHmac / bankAccountEncrypted 原文：
 * 证件仅回显 idNoMasked，银行账号仅回显 bankAccountMasked。
 * </p>
 *
 * @author bory
 * @date 2026-12-21
 */
public class EmployeeExtensionVo
{
    @JsonSerialize(using = ToStringSerializer.class)
    private Long employeeId;

    private String idType;

    private String idNoMasked;

    private LocalDate idExpireDate;

    private String nationality;

    private String maritalStatus;

    private LocalDate lunarBirthDate;

    private String ethnicity;

    private String politicalStatus;

    private String nativePlace;

    private String householdType;

    private String householdAddress;

    private String postalCode;

    private String residencePostalCode;

    private String address;

    private String officePhone;

    private String homePhone;

    private LocalDate enterDate;

    private LocalDate residenceExpireDate;

    private String healthStatus;

    private String diseaseHistory;

    private String personalityTraits;

    private String characterTest;

    private String interest;

    private String hobbies;

    private String educationLevel;

    private String graduateSchool;

    private String major;

    private String emergencyContact;

    private String emergencyPhone;

    private String bankName;

    private String bankAccountMasked;

    private String remark;

    public static EmployeeExtensionVo from(EmployeeExtension ext)
    {
        if (ext == null)
        {
            return null;
        }
        EmployeeExtensionVo vo = new EmployeeExtensionVo();
        vo.setEmployeeId(ext.getEmployeeId());
        vo.setIdType(ext.getIdType());
        vo.setIdNoMasked(maskIdNo(ext.getIdNoEncrypted()));
        vo.setIdExpireDate(ext.getIdExpireDate());
        vo.setNationality(ext.getNationality());
        vo.setMaritalStatus(ext.getMaritalStatus());
        vo.setLunarBirthDate(ext.getLunarBirthDate());
        vo.setEthnicity(ext.getEthnicity());
        vo.setPoliticalStatus(ext.getPoliticalStatus());
        vo.setNativePlace(ext.getNativePlace());
        vo.setHouseholdType(ext.getHouseholdType());
        vo.setHouseholdAddress(ext.getHouseholdAddress());
        vo.setPostalCode(ext.getPostalCode());
        vo.setResidencePostalCode(ext.getResidencePostalCode());
        vo.setAddress(ext.getAddress());
        vo.setOfficePhone(ext.getOfficePhone());
        vo.setHomePhone(ext.getHomePhone());
        vo.setEnterDate(ext.getEnterDate());
        vo.setResidenceExpireDate(ext.getResidenceExpireDate());
        vo.setHealthStatus(ext.getHealthStatus());
        vo.setDiseaseHistory(ext.getDiseaseHistory());
        vo.setPersonalityTraits(ext.getPersonalityTraits());
        vo.setCharacterTest(ext.getCharacterTest());
        vo.setInterest(ext.getInterest());
        vo.setHobbies(ext.getHobbies());
        vo.setEducationLevel(ext.getEducationLevel());
        vo.setGraduateSchool(ext.getGraduateSchool());
        vo.setMajor(ext.getMajor());
        vo.setEmergencyContact(ext.getEmergencyContact());
        vo.setEmergencyPhone(ext.getEmergencyPhone());
        vo.setBankName(ext.getBankName());
        vo.setBankAccountMasked(maskBankAccount(ext.getBankAccountEncrypted()));
        vo.setRemark(ext.getRemark());
        return vo;
    }

    /**
     * 证件号掩码（Ruling Q）：
     * null/空白 → null；长度≥7 → 前 4 + * ×(len−6) + 后 2；
     * 2≤len≤6 → 首 1 + * ×(len−2) + 尾 1；len&lt;2 → * ×len。
     */
    public static String maskIdNo(String idNo)
    {
        if (idNo == null || idNo.isBlank())
        {
            return null;
        }
        int len = idNo.length();
        if (len >= 7)
        {
            return idNo.substring(0, 4) + "*".repeat(len - 6) + idNo.substring(len - 2);
        }
        if (len >= 2)
        {
            return idNo.substring(0, 1) + "*".repeat(len - 2) + idNo.substring(len - 1);
        }
        return "*".repeat(len);
    }

    /** 银行账号掩码：空 → null；长度≤4 → ****；否则 **** + 末四位。 */
    public static String maskBankAccount(String bankAccount)
    {
        if (bankAccount == null || bankAccount.isBlank())
        {
            return null;
        }
        if (bankAccount.length() <= 4)
        {
            return "****";
        }
        return "****" + bankAccount.substring(bankAccount.length() - 4);
    }

    public Long getEmployeeId()
    {
        return employeeId;
    }

    public void setEmployeeId(Long employeeId)
    {
        this.employeeId = employeeId;
    }

    public String getIdType()
    {
        return idType;
    }

    public void setIdType(String idType)
    {
        this.idType = idType;
    }

    public String getIdNoMasked()
    {
        return idNoMasked;
    }

    public void setIdNoMasked(String idNoMasked)
    {
        this.idNoMasked = idNoMasked;
    }

    public LocalDate getIdExpireDate()
    {
        return idExpireDate;
    }

    public void setIdExpireDate(LocalDate idExpireDate)
    {
        this.idExpireDate = idExpireDate;
    }

    public String getNationality()
    {
        return nationality;
    }

    public void setNationality(String nationality)
    {
        this.nationality = nationality;
    }

    public String getMaritalStatus()
    {
        return maritalStatus;
    }

    public void setMaritalStatus(String maritalStatus)
    {
        this.maritalStatus = maritalStatus;
    }

    public LocalDate getLunarBirthDate()
    {
        return lunarBirthDate;
    }

    public void setLunarBirthDate(LocalDate lunarBirthDate)
    {
        this.lunarBirthDate = lunarBirthDate;
    }

    public String getEthnicity()
    {
        return ethnicity;
    }

    public void setEthnicity(String ethnicity)
    {
        this.ethnicity = ethnicity;
    }

    public String getPoliticalStatus()
    {
        return politicalStatus;
    }

    public void setPoliticalStatus(String politicalStatus)
    {
        this.politicalStatus = politicalStatus;
    }

    public String getNativePlace()
    {
        return nativePlace;
    }

    public void setNativePlace(String nativePlace)
    {
        this.nativePlace = nativePlace;
    }

    public String getHouseholdType()
    {
        return householdType;
    }

    public void setHouseholdType(String householdType)
    {
        this.householdType = householdType;
    }

    public String getHouseholdAddress()
    {
        return householdAddress;
    }

    public void setHouseholdAddress(String householdAddress)
    {
        this.householdAddress = householdAddress;
    }

    public String getPostalCode()
    {
        return postalCode;
    }

    public void setPostalCode(String postalCode)
    {
        this.postalCode = postalCode;
    }

    public String getResidencePostalCode()
    {
        return residencePostalCode;
    }

    public void setResidencePostalCode(String residencePostalCode)
    {
        this.residencePostalCode = residencePostalCode;
    }

    public String getAddress()
    {
        return address;
    }

    public void setAddress(String address)
    {
        this.address = address;
    }

    public String getOfficePhone()
    {
        return officePhone;
    }

    public void setOfficePhone(String officePhone)
    {
        this.officePhone = officePhone;
    }

    public String getHomePhone()
    {
        return homePhone;
    }

    public void setHomePhone(String homePhone)
    {
        this.homePhone = homePhone;
    }

    public LocalDate getEnterDate()
    {
        return enterDate;
    }

    public void setEnterDate(LocalDate enterDate)
    {
        this.enterDate = enterDate;
    }

    public LocalDate getResidenceExpireDate()
    {
        return residenceExpireDate;
    }

    public void setResidenceExpireDate(LocalDate residenceExpireDate)
    {
        this.residenceExpireDate = residenceExpireDate;
    }

    public String getHealthStatus()
    {
        return healthStatus;
    }

    public void setHealthStatus(String healthStatus)
    {
        this.healthStatus = healthStatus;
    }

    public String getDiseaseHistory()
    {
        return diseaseHistory;
    }

    public void setDiseaseHistory(String diseaseHistory)
    {
        this.diseaseHistory = diseaseHistory;
    }

    public String getPersonalityTraits()
    {
        return personalityTraits;
    }

    public void setPersonalityTraits(String personalityTraits)
    {
        this.personalityTraits = personalityTraits;
    }

    public String getCharacterTest()
    {
        return characterTest;
    }

    public void setCharacterTest(String characterTest)
    {
        this.characterTest = characterTest;
    }

    public String getInterest()
    {
        return interest;
    }

    public void setInterest(String interest)
    {
        this.interest = interest;
    }

    public String getHobbies()
    {
        return hobbies;
    }

    public void setHobbies(String hobbies)
    {
        this.hobbies = hobbies;
    }

    public String getEducationLevel()
    {
        return educationLevel;
    }

    public void setEducationLevel(String educationLevel)
    {
        this.educationLevel = educationLevel;
    }

    public String getGraduateSchool()
    {
        return graduateSchool;
    }

    public void setGraduateSchool(String graduateSchool)
    {
        this.graduateSchool = graduateSchool;
    }

    public String getMajor()
    {
        return major;
    }

    public void setMajor(String major)
    {
        this.major = major;
    }

    public String getEmergencyContact()
    {
        return emergencyContact;
    }

    public void setEmergencyContact(String emergencyContact)
    {
        this.emergencyContact = emergencyContact;
    }

    public String getEmergencyPhone()
    {
        return emergencyPhone;
    }

    public void setEmergencyPhone(String emergencyPhone)
    {
        this.emergencyPhone = emergencyPhone;
    }

    public String getBankName()
    {
        return bankName;
    }

    public void setBankName(String bankName)
    {
        this.bankName = bankName;
    }

    public String getBankAccountMasked()
    {
        return bankAccountMasked;
    }

    public void setBankAccountMasked(String bankAccountMasked)
    {
        this.bankAccountMasked = bankAccountMasked;
    }

    public String getRemark()
    {
        return remark;
    }

    public void setRemark(String remark)
    {
        this.remark = remark;
    }
}
