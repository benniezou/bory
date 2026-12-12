package com.bory.print.service.impl;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Date;
import java.util.HexFormat;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.constant.HttpStatus;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.SecurityUtils;
import com.bory.common.utils.StringUtils;
import com.bory.print.config.PrintProperties;
import com.bory.print.domain.PrintAgent;
import com.bory.print.mapper.PrintAgentMapper;
import com.bory.print.service.IPrintAgentService;

/**
 * 打印代理注册 服务实现（一机一令，BORY-12-0325）
 *
 * <p>令牌为 SecureRandom 32 字节 hex（64 字符），只在注册/重置响应中一次性下发，
 * 库内仅存 SHA-256 摘要；鉴权时按 agentCode 定位代理后以摘要常量时间比对，
 * 天然实现 agentCode 与令牌强绑定。通道开关取 bory.print.agent-enabled，默认关闭。</p>
 *
 * @author bory
 */
@Service
public class PrintAgentServiceImpl implements IPrintAgentService
{
    private static final Logger log = LoggerFactory.getLogger(PrintAgentServiceImpl.class);

    /** 令牌随机源与摘要共用 */
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    /** 令牌字节长度（hex 后为 64 字符） */
    private static final int TOKEN_BYTES = 32;

    @Autowired
    private PrintAgentMapper printAgentMapper;

    @Autowired
    private PrintProperties printProperties;

    @Override
    public IPage<PrintAgent> selectAgentPage(Page<PrintAgent> page, PrintAgent query)
    {
        LambdaQueryWrapper<PrintAgent> wrapper = new LambdaQueryWrapper<>();
        wrapper.like(StringUtils.isNotEmpty(query.getAgentCode()), PrintAgent::getAgentCode, query.getAgentCode());
        wrapper.like(StringUtils.isNotEmpty(query.getAgentName()), PrintAgent::getAgentName, query.getAgentName());
        wrapper.eq(StringUtils.isNotEmpty(query.getStatus()), PrintAgent::getStatus, query.getStatus());
        wrapper.orderByDesc(PrintAgent::getId);
        return printAgentMapper.selectPage(page, wrapper);
    }

