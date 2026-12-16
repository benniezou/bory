package com.bory.web.controller.monitor.ops;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import com.bory.common.annotation.Log;
import com.bory.common.constant.CacheConstants;
import com.bory.common.constant.HttpStatus;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.domain.model.LoginUser;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.core.redis.RedisCache;
import com.bory.common.enums.BusinessType;
import com.bory.common.utils.StringUtils;
import com.bory.system.domain.SysUserOnline;
import com.bory.system.service.ISysUserOnlineService;

/**
 * 在线用户监控
 * 
 * @author bory
 */
@RestController
@RequestMapping("/monitor/online")
public class SysUserOnlineController extends BaseController
{
    /** 在线会话默认每页条数 */
    private static final int DEFAULT_PAGE_SIZE = 10;
    /** 每页最多条数，防止管理面一次拉全量 */
    private static final int MAX_PAGE_SIZE = 100;
    /** 单次扫描的会话键上限，控制大键空间下的内存开销 */
    private static final int MAX_SCANNED_TOKENS = 10000;

    @Autowired
    private ISysUserOnlineService userOnlineService;

    @Autowired
    private RedisCache redisCache;

    @PreAuthorize("@ss.hasPermi('monitor:online:list')")
    @GetMapping("/list")
    public TableDataInfo list(String ipaddr, String userName,
            @RequestParam(value = "pageNum", defaultValue = "1") Integer pageNum,
            @RequestParam(value = "pageSize", defaultValue = "10") Integer pageSize)
    {
        int currentPage = pageNum == null || pageNum < 1 ? 1 : pageNum;
        int pageLimit = pageSize == null || pageSize < 1 ? DEFAULT_PAGE_SIZE : Math.min(pageSize, MAX_PAGE_SIZE);

        List<String> keys = new ArrayList<>(redisCache.scanKeys(CacheConstants.LOGIN_TOKEN_KEY + "*"));
        boolean truncated = keys.size() > MAX_SCANNED_TOKENS;
        if (truncated)
        {
            keys = new ArrayList<>(keys.subList(0, MAX_SCANNED_TOKENS));
        }
        Collections.reverse(keys);

        List<SysUserOnline> rows = new ArrayList<>();
        if (StringUtils.isEmpty(ipaddr) && StringUtils.isEmpty(userName))
        {
            int from = (int) Math.min((long) (currentPage - 1) * pageLimit, keys.size());
            int to = Math.min(from + pageLimit, keys.size());
            for (String key : keys.subList(from, to))
            {
                LoginUser user = redisCache.getCacheObject(key);
                if (user != null)
                {
                    rows.add(userOnlineService.loginUserToUserOnline(user));
                }
            }
            return pageResult(rows, keys.size(), truncated);
        }

        List<SysUserOnline> matched = new ArrayList<>();
        for (String key : keys)
        {
            LoginUser user = redisCache.getCacheObject(key);
            if (user == null)
            {
                continue;
            }
            SysUserOnline online;
            if (StringUtils.isNotEmpty(ipaddr) && StringUtils.isNotEmpty(userName))
            {
                online = userOnlineService.selectOnlineByInfo(ipaddr, userName, user);
            }
            else if (StringUtils.isNotEmpty(ipaddr))
            {
                online = userOnlineService.selectOnlineByIpaddr(ipaddr, user);
            }
            else if (StringUtils.isNotNull(user.getUser()))
            {
                online = userOnlineService.selectOnlineByUserName(userName, user);
            }
            else
            {
                online = userOnlineService.loginUserToUserOnline(user);
            }
            if (online != null)
            {
                matched.add(online);
            }
        }
        int from = (int) Math.min((long) (currentPage - 1) * pageLimit, matched.size());
        int to = Math.min(from + pageLimit, matched.size());
        return pageResult(new ArrayList<>(matched.subList(from, to)), matched.size(), truncated);
    }

    private TableDataInfo pageResult(List<?> rows, long total, boolean truncated)
    {
        TableDataInfo rspData = new TableDataInfo(rows, total);
        rspData.setCode(HttpStatus.SUCCESS);
        rspData.setMsg(truncated ? "查询成功（仅扫描前 " + MAX_SCANNED_TOKENS + " 个会话）" : "查询成功");
        return rspData;
    }

    /**
     * 强退用户
     */
    @PreAuthorize("@ss.hasPermi('monitor:online:forceLogout')")
    @Log(title = "在线用户", businessType = BusinessType.FORCE)
    @DeleteMapping("/{tokenId}")
    public AjaxResult forceLogout(@PathVariable String tokenId)
    {
        redisCache.deleteObject(CacheConstants.LOGIN_TOKEN_KEY + tokenId);
        return success();
    }
}
