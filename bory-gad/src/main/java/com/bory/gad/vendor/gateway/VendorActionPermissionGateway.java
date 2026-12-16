package com.bory.gad.vendor.gateway;

import java.util.Set;

/**
 * 动作权限查询端口。
 *
 * <p>为什么不在 Service 里直接写 `@ss.hasPermi`：那是一个 SpEL 表达式，
 * 只能在 Controller 的 `@PreAuthorize` 上求值。详情页要告诉前端
 * 「这个按钮你有没有权限」，服务层必须能主动问一次。
 *
 * <p>实现由平台权限模块提供（RuoYi 的 `PermissionService` / 用户权限集合）。
 * 没有实现时调用方按「无权限」处理：按钮全部置灰，而不是全部放开。
 */
public interface VendorActionPermissionGateway {

    /**
     * @return 当前用户已授予的服务商动作权限码集合（例如 `gad:base:provider:activate`）
     */
    Set<String> grantedActionPermissions(Long userId);
}
