package com.bory.hrm.person.dto;

import java.time.LocalDate;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * 人员域出入参 DTO（静态内嵌类，与 OrgDtos 惯例一致）。
 * <p>
 * 员工 DTO <b>不携带任何账号字段</b>：工号由服务端按 personCategory 取号，
 * 公司归属来自 CompanyContext，证件号 HMAC 由服务端计算，前端均不可输入。
 * </p>
 *
 * @author bory
 * @date 2026-12-14
 */
public final class PersonDtos
{
    private PersonDtos()
    {
    }

    /** 员工新增/修改入参 */
    public static class EmployeeSaveDTO
    {
        /** 员工ID（修改时必填，新增时忽略） */
        private Long id;

        /** 自然编号（旧系统迁移对账键，可选） */
        @Size(max = 64, message = "自然编号长度不能超过64个字符")
        private String naturalNo;

        /** 姓名（列宽 VARCHAR(100)） */
        @NotBlank(message = "姓名不能为空")
        @Size(max = 100, message = "姓名长度不能超过100个字符")
        private String employeeName;

        /** 英文姓名（列宽 VARCHAR(100)） */
        @Size(max = 100, message = "英文姓名长度不能超过100个字符")
        private String nameEn;

        /** 人员类别：EMPLOYEE正式工/LABOR劳务工/CONTRACT合约工/MOM宝妈（update 时服务端沿用库中原值，禁改） */
        @NotBlank(message = "人员类别不能为空")
        @Pattern(regexp = "EMPLOYEE|LABOR|CONTRACT|MOM", message = "人员类别只能为 EMPLOYEE、LABOR、CONTRACT 或 MOM")
        private String personCategory;

        /** 性别 */
        @Size(max = 20, message = "性别长度不能超过20个字符")
        private String gender;

        /** 生日 */
        private LocalDate birthday;

        /** 手机号 */
        @Size(max = 30, message = "手机号长度不能超过30个字符")
        private String mobile;

        /** 邮箱 */
        @Email(message = "邮箱格式不正确")
        @Size(max = 100, message = "邮箱长度不能超过100个字符")
        private String email;

        /** 证件类型 */
        @Size(max = 20, message = "证件类型长度不能超过20个字符")
        private String idType;

        /** 证件号（服务端计算 HMAC 防重；修改时为空表示不修改证件相关列） */
        @Size(max = 512, message = "证件号长度不能超过512个字符")
        private String idNo;

        /** 国籍 */
        @Size(max = 50, message = "国籍长度不能超过50个字符")
        private String nationality;

        /** 员工照片附件ID（统一文件 sys_file.id；新增/修改时同步绑定/解绑 EMPLOYEE_PHOTO） */
        private Long photoAttachmentId;

        /** 员工状态：ACTIVE/INACTIVE（修改时可选，新增默认 ACTIVE） */
        @Pattern(regexp = "ACTIVE|INACTIVE", message = "员工状态只能为 ACTIVE 或 INACTIVE")
        private String employeeStatus;

        /** 备注 */
        @Size(max = 1000, message = "备注长度不能超过1000个字符")
        private String remark;

        /** 扩展信息（可选；employeeId 由服务端按主档ID注入，前端无需传递） */
        @Valid
        private EmployeeExtensionSaveDTO extension;

        public Long getId()
        {
            return id;
        }

        public void setId(Long id)
        {
            this.id = id;
        }

        public String getNaturalNo()
        {
            return naturalNo;
        }

        public void setNaturalNo(String naturalNo)
        {
            this.naturalNo = naturalNo;
        }

        public String getEmployeeName()
        {
            return employeeName;
        }

        public void setEmployeeName(String employeeName)
        {
            this.employeeName = employeeName;
        }

        public String getNameEn()
        {
            return nameEn;
        }

        public void setNameEn(String nameEn)
        {
            this.nameEn = nameEn;
        }

        public String getPersonCategory()
        {
            return personCategory;
        }

