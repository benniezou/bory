package com.bory.system.service.impl;

import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.stream.Collectors;
import jakarta.validation.Validator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DuplicateKeyException;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.CollectionUtils;
import com.bory.common.annotation.DataScope;
import com.bory.common.constant.UserConstants;
import com.bory.common.core.domain.entity.SysRole;
import com.bory.common.core.domain.entity.SysUser;
import com.bory.common.exception.ServiceException;
import com.bory.common.core.text.Convert;
import com.bory.common.utils.DateUtils;
import com.bory.common.utils.PasswordGenerator;
import com.bory.common.utils.SecurityUtils;
import com.bory.common.utils.StringUtils;
import com.bory.common.utils.bean.BeanValidators;
import com.bory.common.utils.spring.SpringUtils;
import com.bory.system.domain.SysPost;
import com.bory.system.domain.SysPasswordHistory;
import com.bory.system.domain.SysUserPost;
import com.bory.system.domain.SysUserRole;
import com.bory.system.mapper.SysPostMapper;
import com.bory.system.mapper.SysPasswordHistoryMapper;
import com.bory.system.mapper.SysRoleMapper;
import com.bory.system.mapper.SysUserMapper;
import com.bory.system.mapper.SysUserPostMapper;
import com.bory.system.mapper.SysUserRoleMapper;
import com.bory.system.service.ISysConfigService;
import com.bory.system.service.ISysDeptService;
import com.bory.system.service.ISysUserService;

/**
 * 用户 业务层处理
 * 
 * @author bory
 */
@Service
public class SysUserServiceImpl extends ServiceImpl<SysUserMapper, SysUser> implements ISysUserService
{
    private static final Logger log = LoggerFactory.getLogger(SysUserServiceImpl.class);

    /** 密码历史校验次数参数键（BORY-12-0070）：0 或未配置 = 关闭，开启前提是 sys_password_history 已建表 */
    private static final String CONFIG_KEY_PASSWORD_HISTORY_COUNT = "sys.account.passwordHistoryCount";

    /** P4-030：登录名唯一索引（方案 A）与活动行生成列唯一索引（方案 B） */
    private static final String UK_USER_NAME = "uk_sys_user_user_name";

    private static final String UK_USER_NAME_ACTIVE = "uk_sys_user_user_name_active";

    /** 查询列表默认只返回正常状态；显式传 status 可查停用，内部权限校验用 includeDisabled 绕过默认过滤 */
    private static final String STATUS_NORMAL = "0";

    private static final String PARAM_INCLUDE_DISABLED = "includeDisabled";

    private void applyDefaultActiveFilter(SysUser user)
    {
        if (StringUtils.isEmpty(user.getStatus())
                && !Boolean.TRUE.equals(user.getParams().get(PARAM_INCLUDE_DISABLED)))
        {
            user.setStatus(STATUS_NORMAL);
        }
    }

    @Autowired
    private SysUserMapper userMapper;

    @Autowired
    private SysRoleMapper roleMapper;

    @Autowired
    private SysPostMapper postMapper;

    @Autowired
    private SysUserRoleMapper userRoleMapper;

    @Autowired
    private SysUserPostMapper userPostMapper;

    @Autowired
    private ISysConfigService configService;

    @Autowired
    private SysPasswordHistoryMapper passwordHistoryMapper;

    @Autowired
    private ISysDeptService deptService;

    @Autowired
    protected Validator validator;

    /**
     * 根据条件分页查询用户列表
     * 
     * @param user 用户信息
     * @return 用户信息集合信息
     */
    @Override
    @DataScope(deptAlias = "d", userAlias = "u")
    public List<SysUser> selectUserList(SysUser user)
    {
        applyDefaultActiveFilter(user);
        return userMapper.selectUserList(user);
    }

