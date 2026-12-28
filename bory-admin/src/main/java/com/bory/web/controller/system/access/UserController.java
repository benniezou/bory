package com.bory.web.controller.system.access;

import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import jakarta.servlet.http.HttpServletResponse;
import org.apache.commons.lang3.ArrayUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import com.bory.common.annotation.Log;
import com.bory.common.annotation.RateLimiter;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.core.domain.entity.Dept;
import com.bory.common.core.domain.entity.Role;
import com.bory.common.core.domain.entity.User;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.common.enums.LimitType;
import com.bory.common.enums.UserStatus;
import com.bory.common.utils.PasswordPolicy;
import com.bory.common.utils.SecurityUtils;
import com.bory.common.utils.StringUtils;
import com.bory.common.utils.poi.ExcelUtil;
import com.bory.framework.web.service.TokenService;
import com.bory.system.service.IDeptService;
import com.bory.system.service.IConfigService;
import com.bory.system.service.IPostService;
import com.bory.system.service.IRoleService;
import com.bory.system.service.IUserService;

/**
 * 用户信息
 * 
 * @author bory
 */
@RestController
@RequestMapping("/system/user")
public class UserController extends BaseController
{
    @Autowired
    private IUserService userService;

    @Autowired
    private IRoleService roleService;

    @Autowired
    private IDeptService deptService;

    @Autowired
    private IPostService postService;

    @Autowired
    private IConfigService configService;

    @Autowired
    private TokenService tokenService;

    /**
     * 获取用户列表
     */
    @PreAuthorize("@ss.hasPermi('system:user:list')")
    @GetMapping("/list")
    public TableDataInfo list(User user)
    {
        Page<User> page = startPage();
        return getDataTable(userService.selectUserPage(page, user));
    }

    /**
     * 用户下拉选项（只返回最小字段；sop:standard:list/sop:print:issue 为 SOP 页面选择器只读别名，
     * mes:esop:exception:add/assign 为 ESOP 异常处理人选择器只读别名，不扩展到用户管理端点）
     */
    @PreAuthorize("@ss.hasPermi('system:user:list') or @ss.hasPermi('sop:standard:list') or @ss.hasPermi('sop:print:issue') or @ss.hasPermi('mes:esop:exception:add') or @ss.hasPermi('mes:esop:exception:assign')")
    @GetMapping("/options")
    public TableDataInfo options(
            @RequestParam(value = "userName", required = false) String userName,
            @RequestParam(value = "pageNum", defaultValue = "1") int pageNum,
            @RequestParam(value = "pageSize", defaultValue = "200") int pageSize)
    {
        User query = new User();
        if (StringUtils.isNotEmpty(userName))
        {
            query.setUserName(userName.trim());
        }
        int safePageNum = Math.max(1, pageNum);
        int safePageSize = Math.max(1, Math.min(pageSize, 500));
        IPage<User> page = userService.selectUserPage(new Page<>(safePageNum, safePageSize), query);
        List<UserOption> rows = page.getRecords().stream().map(UserOption::from).collect(Collectors.toList());
        TableDataInfo table = new TableDataInfo(rows, page.getTotal());
        table.setCode(200);
        table.setMsg("查询成功");
        return table;
    }

    /** 用户下拉最小字段集（不返回手机号/邮箱/密码等敏感或管理字段）。 */
    public static class UserOption
    {
        private final Long userId;
        private final String userName;
        private final String cnName;
        private final String jobCode;
        private final Long deptId;

        private UserOption(Long userId, String userName, String cnName, String jobCode, Long deptId)
        {
            this.userId = userId;
            this.userName = userName;
            this.cnName = cnName;
            this.jobCode = jobCode;
            this.deptId = deptId;
        }

        static UserOption from(User user)
        {
            return new UserOption(user.getUserId(), user.getUserName(), user.getCnName(),
                    user.getJobCode(), user.getDeptId());
        }

        public Long getUserId()
        {
            return userId;
        }

        public String getUserName()
        {
            return userName;
        }

        public String getCnName()
        {
            return cnName;
        }

        public String getJobCode()
        {
            return jobCode;
        }

        public Long getDeptId()
        {
            return deptId;
        }
    }

    @Log(title = "用户管理", businessType = BusinessType.EXPORT)
    @PreAuthorize("@ss.hasPermi('system:user:export')")
    @RateLimiter(time = 60, count = 10, limitType = LimitType.IP)
    @PostMapping("/export")
    public void export(HttpServletResponse response, User user)
    {
        List<User> list = userService.selectUserList(user);
        ExcelUtil<User> util = new ExcelUtil<User>(User.class);
        util.exportExcel(response, list, "用户数据");
    }

    @Log(title = "用户管理", businessType = BusinessType.IMPORT)
    @PreAuthorize("@ss.hasPermi('system:user:import')")
    @PostMapping("/importData")
    public AjaxResult importData(MultipartFile file, boolean updateSupport) throws Exception
    {
        ExcelUtil<User> util = new ExcelUtil<User>(User.class);
        List<User> userList = util.importExcel(file.getInputStream());
        String operName = getUsername();
        String message = userService.importUser(userList, updateSupport, operName);
        return success(message);
    }