        public void setPersonCategory(String personCategory)
        {
            this.personCategory = personCategory;
        }

        public String getGender()
        {
            return gender;
        }

        public void setGender(String gender)
        {
            this.gender = gender;
        }

        public LocalDate getBirthday()
        {
            return birthday;
        }

        public void setBirthday(LocalDate birthday)
        {
            this.birthday = birthday;
        }

        public String getMobile()
        {
            return mobile;
        }

        public void setMobile(String mobile)
        {
            this.mobile = mobile;
        }

        public String getEmail()
        {
            return email;
        }

        public void setEmail(String email)
        {
            this.email = email;
        }

        public String getIdType()
        {
            return idType;
        }

        public void setIdType(String idType)
        {
            this.idType = idType;
        }

        public String getIdNo()
        {
            return idNo;
        }

        public void setIdNo(String idNo)
        {
            this.idNo = idNo;
        }

        public String getNationality()
        {
            return nationality;
        }

        public void setNationality(String nationality)
        {
            this.nationality = nationality;
        }

        public String getEmployeeStatus()
        {
            return employeeStatus;
        }

        public void setEmployeeStatus(String employeeStatus)
        {
            this.employeeStatus = employeeStatus;
        }

        public Long getPhotoAttachmentId()
        {
            return photoAttachmentId;
        }

        public void setPhotoAttachmentId(Long photoAttachmentId)
        {
            this.photoAttachmentId = photoAttachmentId;
        }

        public String getRemark()
        {
            return remark;
        }

        public void setRemark(String remark)
        {
            this.remark = remark;
        }

        public EmployeeExtensionSaveDTO getExtension()
        {
            return extension;
        }

        public void setExtension(EmployeeExtensionSaveDTO extension)
        {
            this.extension = extension;
        }
    }

    /** 员工扩展信息保存入参（独立表 hr_employee_extension，一对一员工） */
    public static class EmployeeExtensionSaveDTO
    {
        /** 员工ID（独立保存接口必填；员工建档/修改嵌套保存时由服务端注入） */
        private Long employeeId;

        /** 证件类型 */
        @Size(max = 20, message = "证件类型长度不能超过20个字符")
        private String idType;

        /** 证件号（为空表示不修改原证件；服务端计算 HMAC 防重） */
        @Size(max = 512, message = "证件号长度不能超过512个字符")
        private String idNo;

        /** 证件有效期 */
        private LocalDate idExpireDate;

        /** 国籍 */
        @Size(max = 50, message = "国籍长度不能超过50个字符")
        private String nationality;

        /** 婚姻状态 */
        @Size(max = 20, message = "婚姻状态长度不能超过20个字符")
        private String maritalStatus;

        /** 阴历生日 */
        private LocalDate lunarBirthDate;

        /** 民族 */
        @Size(max = 50, message = "民族长度不能超过50个字符")
        private String ethnicity;

        /** 政治面貌 */
        @Size(max = 30, message = "政治面貌长度不能超过30个字符")
        private String politicalStatus;

        /** 籍贯 */
        @Size(max = 200, message = "籍贯长度不能超过200个字符")
        private String nativePlace;

        /** 户口性质 */
        @Size(max = 20, message = "户口性质长度不能超过20个字符")
        private String householdType;

        /** 户籍所在地 */
        @Size(max = 500, message = "户籍所在地长度不能超过500个字符")
        private String householdAddress;

        /** 邮政编码 */
        @Size(max = 20, message = "邮政编码长度不能超过20个字符")
        private String postalCode;

        /** 现住址邮编 */
        @Size(max = 20, message = "现住址邮编长度不能超过20个字符")
        private String residencePostalCode;

        /** 住址 */
        @Size(max = 500, message = "住址长度不能超过500个字符")
        private String address;

        /** 办公电话 */
        @Size(max = 30, message = "办公电话长度不能超过30个字符")
        private String officePhone;

        /** 住宅电话 */
        @Size(max = 30, message = "住宅电话长度不能超过30个字符")
        private String homePhone;

