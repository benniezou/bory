package com.bory.gad.vendor.gateway;

import com.bory.gad.vendor.service.VendorDataScope;

/**
 * 当前登录用户的数据权限端口。
 *
 * <p>规格稿里的 {@code VendorDataPermission} 就是它，改名为 Gateway
 * 是为了和仓库其他跨模块/跨层边界统一（officesite 也是 Gateway + ObjectProvider）。
 *
 * <p><b>实现方必须是平台权限模块</b>：GAD 不能自己算公司范围，也不能从 token 里猜。
 * 当前源码树里没有这个能力（{@code SecurityUtils} 只确认到 getUserId），
 * 所以查询服务用 ObjectProvider 取：
 * <ul>
 *   <li>取不到实现：只允许调用方显式指定的那一个 companyId（收窄，不是放行）；</li>
 *   <li>取到实现：以其返回的范围为准，与显式 companyId 取交集。</li>
 * </ul>
 *
 * <p>返回 {@link VendorDataScope#all()} 等价于「全公司可见」，
 * 这必须由平台权限数据决定（DATA_SCOPE=ALL），不能由前端参数决定。
 */
public interface DataPermissionGateway {

    /**
     * @return 永不为 null；无任何权限时返回空范围
     */
    VendorDataScope getDataScope(Long userId);

    /**
     * 是否允许查看税号、联系人手机号等敏感字段。
     */
    boolean canReadSensitiveFields(Long userId);
}