    /**
     * 分页查询：records 回填到 page 上，total 由拦截器的 count 查询算出
     * <p>
     * @DataScope 这个注解不能省：XML 里的数据范围片段取的是切面写进 user.params 的那段 SQL，
     * 注解漏了片段就是空串，分页查询会退化成不带数据权限的全量读取（越权）。
     */
    @Override
    @DataScope(deptAlias = "d", userAlias = "u")
    public IPage<SysUser> selectUserPage(IPage<SysUser> page, SysUser user)
    {
        applyDefaultActiveFilter(user);
        page.setRecords(userMapper.selectUserPage(page, user));
        return page;
    }

    /**
     * 根据条件分页查询已分配用户角色列表
     * 
     * @param user 用户信息
     * @return 用户信息集合信息
     */
    @Override
    @DataScope(deptAlias = "d", userAlias = "u")
    public List<SysUser> selectAllocatedList(SysUser user)
    {
        applyDefaultActiveFilter(user);
        return userMapper.selectAllocatedList(user);
    }

    /**
     * 分页查询已分配用户角色列表：SQL 走 selectAllocatedPage，数据权限片段同链路
     */
    @Override
    @DataScope(deptAlias = "d", userAlias = "u")
    public IPage<SysUser> selectAllocatedPage(IPage<SysUser> page, SysUser user)
    {
        applyDefaultActiveFilter(user);
        page.setRecords(userMapper.selectAllocatedPage(page, user));
        return page;
    }

    @Override
    public SysUser selectUserByCode(String code) {
        return null;
    }

    /**
     * 根据条件分页查询未分配用户角色列表
     * 
     * @param user 用户信息
     * @return 用户信息集合信息
     */
    @Override
    @DataScope(deptAlias = "d", userAlias = "u")
    public List<SysUser> selectUnallocatedList(SysUser user)
    {
        applyDefaultActiveFilter(user);
        return userMapper.selectUnallocatedList(user);
    }

    /**
     * 分页查询未分配用户角色列表：SQL 走 selectUnallocatedPage，数据权限片段同链路
     */
    @Override
    @DataScope(deptAlias = "d", userAlias = "u")
    public IPage<SysUser> selectUnallocatedPage(IPage<SysUser> page, SysUser user)
    {
        applyDefaultActiveFilter(user);
        page.setRecords(userMapper.selectUnallocatedPage(page, user));
        return page;
    }

    /**
     * 通过用户名查询用户
     * 
     * @param userName 用户名
     * @return 用户对象信息
     */
    @Override
    public SysUser selectUserByUserName(String userName)
    {
        return userMapper.selectUserByUserName(userName);
    }

    /**
     * 通过用户ID查询用户
     * 
     * @param userId 用户ID
     * @return 用户对象信息
     */
    @Override
    public SysUser selectUserById(Long userId)
    {
        return userMapper.selectUserById(userId);
    }

    /**
     * 查询用户所属角色组
     * 
     * @param userName 用户名
     * @return 结果
     */
    @Override
    public String selectUserRoleGroup(String userName)
    {
        List<SysRole> list = roleMapper.selectRolesByUserName(userName);
        if (CollectionUtils.isEmpty(list))
        {
            return StringUtils.EMPTY;
        }
        return list.stream().map(SysRole::getRoleName).collect(Collectors.joining(","));
    }

    /**
     * 查询用户所属岗位组
     * 
     * @param userName 用户名
     * @return 结果
     */
    @Override
    public String selectUserPostGroup(String userName)
    {
        List<SysPost> list = postMapper.selectPostsByUserName(userName);
        if (CollectionUtils.isEmpty(list))
        {
            return StringUtils.EMPTY;
        }
        return list.stream().map(SysPost::getPostName).collect(Collectors.joining(","));
    }

    /**
     * 校验用户名称是否唯一
     * 
     * @param user 用户信息
     * @return 结果
     */
    @Override
    public boolean checkUserNameUnique(SysUser user)
    {
        Long userId = StringUtils.isNull(user.getUserId()) ? -1L : user.getUserId();
        SysUser info = userMapper.checkUserNameUnique(user.getUserName());
        if (StringUtils.isNotNull(info) && info.getUserId().longValue() != userId.longValue())
        {
            return UserConstants.NOT_UNIQUE;
        }
        return UserConstants.UNIQUE;
    }

