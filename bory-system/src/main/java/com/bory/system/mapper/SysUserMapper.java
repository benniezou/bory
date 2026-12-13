package com.bory.system.mapper;

import java.util.Date;
import java.util.List;
import org.apache.ibatis.annotations.Param;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.common.core.domain.entity.SysUser;

/**
 * 用户表 数据层
 * 
 * @author bory
 */
public interface SysUserMapper extends BaseMapper<SysUser>
{
    /**
     * 根据条件分页查询用户列表
     * 
     * @param sysUser 用户信息
     * @return 用户信息集合信息
     */
    public List<SysUser> selectUserList(SysUser sysUser);

    /**
     * 分页查询用户列表（page 透传给 MP 分页拦截器，SQL 与 selectUserList 一致）
     * <p>
     * IPage 必须是**第一个**参数：MP 只在方法签名里出现 IPage 时才改写 SQL，少了它就是全表查询且不报错。
     * 查询对象必须带 @Param：多参数方法会被打包成 ParamMap，XML 里的裸属性名解析不到、
     * test 条件还会静默恒假（闸门 R27），整条语句的引用都要挂在 user 名下。
     * 数据权限片段 ${user.params.dataScope} 不许丢（闸门 R20）。
     * selectUserList 保留给导出不分页用（文档 §5.3 步骤 5）。
     * 
     * @param page 分页参数
     * @param user 用户信息
     * @return 用户信息集合信息
     */
    public List<SysUser> selectUserPage(IPage<SysUser> page, @Param("user") SysUser user);
    /**
     * 通过登录账号（sys_user.code，原 user_name）查询用户
     *
     * @param code 登录账号
     * @return 用户对象信息
     */
    public SysUser selectUserByCode(String code);

    /**
     * 根据条件分页查询已配用户角色列表
     * 
     * @param user 用户信息
     * @return 用户信息集合信息
     */
    public List<SysUser> selectAllocatedList(SysUser user);

    /**
     * 分页查询已分配用户角色列表（SQL 与 selectAllocatedList 一致，入参挂到 user 名下）
     * 
     * @param page 分页参数
     * @param user 用户信息
     * @return 用户信息集合信息
     */
    public List<SysUser> selectAllocatedPage(IPage<SysUser> page, @Param("user") SysUser user);

    /**
     * 根据条件分页查询未分配用户角色列表
     * 
     * @param user 用户信息
     * @return 用户信息集合信息
     */
    public List<SysUser> selectUnallocatedList(SysUser user);

    /**
     * 分页查询未分配用户角色列表（SQL 与 selectUnallocatedList 一致，入参挂到 user 名下）
     * 
     * @param page 分页参数
     * @param user 用户信息
     * @return 用户信息集合信息
     */
    public List<SysUser> selectUnallocatedPage(IPage<SysUser> page, @Param("user") SysUser user);

    /**
     * 通过用户名查询用户
     * 
     * @param userName 用户名
     * @return 用户对象信息
     */
    public SysUser selectUserByUserName(String userName);

    /**
     * 通过用户ID查询用户
     * 
     * @param userId 用户ID
     * @return 用户对象信息
     */
    public SysUser selectUserById(Long userId);

    /**
     * 新增用户信息
     * 
     * @param user 用户信息
     * @return 结果
     */
    public int insertUser(SysUser user);

    /**
     * 修改用户信息
     * 
     * @param user 用户信息
     * @return 结果
     */
    public int updateUser(SysUser user);

    /**
     * 修改用户头像
     * 
     * @param userId 用户ID
     * @param avatar 头像地址
     * @return 结果
     */
    public int updateUserAvatar(@Param("userId") Long userId, @Param("avatar") String avatar);

    /**
     * 修改用户状态
     * 
     * @param userId 用户ID
     * @param status 状态
     * @return 结果
     */
    public int updateUserStatus(@Param("userId") Long userId, @Param("status") String status);

    /**
     * 更新用户登录信息（IP和登录时间）
     * 
     * @param userId 用户ID
     * @param loginIp 登录IP地址
     * @param loginDate 登录时间
     * @return 结果
     */
    public int updateLoginInfo(@Param("userId") Long userId, @Param("loginIp") String loginIp, @Param("loginDate") Date loginDate);

    /**
     * 重置用户密码
     * 
     * @param userId 用户ID
     * @param password 密码
     * @return 结果
     */
    public int resetUserPwd(@Param("userId") Long userId, @Param("password") String password);

    /**
     * 更新首次登录改密标记（P4-046）
     *
     * @param userId 用户ID
     * @param required 0否 1是
     * @return 结果
     */
    public int updatePwdChangeRequired(@Param("userId") Long userId, @Param("required") String required);

    /**
     * 通过用户ID删除用户
     * 
     * @param userId 用户ID
     * @return 结果
     */
    public int deleteUserById(Long userId);

    /**
     * 批量删除用户信息
     * 
     * @param userIds 需要删除的用户ID
     * @return 结果
     */
    public int deleteUserByIds(Long[] userIds);

    /**
     * 校验用户名称是否唯一
     * 
     * @param userName 用户名称
     * @return 结果
     */
    public SysUser checkUserNameUnique(String userName);

    /**
     * 校验手机号码是否唯一
     *
     * @param phoneNumber 手机号码
     * @return 结果
     */
    public SysUser checkPhoneUnique(String phoneNumber);

    /**
     * 校验email是否唯一
     *
     * @param email 用户邮箱
     * @return 结果
     */
    public SysUser checkEmailUnique(String email);

    /**
     * 校验用户工号是否唯一
     *
     * @param jobCode 用户工号
     * @return 结果
     */
    public SysUser checkJobCodeUnique(String jobCode);
}
