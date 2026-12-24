package com.bory.hrm.person.domain;

import java.time.LocalDate;

import com.baomidou.mybatisplus.annotation.TableName;
import com.bory.common.core.domain.BaseEntity;

import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * HRM 员工个人扩展资料，对应独立表 hr_employee_extension（无 company_id）。
 * <p>
 * 与员工主档一对一（uk_hr_employee_extension_employee），承载证件、户籍住址、健康病史、
 * 学历、紧急联系人、银行账户等个人资料；id_no_hmac 全局唯一防重。
 * 实体携带证件原文/摘要与银行账号，绝不经 HTTP 出参暴露（出参一律 EmployeeExtensionVo）。
 * </p>
 *
 * @author bory
 * @date 2026-12-21
 */
@TableName("hr_employee_extension")
public class EmployeeExtension extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 主键（Snowflake） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 员工ID（hr_employee.id，唯一） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long employeeId;

    /** 证件类型 */
    private String idType;

    /** 证件号码原文（V1 沿用列名原样存储；绝不入出参 VO） */
    private String idNoEncrypted;

    /** 证件号 HMAC-SHA256 摘要（全局唯一；绝不入出参 VO） */
    private String idNoHmac;

    /** 证件有效期 */
    private LocalDate idExpireDate;

    /** 国籍 */
    private String nationality;

    /** 婚姻状态 */
    private String maritalStatus;

    /** 阴历生日 */
    private LocalDate lunarBirthDate;

    /** 民族 */
    private String ethnicity;

    /** 政治面貌 */
    private String politicalStatus;

    /** 籍贯 */
    private String nativePlace;

    /** 户口性质 */
    private String householdType;

    /** 户籍所在地 */
    private String householdAddress;

    /** 邮政编码 */
    private String postalCode;

    /** 现住址邮编 */
    private String residencePostalCode;

    /** 现住址 */
    private String address;

    /** 办公电话 */
    private String officePhone;

    /** 住宅电话 */
    private String homePhone;

    /** 入境日期 */
    private LocalDate enterDate;

    /** 居留证到期日 */
    private LocalDate residenceExpireDate;

    /** 健康状况（敏感信息） */
    private String healthStatus;

    /** 既往病史（敏感信息） */
    private String diseaseHistory;

    /** 个性特征 */
    private String personalityTraits;

    /** 性格测评记录 */
    private String characterTest;

    /** 兴趣爱好 */
    private String interest;

    /** 兴趣爱好补充 */
    private String hobbies;

    /** 学历 */
    private String educationLevel;

    /** 毕业院校 */
    private String graduateSchool;

    /** 专业 */
    private String major;

    /** 紧急联系人 */
    private String emergencyContact;

    /** 紧急联系电话 */
    private String emergencyPhone;

    /** 银行账号（列名沿用加密升级点，V1 原样存储；绝不入出参 VO） */
    private String bankAccountEncrypted;

    /** 开户行 */
    private String bankName;

    /** 删除标志（0正常 2已删除） */
    private String delFlag;

    public Long getId()
    {
        return id;
    }

    public void setId(Long id)
    {
        this.id = id;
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

    public String getIdNoEncrypted()
    {
        return idNoEncrypted;
    }

    public void setIdNoEncrypted(String idNoEncrypted)
    {
        this.idNoEncrypted = idNoEncrypted;
    }

    public String getIdNoHmac()
    {
        return idNoHmac;
    }

    public void setIdNoHmac(String idNoHmac)
    {
        this.idNoHmac = idNoHmac;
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

    public String getBankAccountEncrypted()
    {
        return bankAccountEncrypted;
    }

    public void setBankAccountEncrypted(String bankAccountEncrypted)
    {
        this.bankAccountEncrypted = bankAccountEncrypted;
    }

    public String getBankName()
    {
        return bankName;
    }

    public void setBankName(String bankName)
    {
        this.bankName = bankName;
    }

    public String getDelFlag()
    {
        return delFlag;
    }

    public void setDelFlag(String delFlag)
    {
        this.delFlag = delFlag;
    }
}