    /**
     * 校验手机号码是否唯一
     *
     * @param user 用户信息
     * @return
     */
    @Override
    public boolean checkPhoneUnique(SysUser user)
    {
        Long userId = StringUtils.isNull(user.getUserId()) ? -1L : user.getUserId();
        SysUser info = userMapper.checkPhoneUnique(user.getPhoneNumber());
        if (StringUtils.isNotNull(info) && info.getUserId().longValue() != userId.longValue())
        {
            return UserConstants.NOT_UNIQUE;
        }
        return UserConstants.UNIQUE;
    }

    /**
     * 校验email是否唯一
     *
     * @param user 用户信息
     * @return
     */
    @Override
    public boolean checkEmailUnique(SysUser user)
    {
        Long userId = StringUtils.isNull(user.getUserId()) ? -1L : user.getUserId();
        SysUser info = userMapper.checkEmailUnique(user.getEmail());
        if (StringUtils.isNotNull(info) && info.getUserId().longValue() != userId.longValue())
        {
            return UserConstants.NOT_UNIQUE;
        }
        return UserConstants.UNIQUE;
    }

    /**
     * 校验用户工号是否唯一
     *
     * @param user 用户信息
     * @return 结果
     */
    @Override
    public boolean checkJobCodeUnique(SysUser user)
    {
        Long userId = StringUtils.isNull(user.getUserId()) ? -1L : user.getUserId();
        SysUser info = userMapper.checkJobCodeUnique(user.getJobCode());
        if (StringUtils.isNotNull(info) && info.getUserId().longValue() != userId.longValue())
        {
            return UserConstants.NOT_UNIQUE;
        }
        return UserConstants.UNIQUE;
    }

    /**
     * 校验用户是否允许操作
     * 
     * @param user 用户信息
     */
    @Override
    public void checkUserAllowed(SysUser user)
    {
        if (StringUtils.isNotNull(user.getUserId()) && user.isAdmin())
        {
            throw new ServiceException("不允许操作超级管理员用户");
        }
    }

    /**
     * 校验用户是否有数据权限
     * 
     * @param userId 用户id
     */
    @Override
    public void checkUserDataScope(Long userId)
    {
        if (!SecurityUtils.isAdmin())
        {
            SysUser user = new SysUser();
            user.setUserId(userId);
            user.getParams().put(PARAM_INCLUDE_DISABLED, Boolean.TRUE);
            List<SysUser> users = SpringUtils.getAopProxy(this).selectUserList(user);
            if (StringUtils.isEmpty(users))
            {
                throw new ServiceException("没有权限访问用户数据！");
            }
        }
    }

    /**
     * P4-030：数据库唯一键冲突转业务提示，避免把 SQL 原文返回前端。
     */
    private String duplicateUserMessage(DuplicateKeyException e)
    {
        String detail = e.getMostSpecificCause().getMessage();
        if (detail != null
                && (detail.contains(UK_USER_NAME) || detail.contains(UK_USER_NAME_ACTIVE)))
        {
            return "登录账号已存在，请更换后重试";
        }
        return "用户数据唯一性冲突，请检查登录账号或工号";
    }

    /**
     * 新增保存用户信息
     * 
     * @param user 用户信息
     * @return 结果
     */
    @Override
    @Transactional
    public int insertUser(SysUser user)
    {
        checkRoleAssignable(user.getRoleIds());
        // 新增用户信息
        int rows;
        try
        {
            rows = userMapper.insertUser(user);
        }
        catch (DuplicateKeyException e)
        {
            throw new ServiceException(duplicateUserMessage(e), 409);
        }
        // 新增用户岗位关联
        insertUserPost(user);
        // 新增用户与角色管理
        insertUserRole(user);
        return rows;
    }

    /**
     * 注册用户信息
     * 
     * @param user 用户信息
     * @return 结果
     */
    @Override
    public boolean registerUser(SysUser user)
    {
        try
        {
            return userMapper.insertUser(user) > 0;
        }
        catch (DuplicateKeyException e)
        {
            throw new ServiceException(duplicateUserMessage(e), 409);
        }
    }