    @PostMapping("/importTemplate")
    public void importTemplate(HttpServletResponse response)
    {
        ExcelUtil<User> util = new ExcelUtil<User>(User.class);
        util.importTemplateExcel(response, "用户数据");
    }

    /**
     * 根据用户编号获取详细信息
     */
    @PreAuthorize("@ss.hasPermi('system:user:query')")
    @GetMapping(value = { "/", "/{userId}" })
    public AjaxResult getInfo(@PathVariable(value = "userId", required = false) Long userId)
    {
        AjaxResult ajax = AjaxResult.success();
        if (StringUtils.isNotNull(userId))
        {
            userService.checkUserDataScope(userId);
            User sysUser = userService.selectUserById(userId);
            ajax.put(AjaxResult.DATA_TAG, sysUser);
            ajax.put("postIds", postService.selectPostListByUserId(userId));
            ajax.put("roleIds", sysUser.getRoles().stream().map(Role::getRoleId).collect(Collectors.toList()));
        }
        List<Role> roles = roleService.selectRoleAll();
        ajax.put("roles", SecurityUtils.isAdmin(userId) ? roles : roles.stream().filter(r -> !r.isAdmin()).collect(Collectors.toList()));
        ajax.put("posts", postService.selectPostAll());
        return ajax;
    }

    /**
     * 新增用户
     */
    @PreAuthorize("@ss.hasPermi('system:user:add')")
    @Log(title = "用户管理", businessType = BusinessType.INSERT)
    @RepeatSubmit(interval = 5000, message = "用户正在保存，请勿重复提交")
    @PostMapping
    public AjaxResult add(@Validated @RequestBody User user)
    {
        String passwordError = PasswordPolicy.check(user.getPassword(), configService.selectPasswordComplexityEnabled());
        if (passwordError != null)
        {
            return error(passwordError);
        }
        deptService.checkDeptDataScope(user.getDeptId());
        roleService.checkRoleDataScope(user.getRoleIds());
        if (!userService.checkUserNameUnique(user))
        {
            return AjaxResult.error(409, "新增用户'" + user.getUserName() + "'失败，登录账号已存在");
        }
        else if (StringUtils.isNotEmpty(user.getPhoneNumber()) && !userService.checkPhoneUnique(user))
        {
            return error("新增用户'" + user.getUserName() + "'失败，手机号码已存在");
        }
        else if (StringUtils.isNotEmpty(user.getEmail()) && !userService.checkEmailUnique(user))
        {
            return error("新增用户'" + user.getUserName() + "'失败，邮箱账号已存在");
        }
        else if (StringUtils.isNotEmpty(user.getJobCode()) && !userService.checkJobCodeUnique(user))
        {
            return error("新增用户'" + user.getUserName() + "'失败，用户工号已存在");
        }
        user.setCreateBy(getUsername());
        user.setPassword(SecurityUtils.encryptPassword(user.getPassword()));
        int rows = userService.insertUser(user);
        // 记录初始密码散列，供后续改密的历史比对使用（BORY-12-0070；历史校验关闭时空操作）
        userService.recordPasswordHistory(user.getUserId(), user.getPassword());
        return toAjax(rows);
    }

    /**
     * 修改用户
     */
    @PreAuthorize("@ss.hasPermi('system:user:edit')")
    @Log(title = "用户管理", businessType = BusinessType.UPDATE)
    @PutMapping
    public AjaxResult edit(@Validated @RequestBody User user)
    {
        userService.checkUserAllowed(user);
        userService.checkUserDataScope(user.getUserId());
        deptService.checkDeptDataScope(user.getDeptId());
        roleService.checkRoleDataScope(user.getRoleIds());
        if (!userService.checkUserNameUnique(user))
        {
            return AjaxResult.error(409, "修改用户'" + user.getUserName() + "'失败，登录账号已存在");
        }
        else if (StringUtils.isNotEmpty(user.getPhoneNumber()) && !userService.checkPhoneUnique(user))
        {
            return error("修改用户'" + user.getUserName() + "'失败，手机号码已存在");
        }
        else if (StringUtils.isNotEmpty(user.getEmail()) && !userService.checkEmailUnique(user))
        {
            return error("修改用户'" + user.getUserName() + "'失败，邮箱账号已存在");
        }
        else if (StringUtils.isNotEmpty(user.getJobCode()) && !userService.checkJobCodeUnique(user))
        {
            return error("修改用户'" + user.getUserName() + "'失败，用户工号已存在");
        }
        user.setUpdateBy(getUsername());
        // 修改接口不承载改密语义：置空请求体口令，防止绕过 PasswordPolicy 向 password 列直写未散列明文（BORY-12-0070）。
        // 改密入口只有两个：管理员 resetPwd 与自助 updatePwd。
        user.setPassword(null);
        User existing = userService.selectUserById(user.getUserId());
        // 修改接口同样可写入停用状态（updateUser 动态 SQL 含 status），停用须吊销会话，避免绕过 changeStatus 的吊销路径
        if (UserStatus.DISABLE.getCode().equals(user.getStatus()) || securityContextChanged(existing, user))
        {
            tokenService.delLoginUserByUserId(user.getUserId());
        }
        return toAjax(userService.updateUser(user));
    }

