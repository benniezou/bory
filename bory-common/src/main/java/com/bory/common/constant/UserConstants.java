package com.bory.common.constant;

import com.bory.common.utils.PasswordPolicy;

/**
 * 用户常量信息
 * 
 * @author bory
 */
public class UserConstants
{
    /**
     * 平台内系统用户的唯一标志
     */
    public static final String SYS_USER = "SYS_USER";

    /** 正常状态 */
    public static final String NORMAL = "0";

    /** 异常状态 */
    public static final String EXCEPTION = "1";

    /** 用户封禁状态 */
    public static final String USER_DISABLE = "1";

    /** 角色正常状态 */
    public static final String ROLE_NORMAL = "0";

    /** 角色封禁状态 */
    public static final String ROLE_DISABLE = "1";

    /** 部门正常状态 */
    public static final String DEPT_NORMAL = "0";

    /** 部门停用状态 */
    public static final String DEPT_DISABLE = "1";

    /** 字典正常状态 */
    public static final String DICT_NORMAL = "0";

    /** 是否为系统默认（是） */
    public static final String YES = "Y";

    /** 是否菜单外链（是） */
    public static final String YES_FRAME = "0";

    /** 是否菜单外链（否） */
    public static final String NO_FRAME = "1";

    /** 菜单类型（目录） */
    public static final String TYPE_DIR = "M";

    /** 菜单类型（菜单） */
    public static final String TYPE_MENU = "C";

    /** 菜单类型（按钮） */
    public static final String TYPE_BUTTON = "F";

    /** Layout组件标识 */
    public final static String LAYOUT = "Layout";
    
    /** ParentView组件标识 */
    public final static String PARENT_VIEW = "ParentView";

    /** InnerLink组件标识 */
    public final static String INNER_LINK = "InnerLink";

    /** 校验是否唯一的返回标识 */
    public final static boolean UNIQUE = true;
    public final static boolean NOT_UNIQUE = false;

    /**
     * 用户名长度限制
     */
    public static final int USERNAME_MIN_LENGTH = 2;
    public static final int USERNAME_MAX_LENGTH = 20;

    /**
     * 密码长度限制（仅用于登录前置校验，BORY-12-0070）
     * <p>
     * 下限故意低于设置侧口径（{@code PasswordPolicy} 最短 8 位）：存量短密码账号
     * 必须仍可登录（登录后经自助改密/管理员重置收紧），否则升级即锁死老账号。
     * 上限直接引用 {@link PasswordPolicy#MAX_LENGTH}，任何设置侧允许的口令长度
     * 都必须能通过登录前置校验，否则设 21-32 位密码成功却下次登录必失败。
     * 新建/重置/改密入口一律走 PasswordPolicy，不使用本常量。
     * </p>
     */
    public static final int PASSWORD_MIN_LENGTH = 5;
    public static final int PASSWORD_MAX_LENGTH = PasswordPolicy.MAX_LENGTH;
}