    /**
     * 修改保存用户信息
     * 
     * @param user 用户信息
     * @return 结果
     */
    @Override
    @Transactional
    public int updateUser(SysUser user)
    {
        checkRoleAssignable(user.getRoleIds());
        Long userId = user.getUserId();
        // 删除用户与角色关联
        userRoleMapper.deleteUserRoleByUserId(userId);
        // 新增用户与角色管理
        insertUserRole(user);
        // 删除用户与岗位关联
        userPostMapper.deleteUserPostByUserId(userId);
        // 新增用户与岗位管理
        insertUserPost(user);
        return userMapper.updateUser(user);
    }

    /**
     * 用户授权角色
     * 
     * @param userId 用户ID
     * @param roleIds 角色组
     */
    @Override
    @Transactional
    public void insertUserAuth(Long userId, Long[] roleIds)
    {
        checkRoleAssignable(roleIds);
        userRoleMapper.deleteUserRoleByUserId(userId);
        insertUserRole(userId, roleIds);
    }

    /**
     * 修改用户状态
     * 
     * @param user 用户信息
     * @return 结果
     */
    @Override
    public int updateUserStatus(SysUser user)
    {
        // 动作端点无 bean @Valid，目标状态必须收敛在 0/1，非法值不得直写库
        String status = user.getStatus();
        if (!UserConstants.NORMAL.equals(status) && !UserConstants.USER_DISABLE.equals(status))
        {
            throw new ServiceException("用户状态只能是0（正常）或1（停用）");
        }
        return userMapper.updateUserStatus(user.getUserId(), status);
    }

    /**
     * 修改用户基本信息
     * 
     * @param user 用户信息
     * @return 结果
     */
    @Override
    public int updateUserProfile(SysUser user)
    {
        return userMapper.updateUser(user);
    }

    /**
     * 修改用户头像
     * 
     * @param userId 用户ID
     * @param avatar 头像地址
     * @return 结果
     */
    @Override
    public boolean updateUserAvatar(Long userId, String avatar)
    {
        return userMapper.updateUserAvatar(userId, avatar) > 0;
    }

    /**
     * 更新用户登录信息（IP和登录时间）
     * 
     * @param userId 用户ID
     * @param loginIp 登录IP地址
     * @param loginDate 登录时间
     * @return 结果
     */
    public void updateLoginInfo(Long userId, String loginIp, Date loginDate)
    {
        userMapper.updateLoginInfo(userId, loginIp, loginDate);
    }

    /**
     * 重置用户密码（管理员入口）：临时密码下次登录必须修改（P4-046）
     * 
     * @param user 用户信息
     * @return 结果
     */
    @Override
    @Transactional
    public int resetPwd(SysUser user)
    {
        int rows = userMapper.resetUserPwd(user.getUserId(), user.getPassword());
        if (rows > 0)
        {
            userMapper.updatePwdChangeRequired(user.getUserId(), "1");
        }
        return rows;
    }

    /**
     * 重置用户密码（本人改密入口）：改密成功后清除首次改密标记（P4-046）
     * 
     * @param userId 用户ID
     * @param password 密码
     * @return 结果
     */
    @Override
    @Transactional
    public int resetUserPwd(Long userId, String password)
    {
        int rows = userMapper.resetUserPwd(userId, password);
        if (rows > 0)
        {
            userMapper.updatePwdChangeRequired(userId, "0");
        }
        return rows;
    }

