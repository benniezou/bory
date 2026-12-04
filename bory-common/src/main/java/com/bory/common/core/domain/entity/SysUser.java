package com.bory.common.core.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.bory.common.annotation.Excel;
import com.bory.common.annotation.Excel.ColumnType;
import com.bory.common.annotation.Excel.Type;
import com.bory.common.annotation.Excels;
import com.bory.common.core.domain.BaseEntity;
import com.bory.common.utils.SecurityUtils;
import com.bory.common.xss.Xss;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonProperty;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.apache.commons.lang3.builder.ToStringBuilder;
import org.apache.commons.lang3.builder.ToStringStyle;

import java.util.Date;
import java.util.List;

/**
 * 用户对象 sys_user
 * <p>
 * 表名由 @TableName 显式给出：MP 默认按驼峰转下划线猜表名，猜错不报错，只是查不到数据。
 * <p>
 * 当前 getter/setter 全部手写；校验注解写在字段上（字段与 getter 两处都写会被校验两遍，
 * 接口只回第一条消息，重复采集看不出来）。
 * <p>
 * 访问器方法名就是出参键名：LoginUser 会把整个 SysUser 写进 Redis，方法名一旦变化，
 * 缓存载荷与前端表单同时错位，而编译照样能过——改名要当接口契约变更处理。
 *
 * @author bory
 */