    /**
     * 删除用户
     */
    @PreAuthorize("@ss.hasPermi('system:user:remove')")
    @Log(title = "用户管理", businessType = BusinessType.DELETE)
    @DeleteMapping("/{userIds}")
    public AjaxResult remove(@PathVariable Long[] userIds)
    {
        if (ArrayUtils.contains(userIds, getUserId()))
        {
            return error("当前用户不能删除");
        }
        for (Long userId : userIds)
        {
            tokenService.delLoginUserByUserId(userId);
        }
        return toAjax(userService.deleteUserByIds(userIds));
    }

    /**
     * 重置密码
     */
    @PreAuthorize("@ss.hasPermi('system:user:resetPwd')")
    @Log(title = "用户管理", businessType = BusinessType.UPDATE)
    @PutMapping("/resetPwd")
    public AjaxResult resetPwd(@RequestBody User user)
    {
        userService.checkUserAllowed(user);
        userService.checkUserDataScope(user.getUserId());
        String passwordError = PasswordPolicy.check(user.getPassword(), configService.selectPasswordComplexityEnabled());
        if (passwordError != null)
        {
            return error(passwordError);
        }
        // 历史 N 次重复校验须在吊销会话之前，避免弱化失败仍踢人（BORY-12-0070）
        String historyError = userService.checkPasswordHistory(user.getUserId(), user.getPassword());
        if (historyError != null)
        {
            return error(historyError);
        }
        user.setPassword(SecurityUtils.encryptPassword(user.getPassword()));
        user.setUpdateBy(getUsername());
        tokenService.delLoginUserByUserId(user.getUserId());
        int rows = userService.resetPwd(user);
        if (rows > 0)
        {
            userService.recordPasswordHistory(user.getUserId(), user.getPassword());
        }
        return toAjax(rows);
    }

    /**
     * 状态修改
     */
    @PreAuthorize("@ss.hasPermi('system:user:edit')")
    @Log(title = "用户管理", businessType = BusinessType.UPDATE)
    @PutMapping("/changeStatus")
    public AjaxResult changeStatus(@RequestBody User user)
    {
        userService.checkUserAllowed(user);
        userService.checkUserDataScope(user.getUserId());
        user.setUpdateBy(getUsername());
        if (UserStatus.DISABLE.getCode().equals(user.getStatus()))
        {
            tokenService.delLoginUserByUserId(user.getUserId());
        }
        return toAjax(userService.updateUserStatus(user));
    }

    /**
     * 根据用户编号获取授权角色
     */
    @PreAuthorize("@ss.hasPermi('system:user:query')")
    @GetMapping("/authRole/{userId}")
    public AjaxResult authRole(@PathVariable("userId") Long userId)
    {
        AjaxResult ajax = AjaxResult.success();
        User user = userService.selectUserById(userId);
        List<Role> roles = roleService.selectRolesByUserId(userId);
        ajax.put("user", user);
        ajax.put("roles", SecurityUtils.isAdmin(userId) ? roles : roles.stream().filter(r -> !r.isAdmin()).collect(Collectors.toList()));
        return ajax;
    }

    /**
     * 用户授权角色
     */
    @PreAuthorize("@ss.hasPermi('system:user:edit')")
    @Log(title = "用户管理", businessType = BusinessType.GRANT)
    @PutMapping("/authRole")
    public AjaxResult insertAuthRole(Long userId, Long[] roleIds)
    {
        userService.checkUserDataScope(userId);
        roleService.checkRoleDataScope(roleIds);
        userService.insertUserAuth(userId, roleIds);
        tokenService.delLoginUserByUserId(userId);
        return success();
    }

    private boolean securityContextChanged(User existing, User update)
    {
        if (existing == null)
        {
            return update.getRoleIds() != null || update.getDeptId() != null;
        }
        if (update.getDeptId() != null && !update.getDeptId().equals(existing.getDeptId()))
        {
            return true;
        }
        if (update.getRoleIds() == null)
        {
            return false;
        }
        Set<Long> oldRoleIds = new HashSet<>();
        if (existing.getRoles() != null)
        {
            for (Role role : existing.getRoles())
            {
                if (role != null && role.getRoleId() != null)
                {
                    oldRoleIds.add(role.getRoleId());
                }
            }
        }
        Set<Long> newRoleIds = new HashSet<>(Arrays.asList(update.getRoleIds()));
        newRoleIds.remove(null);
        return !oldRoleIds.equals(newRoleIds);
    }

    /**
     * 获取部门树列表
     */
    @PreAuthorize("@ss.hasPermi('system:user:list')")
    @GetMapping("/deptTree")
    public AjaxResult deptTree(Dept dept)
    {
        return success(deptService.selectDeptTreeList(dept));
    }
}