        /** 入境日期 */
        private LocalDate enterDate;

        /** 居留证到期日 */
        private LocalDate residenceExpireDate;

        /** 健康状况（敏感信息） */
        @Size(max = 50, message = "健康状况长度不能超过50个字符")
        private String healthStatus;

        /** 既往病史（敏感信息） */
        @Size(max = 5000, message = "既往病史长度不能超过5000个字符")
        private String diseaseHistory;

        /** 个性特征 */
        @Size(max = 5000, message = "个性特征长度不能超过5000个字符")
        private String personalityTraits;

        /** 性格测评记录 */
        @Size(max = 500, message = "性格测评记录长度不能超过500个字符")
        private String characterTest;

        /** 兴趣爱好 */
        @Size(max = 5000, message = "兴趣爱好长度不能超过5000个字符")
        private String interest;

        /** 兴趣爱好补充 */
        @Size(max = 5000, message = "兴趣爱好补充长度不能超过5000个字符")
        private String hobbies;

        /** 学历 */
        @Size(max = 30, message = "学历长度不能超过30个字符")
        private String educationLevel;

        /** 毕业院校 */
        @Size(max = 200, message = "毕业院校长度不能超过200个字符")
        private String graduateSchool;

        /** 专业 */
        @Size(max = 100, message = "专业长度不能超过100个字符")
        private String major;

        /** 紧急联系人 */
        @Size(max = 100, message = "紧急联系人长度不能超过100个字符")
        private String emergencyContact;

        /** 紧急联系电话 */
        @Size(max = 30, message = "紧急联系电话长度不能超过30个字符")
        private String emergencyPhone;

        /** 银行账号（列名沿用加密升级点，V1 原样存储；修改时为空沿用原值） */
        @Size(max = 512, message = "银行账号长度不能超过512个字符")
        private String bankAccountEncrypted;

        /** 开户行 */
        @Size(max = 100, message = "开户行长度不能超过100个字符")
        private String bankName;

        /** 扩展备注 */
        @Size(max = 500, message = "备注长度不能超过500个字符")
        private String remark;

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

        public String getIdNo()
        {
            return idNo;
        }