    /**
     * 校验新密码是否与该用户最近 N 次历史密码重复（BORY-12-0070）
     */
    @Override
    public String checkPasswordHistory(Long userId, String rawPassword)
    {
        int historyCount = selectPasswordHistoryCount();
        if (historyCount <= 0 || userId == null || StringUtils.isEmpty(rawPassword))
        {
            return null;
        }
        // historyCount 为 int，无注入面；按主键倒序取最近 N 条散列逐一比对。
        // 用列名字符串 Wrapper：本方法需在无 Spring 环境的单测中可验证，Lambda 版依赖 TableInfo 缓存
        List<SysPasswordHistory> historyList = passwordHistoryMapper.selectList(
                new QueryWrapper<SysPasswordHistory>()
                        .select("password")
                        .eq("user_id", userId)
                        .orderByDesc("history_id")
                        .last("limit " + historyCount));
        for (SysPasswordHistory history : historyList)
        {
            if (SecurityUtils.matchesPassword(rawPassword, history.getPassword()))
            {
                return "新密码不能与最近" + historyCount + "次使用过的密码相同";
            }
        }
        return null;
    }

    /**
     * 记录一条密码历史（BORY-12-0070）。历史校验关闭（次数 0/未配置）时空操作，
     * 保证 sys_password_history 未建表的环境不受影响。
     */
    @Override
    public void recordPasswordHistory(Long userId, String encodedPassword)
    {
        if (selectPasswordHistoryCount() <= 0 || userId == null || StringUtils.isEmpty(encodedPassword))
        {
            return;
        }
        SysPasswordHistory history = new SysPasswordHistory();
        history.setUserId(userId);
        history.setPassword(encodedPassword);
        history.setCreateTime(DateUtils.getNowDate());
        passwordHistoryMapper.insert(history);
    }

    /**
     * 读取密码历史校验次数配置，非法值/未配置按 0（关闭）处理
     */
    private int selectPasswordHistoryCount()
    {
        return Convert.toInt(configService.selectConfigByKey(CONFIG_KEY_PASSWORD_HISTORY_COUNT), 0);
    }

    /**
     * 新增用户角色信息
     * 
     * @param user 用户对象
     */
    public void insertUserRole(SysUser user)
    {
        this.insertUserRole(user.getUserId(), user.getRoleIds());
    }

    /**
     * 新增用户岗位信息
     * 
     * @param user 用户对象
     */
    public void insertUserPost(SysUser user)
    {
        Long[] posts = user.getPostIds();
        if (StringUtils.isNotEmpty(posts))
        {
            // 新增用户与岗位管理
            List<SysUserPost> list = new ArrayList<SysUserPost>(posts.length);
            for (Long postId : posts)
            {
                SysUserPost up = new SysUserPost();
                up.setUserId(user.getUserId());
                up.setPostId(postId);
                list.add(up);
            }
            userPostMapper.batchUserPost(list);
        }
    }

    /**
     * 新增用户角色信息
     * 
     * @param userId 用户ID
     * @param roleIds 角色组
     */
    public void insertUserRole(Long userId, Long[] roleIds)
    {
        if (StringUtils.isNotEmpty(roleIds))
        {
            checkRoleAssignable(roleIds);
            // 新增用户与角色管理
            List<SysUserRole> list = new ArrayList<SysUserRole>(roleIds.length);
            for (Long roleId : roleIds)
            {
                SysUserRole ur = new SysUserRole();
                ur.setUserId(userId);
                ur.setRoleId(roleId);
                list.add(ur);
            }
            userRoleMapper.batchUserRole(list);
        }
    }

    /**
     * P4-045：超级管理员角色只能由管理员分配，防止非管理员自授 admin 标识/dataScope。
     */
    private void checkRoleAssignable(Long[] roleIds)
    {
        if (roleIds == null)
        {
            return;
        }
        for (Long roleId : roleIds)
        {
            if (SysRole.isAdmin(roleId) && !SecurityUtils.isAdmin())
            {
                throw new ServiceException("不允许分配超级管理员角色", 403);
            }
        }
    }

    /**
     * 通过用户ID删除用户
     * 
     * @param userId 用户ID
     * @return 结果
     */
    @Override
    @Transactional
    public int deleteUserById(Long userId)
    {
        // 删除用户与角色关联
        userRoleMapper.deleteUserRoleByUserId(userId);
        // 删除用户与岗位表
        userPostMapper.deleteUserPostByUserId(userId);
        return userMapper.deleteUserById(userId);
    }

