package com.bory.system.service;

import java.util.Date;
import java.util.List;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.common.core.domain.entity.SysUser;

/**
 * 用户 业务层
 * 
 * @author bory
 */
public interface ISysUserService
{
    /**
     * 根据条件分页查询用户列表
     * 
     * @param user 用户信息
     * @return 用户信息集合信息
     */
    public List<SysUser> selectUserList(SysUser user);

    /**
     * 分页查询用户列表（page 透传到 Mapper，拦截器在此改写 SQL）
     * <p>
     * 数据权限仍由实现上的 @DataScope 注入到 user.params 里，与 selectUserList 同一条链路；
     * selectUserList 保留给导出不分页用。
     *
     * @param page 分页参数
     * @param user 用户信息
     * @return 分页后的用户集合
     */
    public IPage<SysUser> selectUserPage(IPage<SysUser> page, SysUser user);

    /**
     * 根据条件分页查询已分配用户角色列表
     * 
     * @param user 用户信息
     * @return 用户信息集合信息
     */
    public List<SysUser> selectAllocatedList(SysUser user);

    /**
     * 分页查询已分配用户角色列表（与 selectAllocatedList 同一条 SQL，仅多带 IPage 让拦截器改写）
     *
     * @param page 分页参数
     * @param user 用户信息
     * @return 分页后的用户集合
     */
    public IPage<SysUser> selectAllocatedPage(IPage<SysUser> page, SysUser user);
    /**
     * 通过登录账号查询用户
     *
     * @param code 登录账号（sys_user.code，原 user_name）
     * @return 用户对象信息
     */
    public SysUser selectUserByCode(String code);

    /**
     * 根据条件分页查询未分配用户角色列表
     * 
     * @param user 用户信息
     * @return 用户信息集合信息
     */
    public List<SysUser> selectUnallocatedList(SysUser user);

    /**
     * 分页查询未分配用户角色列表（与 selectUnallocatedList 同一条 SQL，仅多带 IPage 让拦截器改写）
     *
     * @param page 分页参数
     * @param user 用户信息
     * @return 分页后的用户集合
     */
    public IPage<SysUser> selectUnallocatedPage(IPage<SysUser> page, SysUser user);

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
     * 根据用户ID查询用户所属角色组
     * 
     * @param userName 用户名
     * @return 结果
     */
    public String selectUserRoleGroup(String userName);

    /**
     * 根据用户ID查询用户所属岗位组
     * 
     * @param userName 用户名
     * @return 结果
     */
    public String selectUserPostGroup(String userName);

    /**
     * 校验用户名称是否唯一
     * 
     * @param user 用户信息
     * @return 结果
     */
    public boolean checkUserNameUnique(SysUser user);

    /**
     * 校验手机号码是否唯一
     *
     * @param user 用户信息
     * @return 结果
     */
    public boolean checkPhoneUnique(SysUser user);

    /**
     * 校验email是否唯一
     *
     * @param user 用户信息
     * @return 结果
     */
    public boolean checkEmailUnique(SysUser user);

    /**
     * 校验用户工号是否唯一
     *
     * @param user 用户信息
     * @return 结果
     */
    public boolean checkJobCodeUnique(SysUser user);

    /**
     * 校验用户是否允许操作
     * 
     * @param user 用户信息
     */
    public void checkUserAllowed(SysUser user);

    /**
     * 校验用户是否有数据权限
     * 
     * @param userId 用户id
     */
    public void checkUserDataScope(Long userId);

    /**
     * 新增用户信息
     * 
     * @param user 用户信息
     * @return 结果
     */
    public int insertUser(SysUser user);

    /**
     * 注册用户信息
     * 
     * @param user 用户信息
     * @return 结果
     */
    public boolean registerUser(SysUser user);

    /**
     * 修改用户信息
     * 
     * @param user 用户信息
     * @return 结果
     */
    public int updateUser(SysUser user);

    /**
     * 用户授权角色
     * 
     * @param userId 用户ID
     * @param roleIds 角色组
     */
    public void insertUserAuth(Long userId, Long[] roleIds);

    /**
     * 修改用户状态
     * 
     * @param user 用户信息
     * @return 结果
     */
    public int updateUserStatus(SysUser user);

    /**
     * 修改用户基本信息
     * 
     * @param user 用户信息
     * @return 结果
     */
    public int updateUserProfile(SysUser user);

    /**
     * 修改用户头像
     * 
     * @param userId 用户ID
     * @param avatar 头像地址
     * @return 结果
     */
    public boolean updateUserAvatar(Long userId, String avatar);

    /**
     * 更新用户登录信息（IP和登录时间）
     * 
     * @param userId 用户ID
     * @param loginIp 登录IP地址
     * @param loginDate 登录时间
     * @return 结果
     */
    public void updateLoginInfo(Long userId, String loginIp, Date loginDate);

    /**
     * 重置用户密码
     * 
     * @param user 用户信息
     * @return 结果
     */
    public int resetPwd(SysUser user);

    /**
     * 重置用户密码
     * 
     * @param userId 用户ID
     * @param password 密码
     * @return 结果
     */
    public int resetUserPwd(Long userId, String password);

    /**
     * 校验新密码是否与该用户最近 N 次历史密码重复（BORY-12-0070）
     * <p>
     * N 取参数配置 sys.account.passwordHistoryCount，0 或未配置时直接放行
     * （不访问 sys_password_history 表，未建表环境安全）。
     * </p>
     *
     * @param userId 用户ID
     * @param rawPassword 新密码明文
     * @return null 表示通过；否则返回可直接展示给用户的失败原因
     */
    public String checkPasswordHistory(Long userId, String rawPassword);

    /**
     * 记录一条密码历史（BORY-12-0070）。仅在历史校验开启时写入；关闭时空操作。
     *
     * @param userId 用户ID
     * @param encodedPassword 已加密（BCrypt）的密码
     */
    public void recordPasswordHistory(Long userId, String encodedPassword);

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
     * 导入用户数据
     * 
     * @param userList 用户数据列表
     * @param isUpdateSupport 是否更新支持，如果已存在，则进行更新数据
     * @param operName 操作用户
     * @return 结果
     */
    public String importUser(List<SysUser> userList, Boolean isUpdateSupport, String operName);
}
