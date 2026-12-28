
package com.bory.weaver.pojo.user.params;

import java.io.Serializable;
import java.util.List;
import java.util.Map;

public class UserVo
implements Serializable {
    private String accessToken;
    private String name;
    private String mobile;
    private List<Long> department;
    private String email;
    private String jobNum;
    private String telephone;
    private String hireDate;
    private String sex;
    private Long userid;
    private List<Long> position;
    private Long grade;
    private List<Long> superior;
    private List<Long> assistant;
    private List<Long> access;
    private String idNo;
    private String birthday;
    private String age;
    private String maritalStatus;
    private String education;
    private String degree;
    private String graduateSchool;
    private String graduateDate;
    private String nativePlace;
    private String nation;
    private String householdType;
    private String politicsStatus;
    private String residencePlace;
    private String familyContact;
    private String firstWorkDate;
    private String workYear;
    private String alias;
    private String childStatus;
    private String formDataMap;
    private List<Long> otherSuperior;
    private String password;
    private Long optId;
    private String wechatUserId;
    private Integer page;
    private Long depid;
    private String status;
    private String fetch_child;
    private String beginDate;
    private String endDate;
    private List<Map<String, String>> datas;
    private List<String> jobNumList;
    private List<String> subcompanyIds;
    private List<String> departmentIds;
    private List<String> ids;
    private boolean containUserInfo;
    private boolean containEmployeeExtend;
    private boolean containUserInfoExtend;
    private Integer current;
    private Integer pageSize;
    private List<String> userStatusList;
    private List<String> nameLikeList;
    private List<String> returnFieldList;
    private List<String> multiFieldList;
    private String account;
    private boolean needAccountInfo;

    public List<String> getJobNumList() {
        return this.jobNumList;
    }

    public void setJobNumList(List<String> jobNumList) {
        this.jobNumList = jobNumList;
    }

    public List<String> getSubcompanyIds() {
        return this.subcompanyIds;
    }

    public void setSubcompanyIds(List<String> subcompanyIds) {
        this.subcompanyIds = subcompanyIds;
    }

    public List<String> getDepartmentIds() {
        return this.departmentIds;
    }

    public void setDepartmentIds(List<String> departmentIds) {
        this.departmentIds = departmentIds;
    }

    public List<String> getIds() {
        return this.ids;
    }

    public void setIds(List<String> ids) {
        this.ids = ids;
    }

    public boolean isContainUserInfo() {
        return this.containUserInfo;
    }

    public void setContainUserInfo(boolean containUserInfo) {
        this.containUserInfo = containUserInfo;
    }

    public boolean isContainEmployeeExtend() {
        return this.containEmployeeExtend;
    }

    public void setContainEmployeeExtend(boolean containEmployeeExtend) {
        this.containEmployeeExtend = containEmployeeExtend;
    }

    public boolean isContainUserInfoExtend() {
        return this.containUserInfoExtend;
    }

    public void setContainUserInfoExtend(boolean containUserInfoExtend) {
        this.containUserInfoExtend = containUserInfoExtend;
    }

    public Integer getCurrent() {
        return this.current;
    }

    public void setCurrent(Integer current) {
        this.current = current;
    }

    public Integer getPageSize() {
        return this.pageSize;
    }

    public void setPageSize(Integer pageSize) {
        this.pageSize = pageSize;
    }

    public List<String> getUserStatusList() {
        return this.userStatusList;
    }

    public void setUserStatusList(List<String> userStatusList) {
        this.userStatusList = userStatusList;
    }

    public List<String> getNameLikeList() {
        return this.nameLikeList;
    }

    public void setNameLikeList(List<String> nameLikeList) {
        this.nameLikeList = nameLikeList;
    }

    public List<String> getReturnFieldList() {
        return this.returnFieldList;
    }

    public void setReturnFieldList(List<String> returnFieldList) {
        this.returnFieldList = returnFieldList;
    }

    public List<String> getMultiFieldList() {
        return this.multiFieldList;
    }

    public void setMultiFieldList(List<String> multiFieldList) {
        this.multiFieldList = multiFieldList;
    }

    public String getAccount() {
        return this.account;
    }

    public void setAccount(String account) {
        this.account = account;
    }

    public boolean isNeedAccountInfo() {
        return this.needAccountInfo;
    }

    public void setNeedAccountInfo(boolean needAccountInfo) {
        this.needAccountInfo = needAccountInfo;
    }

    public String getAccessToken() {
        return this.accessToken;
    }

    public void setAccessToken(String accessToken) {
        this.accessToken = accessToken;
    }

    public String getName() {
        return this.name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getMobile() {
        return this.mobile;
    }

    public void setMobile(String mobile) {
        this.mobile = mobile;
    }

    public List<Long> getDepartment() {
        return this.department;
    }

    public void setDepartment(List<Long> department) {
        this.department = department;
    }

    public String getEmail() {
        return this.email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getJobNum() {
        return this.jobNum;
    }

    public void setJobNum(String jobNum) {
        this.jobNum = jobNum;
    }

    public String getTelephone() {
        return this.telephone;
    }

    public void setTelephone(String telephone) {
        this.telephone = telephone;
    }

    public String getHireDate() {
        return this.hireDate;
    }

    public void setHireDate(String hireDate) {
        this.hireDate = hireDate;
    }

    public String getSex() {
        return this.sex;
    }

    public void setSex(String sex) {
        this.sex = sex;
    }

    public Long getUserid() {
        return this.userid;
    }

    public void setUserid(Long userid) {
        this.userid = userid;
    }

    public List<Long> getPosition() {
        return this.position;
    }

    public void setPosition(List<Long> position) {
        this.position = position;
    }

    public Long getGrade() {
        return this.grade;
    }

    public void setGrade(Long grade) {
        this.grade = grade;
    }

    public List<Long> getSuperior() {
        return this.superior;
    }

    public void setSuperior(List<Long> superior) {
        this.superior = superior;
    }

    public List<Long> getAssistant() {
        return this.assistant;
    }

    public void setAssistant(List<Long> assistant) {
        this.assistant = assistant;
    }

    public List<Long> getAccess() {
        return this.access;
    }

    public void setAccess(List<Long> access) {
        this.access = access;
    }

    public String getIdNo() {
        return this.idNo;
    }

    public void setIdNo(String idNo) {
        this.idNo = idNo;
    }

    public String getBirthday() {
        return this.birthday;
    }

    public void setBirthday(String birthday) {
        this.birthday = birthday;
    }

    public String getAge() {
        return this.age;
    }

    public void setAge(String age) {
        this.age = age;
    }

    public String getMaritalStatus() {
        return this.maritalStatus;
    }

    public void setMaritalStatus(String maritalStatus) {
        this.maritalStatus = maritalStatus;
    }

    public String getEducation() {
        return this.education;
    }

    public void setEducation(String education) {
        this.education = education;
    }

    public String getDegree() {
        return this.degree;
    }

    public void setDegree(String degree) {
        this.degree = degree;
    }

    public String getGraduateSchool() {
        return this.graduateSchool;
    }

    public void setGraduateSchool(String graduateSchool) {
        this.graduateSchool = graduateSchool;
    }

    public String getGraduateDate() {
        return this.graduateDate;
    }

    public void setGraduateDate(String graduateDate) {
        this.graduateDate = graduateDate;
    }

    public String getNativePlace() {
        return this.nativePlace;
    }

    public void setNativePlace(String nativePlace) {
        this.nativePlace = nativePlace;
    }

    public String getNation() {
        return this.nation;
    }

    public void setNation(String nation) {
        this.nation = nation;
    }

    public String getHouseholdType() {
        return this.householdType;
    }

    public void setHouseholdType(String householdType) {
        this.householdType = householdType;
    }

    public String getPoliticsStatus() {
        return this.politicsStatus;
    }

    public void setPoliticsStatus(String politicsStatus) {
        this.politicsStatus = politicsStatus;
    }

    public String getResidencePlace() {
        return this.residencePlace;
    }

    public void setResidencePlace(String residencePlace) {
        this.residencePlace = residencePlace;
    }

    public String getFamilyContact() {
        return this.familyContact;
    }

    public void setFamilyContact(String familyContact) {
        this.familyContact = familyContact;
    }

    public String getFirstWorkDate() {
        return this.firstWorkDate;
    }

    public void setFirstWorkDate(String firstWorkDate) {
        this.firstWorkDate = firstWorkDate;
    }

    public String getWorkYear() {
        return this.workYear;
    }

    public void setWorkYear(String workYear) {
        this.workYear = workYear;
    }

    public String getAlias() {
        return this.alias;
    }

    public void setAlias(String alias) {
        this.alias = alias;
    }

    public String getChildStatus() {
        return this.childStatus;
    }

    public void setChildStatus(String childStatus) {
        this.childStatus = childStatus;
    }

    public String getFormDataMap() {
        return this.formDataMap;
    }

    public void setFormDataMap(String formDataMap) {
        this.formDataMap = formDataMap;
    }

    public List<Long> getOtherSuperior() {
        return this.otherSuperior;
    }

    public void setOtherSuperior(List<Long> otherSuperior) {
        this.otherSuperior = otherSuperior;
    }

    public String getPassword() {
        return this.password;
    }

    public void setPassword(String password) {
        this.password = password;
    }

    public Long getOptId() {
        return this.optId;
    }

    public void setOptId(Long optId) {
        this.optId = optId;
    }

    public String getWechatUserId() {
        return this.wechatUserId;
    }

    public void setWechatUserId(String wechatUserId) {
        this.wechatUserId = wechatUserId;
    }

    public Integer getPage() {
        return this.page;
    }

    public void setPage(Integer page) {
        this.page = page;
    }

    public Long getDepid() {
        return this.depid;
    }

    public void setDepid(Long depid) {
        this.depid = depid;
    }

    public String getStatus() {
        return this.status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String getFetch_child() {
        return this.fetch_child;
    }

    public void setFetch_child(String fetch_child) {
        this.fetch_child = fetch_child;
    }

    public String getBeginDate() {
        return this.beginDate;
    }

    public void setBeginDate(String beginDate) {
        this.beginDate = beginDate;
    }

    public String getEndDate() {
        return this.endDate;
    }

    public void setEndDate(String endDate) {
        this.endDate = endDate;
    }

    public List<Map<String, String>> getDatas() {
        return this.datas;
    }

    public void setDatas(List<Map<String, String>> datas) {
        this.datas = datas;
    }
}