    @Override
    public PrintAgent selectAgentByCode(String agentCode)
    {
        LambdaQueryWrapper<PrintAgent> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PrintAgent::getAgentCode, agentCode).last("LIMIT 1");
        return printAgentMapper.selectOne(wrapper);
    }

    @Override
    public PrintAgent selectAgentById(Long id)
    {
        return printAgentMapper.selectById(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String registerAgent(PrintAgent agent)
    {
        if (agent == null || StringUtils.isEmpty(agent.getAgentCode()))
        {
            throw new ServiceException("代理编码不能为空");
        }
        if (StringUtils.isEmpty(agent.getAgentName()))
        {
            throw new ServiceException("代理名称不能为空");
        }
        agent.setAgentCode(agent.getAgentCode().trim());
        if (selectAgentByCode(agent.getAgentCode()) != null)
        {
            throw new ServiceException("代理编码「" + agent.getAgentCode() + "」已存在");
        }
        String token = newToken();
        agent.setId(null);
        agent.setTokenHash(sha256Hex(token));
        agent.setTokenIssueTime(new Date());
        agent.setStatus(PrintAgent.STATUS_NORMAL);
        agent.setDelFlag(0);
        agent.setCreateBy(SecurityUtils.getUsername());
        agent.setUpdateBy(SecurityUtils.getUsername());
        printAgentMapper.insert(agent);
        return token;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int updateAgent(PrintAgent agent)
    {
        PrintAgent existing = requireAgent(agent == null ? null : agent.getId());
        if (StringUtils.isNotEmpty(agent.getAgentCode())
                && !agent.getAgentCode().trim().equals(existing.getAgentCode()))
        {
            throw new ServiceException("代理编码不可修改");
        }
        if (StringUtils.isNotEmpty(agent.getAgentName()))
        {
            existing.setAgentName(agent.getAgentName());
        }
        if (StringUtils.isNotEmpty(agent.getStatus()))
        {
            assertStatusLegal(agent.getStatus());
            existing.setStatus(agent.getStatus());
        }
        if (agent.getRemark() != null)
        {
            existing.setRemark(agent.getRemark());
        }
        existing.setUpdateBy(SecurityUtils.getUsername());
        existing.setGmtModified(new Date());
        return printAgentMapper.updateById(existing);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String resetToken(Long id)
    {
        PrintAgent existing = requireAgent(id);
        if (PrintAgent.STATUS_REVOKED.equals(existing.getStatus()))
        {
            throw new ServiceException("代理已吊销，请先恢复状态再重置令牌");
        }
        String token = newToken();
        existing.setTokenHash(sha256Hex(token));
        existing.setTokenIssueTime(new Date());
        existing.setUpdateBy(SecurityUtils.getUsername());
        existing.setGmtModified(new Date());
        printAgentMapper.updateById(existing);
        return token;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int revokeAgent(Long id)
    {
        PrintAgent existing = requireAgent(id);
        existing.setStatus(PrintAgent.STATUS_REVOKED);
        existing.setUpdateBy(SecurityUtils.getUsername());
        existing.setGmtModified(new Date());
        return printAgentMapper.updateById(existing);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int deleteAgent(Long[] ids)
    {
        int rows = 0;
        for (Long id : ids)
        {
            requireAgent(id);
            rows += printAgentMapper.deleteById(id);
        }
        return rows;
    }

    @Override
    public PrintAgent authenticate(String agentCode, String rawToken)
    {
        if (!printProperties.isAgentEnabled())
        {
            throw new ServiceException("打印代理通道未启用（bory.print.agent-enabled=false）", HttpStatus.FORBIDDEN);
        }
        if (StringUtils.isEmpty(agentCode) || StringUtils.isEmpty(rawToken))
        {
            throw new ServiceException("打印代理令牌无效", HttpStatus.FORBIDDEN);
        }
        PrintAgent agent = selectAgentByCode(agentCode);
        if (agent == null || !agentCode.equals(agent.getAgentCode()) || StringUtils.isEmpty(agent.getTokenHash())
                || !constantTimeEquals(agent.getTokenHash(), sha256Hex(rawToken)))
        {
            log.warn("打印代理鉴权失败（编码未注册或令牌不匹配），agentCode={}", agentCode);
            throw new ServiceException("打印代理令牌无效", HttpStatus.FORBIDDEN);
        }
        if (!PrintAgent.STATUS_NORMAL.equals(agent.getStatus()))
        {
            log.warn("打印代理已吊销，请求被拒绝，agentCode={}", agentCode);
            throw new ServiceException("打印代理已吊销", HttpStatus.FORBIDDEN);
        }
        touchActive(agent);
        return agent;
    }

    /**
     * 鉴权通过后回填最近活动时间（失败不影响主流程）
     */
    private void touchActive(PrintAgent agent)
    {
        try
        {
            PrintAgent patch = new PrintAgent();
            patch.setId(agent.getId());
            patch.setLastActiveTime(new Date());
            printAgentMapper.updateById(patch);
        }
        catch (Exception e)
        {
            log.debug("打印代理活动时间回填失败，agentCode={}", agent.getAgentCode(), e);
        }
    }

    private void assertStatusLegal(String status)
    {
        if (!PrintAgent.STATUS_NORMAL.equals(status) && !PrintAgent.STATUS_REVOKED.equals(status))
        {
            throw new ServiceException("代理状态取值非法：" + status);
        }
    }

    private PrintAgent requireAgent(Long id)
    {
        if (id == null)
        {
            throw new ServiceException("代理ID不能为空");
        }
        PrintAgent agent = printAgentMapper.selectById(id);
        if (agent == null)
        {
            throw new ServiceException("打印代理不存在或已删除");
        }
        return agent;
    }

    private static String newToken()
    {
        byte[] bytes = new byte[TOKEN_BYTES];
        SECURE_RANDOM.nextBytes(bytes);
        return HexFormat.of().formatHex(bytes);
    }

    private static String sha256Hex(String raw)
    {
        try
        {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(raw.getBytes(StandardCharsets.UTF_8)));
        }
        catch (Exception e)
        {
            throw new IllegalStateException("SHA-256 不可用", e);
        }
    }

    private static boolean constantTimeEquals(String expectedHex, String actualHex)
    {
        return MessageDigest.isEqual(expectedHex.getBytes(StandardCharsets.UTF_8),
                actualHex.getBytes(StandardCharsets.UTF_8));
    }
}