        public void setIdNo(String idNo)
        {
            this.idNo = idNo;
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

        public String getAddress()
        {
            return address;
        }

        public void setAddress(String address)
        {
            this.address = address;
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

        public String getRemark()
        {
            return remark;
        }

        public void setRemark(String remark)
        {
            this.remark = remark;
        }
    }

    /** 用工关系新增/修改入参（E1~E4：类型/来源/结算对象白名单，服务端复验） */
    public static class EmploymentSaveDTO
    {
        /** 用工关系ID（修改时必填，新增时忽略） */
        private Long id;

        /** 员工ID（员工须存在、本公司且 ACTIVE；创建后冻结） */
        @NotNull(message = "员工ID不能为空")
        private Long employeeId;

        /** 用工类型：LABOR_CONTRACT/SERVICE_AGREEMENT/DISPATCH/OTHER（创建后冻结） */
        @NotBlank(message = "用工类型不能为空")
        private String employmentType;

        /** 用工来源：DIRECT/AGENCY（创建后冻结） */
        @NotBlank(message = "用工来源不能为空")
        private String sourceType;

        /** 劳务供应商ID（AGENCY 时必填且等于结算对象ID；创建后冻结） */
        private Long providerId;

        /** 结算对象类型：PERSON/SUPPLIER */
        @NotBlank(message = "结算对象类型不能为空")
        private String settlementPartyType;

        /** 结算对象ID：PERSON 时须为员工本人；SUPPLIER 时为 BORY supplier_id */
        @NotNull(message = "结算对象ID不能为空")
        private Long settlementPartyId;

        /** 开始日期（含） */
        @NotNull(message = "开始日期不能为空")
        private LocalDate startDate;

        /** 结束日期（不含），null = 长期有效 */
        private LocalDate endDate;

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

        public String getEmploymentType()
        {
            return employmentType;
        }

        public void setEmploymentType(String employmentType)
        {
            this.employmentType = employmentType;
        }

        public String getSourceType()
        {
            return sourceType;
        }

        public void setSourceType(String sourceType)
        {
            this.sourceType = sourceType;
        }

        public Long getProviderId()
        {
            return providerId;
        }

        public void setProviderId(Long providerId)
        {
            this.providerId = providerId;
        }

        public String getSettlementPartyType()
        {
            return settlementPartyType;
        }

        public void setSettlementPartyType(String settlementPartyType)
        {
            this.settlementPartyType = settlementPartyType;
        }

        public Long getSettlementPartyId()
        {
            return settlementPartyId;
        }

        public void setSettlementPartyId(Long settlementPartyId)
        {
            this.settlementPartyId = settlementPartyId;
        }

        public LocalDate getStartDate()
        {
            return startDate;
        }

        public void setStartDate(LocalDate startDate)
        {
            this.startDate = startDate;
        }

        public LocalDate getEndDate()
        {
            return endDate;
        }

        public void setEndDate(LocalDate endDate)
        {
            this.endDate = endDate;
        }
    }

    /** 用工关系结束入参（只置 ENDED，不做物理删除） */
    public static class EmploymentEndDTO
    {
        /** 用工关系ID */
        @NotNull(message = "用工关系ID不能为空")
        private Long employmentId;

        /** 结束日期（不含），必须晚于开始日期（零长度期间不允许） */
        @NotNull(message = "结束日期不能为空")
        private LocalDate endDate;

        /** 结束原因 */
        @Size(max = 500, message = "结束原因长度不能超过500个字符")
        private String reason;

        public Long getEmploymentId()
        {
            return employmentId;
        }

        public void setEmploymentId(Long employmentId)
        {
            this.employmentId = employmentId;
        }

        public LocalDate getEndDate()
        {
            return endDate;
        }

        public void setEndDate(LocalDate endDate)
        {
            this.endDate = endDate;
        }

        public String getReason()
        {
            return reason;
        }

        public void setReason(String reason)
        {
            this.reason = reason;
        }
    }

    /** 组织任职新增入参（PRIMARY 同期唯一由服务层校验，无 DB 唯一键） */
    public static class AssignmentSaveDTO
    {
        /** 员工ID（须与用工关系所属员工一致） */
        @NotNull(message = "员工ID不能为空")
        private Long employeeId;

        /** 用工关系ID（须存在、本公司且 ACTIVE） */
        @NotNull(message = "用工关系ID不能为空")
        private Long employmentId;

        /** 组织ID（须存在、本公司且 ACTIVE） */
        @NotNull(message = "组织ID不能为空")
        private Long orgId;

        /** 岗位ID（可空） */
        private Long positionId;

        /** 任职类型：PRIMARY/PART_TIME/TEMPORARY */
        @NotBlank(message = "任职类型不能为空")
        private String assignmentType;

        /** 开始日期（含） */
        @NotNull(message = "开始日期不能为空")
        private LocalDate startDate;

        /** 结束日期（含），null = 长期有效 */
        private LocalDate endDate;

        public Long getEmployeeId()
        {
            return employeeId;
        }

        public void setEmployeeId(Long employeeId)
        {
            this.employeeId = employeeId;
        }

        public Long getEmploymentId()
        {
            return employmentId;
        }

        public void setEmploymentId(Long employmentId)
        {
            this.employmentId = employmentId;
        }

        public Long getOrgId()
        {
            return orgId;
        }

        public void setOrgId(Long orgId)
        {
            this.orgId = orgId;
        }

        public Long getPositionId()
        {
            return positionId;
        }

        public void setPositionId(Long positionId)
        {
            this.positionId = positionId;
        }

        public String getAssignmentType()
        {
            return assignmentType;
        }

        public void setAssignmentType(String assignmentType)
        {
            this.assignmentType = assignmentType;
        }

        public LocalDate getStartDate()
        {
            return startDate;
        }

        public void setStartDate(LocalDate startDate)
        {
            this.startDate = startDate;
        }

        public LocalDate getEndDate()
        {
            return endDate;
        }

        public void setEndDate(LocalDate endDate)
        {
            this.endDate = endDate;
        }
    }

    /** 组织任职修改入参：employeeId/employmentId/changeId/startDate 冻结，禁改 */
    public static class AssignmentUpdateDTO
    {
        /** 任职记录ID */
        @NotNull(message = "任职记录ID不能为空")
        private Long id;

        /** 组织ID（null = 沿用库值；变更时须存在、本公司且 ACTIVE） */
        private Long orgId;

        /** 岗位ID（null = 沿用库值） */
        private Long positionId;

        /** 结束日期（含），null = 清空为长期有效；不得早于开始日期 */
        private LocalDate endDate;

        /** 任职状态：ACTIVE/CLOSED（null = 沿用库值） */
        @Pattern(regexp = "ACTIVE|CLOSED", message = "任职状态只能为 ACTIVE 或 CLOSED")
        private String assignmentStatus;

        public Long getId()
        {
            return id;
        }

        public void setId(Long id)
        {
            this.id = id;
        }

        public Long getOrgId()
        {
            return orgId;
        }

        public void setOrgId(Long orgId)
        {
            this.orgId = orgId;
        }

        public Long getPositionId()
        {
            return positionId;
        }

        public void setPositionId(Long positionId)
        {
            this.positionId = positionId;
        }

        public LocalDate getEndDate()
        {
            return endDate;
        }

        public void setEndDate(LocalDate endDate)
        {
            this.endDate = endDate;
        }

        public String getAssignmentStatus()
        {
            return assignmentStatus;
        }

        public void setAssignmentStatus(String assignmentStatus)
        {
            this.assignmentStatus = assignmentStatus;
        }
    }

    /** 人事异动新增入参（审批/执行双轨：create 落 DRAFT + PENDING） */
    public static class ChangeSaveDTO
    {
        /** 异动员工ID */
        @NotNull(message = "员工ID不能为空")
        private Long employeeId;

        /** 关联用工关系ID（任职/终止类型执行时校验 ACTIVE） */
        private Long employmentId;

        /** 异动类型：TRANSFER/PROMOTION/DEMOTION/TERMINATION/OTHER */
        @NotBlank(message = "异动类型不能为空")
        private String changeType;

        /** 生效日期 */
        @NotNull(message = "生效日期不能为空")
        private LocalDate effectiveDate;

        /** 异动原因（VARCHAR(1000)） */
        @Size(max = 1000, message = "异动原因长度不能超过1000个字符")
        private String reason;

        /** 目标快照（JSON 文本；任职异动须含 assignment 节点：orgId/positionId/assignmentType[/startDate]） */
        private String afterSnapshot;

        public Long getEmployeeId()
        {
            return employeeId;
        }

        public void setEmployeeId(Long employeeId)
        {
            this.employeeId = employeeId;
        }

        public Long getEmploymentId()
        {
            return employmentId;
        }

        public void setEmploymentId(Long employmentId)
        {
            this.employmentId = employmentId;
        }

        public String getChangeType()
        {
            return changeType;
        }

        public void setChangeType(String changeType)
        {
            this.changeType = changeType;
        }

        public LocalDate getEffectiveDate()
        {
            return effectiveDate;
        }

        public void setEffectiveDate(LocalDate effectiveDate)
        {
            this.effectiveDate = effectiveDate;
        }

        public String getReason()
        {
            return reason;
        }

        public void setReason(String reason)
        {
            this.reason = reason;
        }

        public String getAfterSnapshot()
        {
            return afterSnapshot;
        }

        public void setAfterSnapshot(String afterSnapshot)
        {
            this.afterSnapshot = afterSnapshot;
        }
    }
}