@TableName("sys_user")
public class SysUser extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /**
     * 用户ID：库列沿用既有的自增主键 user_id（建表脚本 auto_increment），不是 id。
     * bigint 可能超出 JS Number.MAX_SAFE_INTEGER，HTTP 侧必须按字符串出参；
     * SysUser 会随 LoginUser 进 Redis 缓存，FastJson2 也识别 @JsonFormat(STRING)，
     * 正确性依赖序列化器开启 NotWriteNumberClassName（见 FastJson2JsonRedisSerializer），
     * 不能用 @JSONField(serialize = false) 跳过主键——那会让缓存回读后用户主键恒为 null。
     */
    @Excel(name = "用户序号", type = Type.EXPORT, cellType = ColumnType.TEXT, prompt = "用户编号")
    @JsonSerialize(using = ToStringSerializer.class)
    @TableId(value = "user_id", type = IdType.AUTO)
    private Long userId;

    /** 部门ID（关联列，按规范保留原列名 dept_id，值指向 sys_dept.id）；与 id 同样按字符串出参，否则雪花部门 id 在前端丢精度 */
    @Excel(name = "部门编号", type = Type.IMPORT)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long deptId;

    /**
     * 登录账号（原 user_name 列，值如 admin/ry）：登录、JWT subject、日志表用户名均沿用，
     * 与工号 jobCode（job_code）是两个独立字段，不能合并。
     */
    @Xss(message = "用户账号不能包含脚本字符")
    @NotBlank(message = "用户账号不能为空")
    @Size(max = 30, message = "用户账号长度不能超过30个字符")
    @Excel(name = "登录名称")
    private String userName;

    /** 用户工号（原 job_code 列，可空，值如 2106001） */
    @Xss(message = "用户工号不能包含脚本字符")
    @Size(max = 30, message = "用户工号长度不能超过30个字符")
    @Excel(name = "用户工号")
    private String jobCode;

    /**
     * 中文名称：库列名是 cn_name（由早期列 nick_name 更名而来，见 sql/review/04_user_dept_code.sql），
     * 字段名 cnName 按驼峰默认规则即可映射到 cn_name，无需显式 @TableField。
     */
    @Xss(message = "中文名称不能包含脚本字符")
    @NotBlank(message = "中文名称不能为空")
    @Size(max = 30, message = "中文名称长度不能超过30个字符")
    @Excel(name = "用户名称")
    private String cnName;


    /** 用户邮箱 */
    @Email(message = "邮箱格式不正确")
    @Size(max = 50, message = "邮箱长度不能超过50个字符")
    @Excel(name = "用户邮箱")
    private String email;

    /** 手机号码（库列是历史写法 ，MP 驼峰推导会得到 phone_number，必须显式指定） */
    @Size(max = 11, message = "手机号码长度不能超过11个字符")
    @Excel(name = "手机号码", cellType = ColumnType.TEXT)
    @TableField("phone_number")
    private String phoneNumber;

    /** 用户性别 */
    @Excel(name = "用户性别", readConverterExp = "0=男,1=女,2=未知")
    private String sex;

    /** 用户头像 */
    private String avatar;

    /**
     * 密码（BCrypt 散列）
     * <p>
     * select = false：MyBatis-Plus 自动生成的单表 SQL（selectById / selectList 等）不取该列，
     * 需要散列的查询只能走 XML 显式列出 u.password：selectUserVo 片段被 selectUserByUserName（登录）、
     * selectUserByCode、selectUserById 复用，这三条语句都会带出散列。
     * 只影响 SELECT 列表，写入不受影响：新增/修改用户走 insertUser、updateUser，重置密码走 resetUserPwd。
     * 出参另有 getPassword() 上的 @JsonProperty(access = WRITE_ONLY) 兜底，避免散列随用户列表/详情下发。
     * <p>
     * getPassword() 必须保持手写并保留该注解，否则 BCrypt 散列会出现在用户列表/详情出参里，
     * 并随 LoginUser 整体进 Redis —— 编译照样过，坏的是出参（见该方法注释）。
     */
    @TableField(select = false)
    private String password;

    /** 账号状态（0正常 1停用） */
    @Excel(name = "账号状态", readConverterExp = "0=正常,1=停用")
    private String status;

    /** 删除标志（0代表存在 2代表删除）：库列 del_flag，字段名是 isDeleted，需显式映射 */
    @TableField("del_flag")
    @TableLogic
    private String isDeleted;

    /** 最后登录IP */
    @Excel(name = "最后登录IP", type = Type.EXPORT)
    private String loginIp;

    /** 最后登录时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @Excel(name = "最后登录时间", width = 30, dateFormat = "yyyy-MM-dd HH:mm:ss", type = Type.EXPORT)
    private Date loginDate;

    /** 密码最后更新时间 */
    private Date pwdUpdateDate;

    /** 部门对象 */
    @Excels({
            @Excel(name = "部门名称", targetAttr = "name", type = Type.EXPORT),
            @Excel(name = "部门负责人", targetAttr = "leader", type = Type.EXPORT)
    })
    @TableField(exist = false)
    private SysDept dept;

    /** 角色对象 */
    @TableField(exist = false)
    private List<SysRole> roles;

    /**
     * 角色组：按字符串接收，前端提交的雪花 role id 若用 JS Number 传递会丢精度。
     * 写 sys_user_role.role_id 时由应用层 Convert.toLong 还原（关联列按规范保留原列名）。
     */
    @TableField(exist = false)
    private Long[] roleIds;

    /**
     * 岗位组：同 roleIds，按字符串接收雪花 post id，写 sys_user_post.post_id 时由 Convert.toLong 还原。
     */
    @TableField(exist = false)
    private Long[] postIds;

    /** 角色ID */
    @TableField(exist = false)
    private Long roleId;


    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public Long getUserId() {
        return userId;
    }

    public void setUserId(Long userId) {
        this.userId = userId;
    }

    public Long getDeptId() {
        return deptId;
    }

    public void setDeptId(Long deptId) {
        this.deptId = deptId;
    }

    public String getJobCode() {
        return jobCode;
    }

    public void setJobCode(String jobCode) {
        this.jobCode = jobCode;
    }

    public String getCnName() {
        return cnName;
    }

    public void setCnName(String cnName) {
        this.cnName = cnName;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getPhoneNumber() {
        return phoneNumber;
    }

    public void setPhoneNumber(String phoneNumber) {
        this.phoneNumber = phoneNumber;
    }

    public String getSex() {
        return sex;
    }

    public void setSex(String sex) {
        this.sex = sex;
    }

    public String getAvatar() {
        return avatar;
    }

    public void setAvatar(String avatar) {
        this.avatar = avatar;
    }

    public void setPassword(String password) {
        this.password = password;
    }

    public String getIsDeleted() {
        return isDeleted;
    }

    public void setIsDeleted(String isDeleted) {
        this.isDeleted = isDeleted;
    }

    public String getLoginIp() {
        return loginIp;
    }

    public void setLoginIp(String loginIp) {
        this.loginIp = loginIp;
    }

    public Date getLoginDate() {
        return loginDate;
    }

    public void setLoginDate(Date loginDate) {
        this.loginDate = loginDate;
    }

    public Date getPwdUpdateDate() {
        return pwdUpdateDate;
    }

    public void setPwdUpdateDate(Date pwdUpdateDate) {
        this.pwdUpdateDate = pwdUpdateDate;
    }

    public SysDept getDept() {
        return dept;
    }

    public void setDept(SysDept dept) {
        this.dept = dept;
    }

    public List<SysRole> getRoles() {
        return roles;
    }

    public void setRoles(List<SysRole> roles) {
        this.roles = roles;
    }

    public Long[] getRoleIds() {
        return roleIds;
    }

    public void setRoleIds(Long[] roleIds) {
        this.roleIds = roleIds;
    }

    public Long[] getPostIds() {
        return postIds;
    }

    public void setPostIds(Long[] postIds) {
        this.postIds = postIds;
    }

    public Long getRoleId() {
        return roleId;
    }

    public void setRoleId(Long roleId) {
        this.roleId = roleId;
    }

    public String getUserName() {
        return userName;
    }

    public void setUserName(String userName) {
        this.userName = userName;
    }

    public SysUser()
    {

    }

    public SysUser(Long id)
    {
        this.userId = id;
    }

    /** 超级管理员判定：不是访问器（本类没有 admin 字段），由 userId 计算得出 */
    public boolean isAdmin()
    {
        return SecurityUtils.isAdmin(this.userId);
    }

    /**
     * 必须保留手写：@JsonProperty(access = WRITE_ONLY) 只有直接挂在这个方法上才能挡住出参。
     * 删掉该注解或换成不带注解的同名方法，BCrypt 散列就会跟着用户列表/详情一起发出去，并随 LoginUser 进 Redis。
     */
    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
    public String getPassword()
    {
        return password;
    }

    @Override
    public String toString() {
        return new ToStringBuilder(this,ToStringStyle.MULTI_LINE_STYLE)
                .append("id", getUserId())
                .append("deptId", getDeptId())
                .append("userName", getUserName())
                .append("code", getJobCode())
                .append("name", getCnName())
                .append("email", getEmail())
                .append("phoneNumber", getPhoneNumber())
                .append("sex", getSex())
                .append("avatar", getAvatar())
                .append("status", getStatus())
                .append("isDeleted", getIsDeleted())
                .append("loginIp", getLoginIp())
                .append("loginDate", getLoginDate())
                .append("pwdUpdateDate", getPwdUpdateDate())
                .append("createBy", getCreateBy())
                .append("gmtCreate", getGmtCreate())
                .append("updateBy", getUpdateBy())
                .append("gmtModified", getGmtModified())
                .append("remark", getRemark())
                .append("dept", getDept())
                .toString();
    }
}