    /**
     * 批量删除用户信息
     * 
     * @param userIds 需要删除的用户ID
     * @return 结果
     */
    @Override
    @Transactional
    public int deleteUserByIds(Long[] userIds)
    {
        for (Long userId : userIds)
        {
            checkUserAllowed(new SysUser(userId));
            checkUserDataScope(userId);
        }
        // 删除用户与角色关联
        userRoleMapper.deleteUserRole(userIds);
        // 删除用户与岗位关联
        userPostMapper.deleteUserPost(userIds);
        return userMapper.deleteUserByIds(userIds);
    }

    /**
     * 导入用户数据
     * 
     * @param userList 用户数据列表
     * @param isUpdateSupport 是否更新支持，如果已存在，则进行更新数据
     * @param operName 操作用户
     * @return 结果
     */
    // 任一行失败时方法末尾抛 ServiceException：事务整体回滚，避免"提示导入失败但已留下部分用户"。
    // 行级异常在循环内捕获只用于收集失败明细，见下方 failureMsg。
    @Override
    @Transactional(rollbackFor = Exception.class)
    public String importUser(List<SysUser> userList, Boolean isUpdateSupport, String operName)
    {
        if (StringUtils.isNull(userList) || userList.size() == 0)
        {
            throw new ServiceException("导入用户数据不能为空！");
        }
        int successNum = 0;
        int failureNum = 0;
        StringBuilder successMsg = new StringBuilder();
        StringBuilder failureMsg = new StringBuilder();
        for (SysUser user : userList)
        {
            try
            {
                // 验证是否存在这个用户
                SysUser u = userMapper.selectUserByUserName(user.getUserName());
                if (StringUtils.isNull(u))
                {
                    BeanValidators.validateWithException(validator, user);
                    deptService.checkDeptDataScope(user.getDeptId());
                    // P4-046：一次性随机初始密码（满足 PasswordPolicy），首次登录强制改密
                    String password = PasswordGenerator.generate();
                    user.setPassword(SecurityUtils.encryptPassword(password));
                    user.setPwdChangeRequired("1");
                    user.setCreateBy(operName);
                    userMapper.insertUser(user);
                    successNum++;
                    successMsg.append("<br/>" + successNum + "、账号 " + user.getUserName()
                            + " 导入成功，初始密码：" + password + "（首次登录须修改）");
                }
                else if (isUpdateSupport)
                {
                    BeanValidators.validateWithException(validator, user);
                    checkUserAllowed(u);
                    checkUserDataScope(u.getUserId());
                    deptService.checkDeptDataScope(user.getDeptId());
                    user.setUserId(u.getUserId());
                    user.setDeptId(u.getDeptId());
                    user.setUpdateBy(operName);
                    userMapper.updateUser(user);
                    successNum++;
                    successMsg.append("<br/>" + successNum + "、账号 " + user.getUserName() + " 更新成功");
                }
                else
                {
                    failureNum++;
                    failureMsg.append("<br/>" + failureNum + "、账号 " + user.getUserName() + " 已存在");
                }
            }
            catch (DuplicateKeyException e)
            {
                failureNum++;
                failureMsg.append("<br/>" + failureNum + "、账号 " + user.getUserName()
                        + " 导入失败：" + duplicateUserMessage(e));
                log.warn("导入用户唯一键冲突，账号={}", user.getUserName(), e);
            }
            catch (Exception e)
            {
                failureNum++;
                String msg = "<br/>" + failureNum + "、账号 " + user.getUserName() + " 导入失败：";
                failureMsg.append(msg + e.getMessage());
                log.error(msg, e);
            }
        }
        if (failureNum > 0)
        {
            failureMsg.insert(0, "很抱歉，导入失败！共 " + failureNum + " 条数据处理失败，错误如下：");
            throw new ServiceException(failureMsg.toString());
        }
        else
        {
            successMsg.insert(0, "恭喜您，数据已全部导入成功！共 " + successNum + " 条，数据如下：");
        }
        return successMsg.toString();
    }
}
