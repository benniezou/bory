package com.bory.print.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.print.domain.PrintAgent;

/**
 * 打印代理注册 服务层（一机一令，BORY-12-0325）
 *
 * @author bory
 */
public interface IPrintAgentService
{
    /**
     * 分页查询代理注册记录（不含令牌摘要）
     */
    IPage<PrintAgent> selectAgentPage(Page<PrintAgent> page, PrintAgent query);

    /**
     * 按编码查询
     */
    PrintAgent selectAgentByCode(String agentCode);

    /**
     * 按主键查询
     */
    PrintAgent selectAgentById(Long id);

    /**
     * 注册代理并随机发号，返回一次性明文令牌（库内只存 SHA-256 摘要）
     */
    String registerAgent(PrintAgent agent);

    /**
     * 修改代理（编码不可改；可改名称、状态、备注，不可直接改令牌）
     */
    int updateAgent(PrintAgent agent);

    /**
     * 重新发号：旧令牌立即失效，返回一次性新明文令牌；已吊销的代理须先恢复状态
     */
    String resetToken(Long id);

    /**
     * 吊销代理令牌（status 置 1，通道请求随即 403）
     */
    int revokeAgent(Long id);

    /**
     * 删除代理注册（逻辑删除）
     */
    int deleteAgent(Long[] ids);

    /**
     * 代理通道鉴权：显式开关（bory.print.agent-enabled）必须打开，且令牌所属代理
     * 存在、状态正常、agentCode 与令牌绑定一致；通过后回填最近活动时间。
     * 任一条件不满足抛 403 ServiceException。
     */
    PrintAgent authenticate(String agentCode, String rawToken);
}
