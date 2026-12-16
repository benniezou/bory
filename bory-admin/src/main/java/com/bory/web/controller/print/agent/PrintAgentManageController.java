package com.bory.web.controller.print.agent;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.print.domain.PrintAgent;
import com.bory.print.service.IPrintAgentService;

/**
 * 打印代理注册 控制器（一机一令，BORY-12-0325）
 *
 * <p>管理端需登录鉴权，路径刻意避开匿名代理通道 /print/agent/**；
 * 令牌明文只在注册/重置响应中出现一次，库内仅存 SHA-256 摘要。</p>
 *
 * @author bory
 */
@RestController
@RequestMapping("/print/agent-manage")
public class PrintAgentManageController extends BaseController
{
    @Autowired
    private IPrintAgentService printAgentService;

    /**
     * 查询代理注册列表（分页）
     */
    @PreAuthorize("@ss.hasPermi('print:agent:list')")
    @GetMapping("/list")
    public TableDataInfo list(PrintAgent query)
    {
        return getDataTable(printAgentService.selectAgentPage(startPage(), query));
    }

    /**
     * 代理注册详情（不含令牌摘要）
     */
    @PreAuthorize("@ss.hasPermi('print:agent:query')")
    @GetMapping("/{id}")
    public AjaxResult getInfo(@PathVariable Long id)
    {
        return success(printAgentService.selectAgentById(id));
    }

    /**
     * 注册代理并一次性下发明文令牌
     */
    @PreAuthorize("@ss.hasPermi('print:agent:add')")
    @Log(title = "打印代理", businessType = BusinessType.INSERT)
    @RepeatSubmit(interval = 5000, message = "打印代理正在保存，请勿重复提交")
    @PostMapping
    public AjaxResult add(@RequestBody PrintAgent agent)
    {
        String token = printAgentService.registerAgent(agent);
        return success().put("data", agent).put("token", token);
    }

    /**
     * 修改代理（名称/状态/备注，编码与令牌不可直接改）
     */
    @PreAuthorize("@ss.hasPermi('print:agent:edit')")
    @Log(title = "打印代理", businessType = BusinessType.UPDATE)
    @PutMapping
    public AjaxResult edit(@RequestBody PrintAgent agent)
    {
        return toAjax(printAgentService.updateAgent(agent));
    }

    /**
     * 重新发号（旧令牌立即失效，一次性下发新明文令牌）
     */
    @PreAuthorize("@ss.hasPermi('print:agent:reset')")
    @Log(title = "打印代理重置令牌", businessType = BusinessType.UPDATE)
    @RepeatSubmit(interval = 5000, message = "令牌重置处理中，请勿重复提交")
    @PostMapping("/reset/{id}")
    public AjaxResult resetToken(@PathVariable Long id)
    {
        return success().put("token", printAgentService.resetToken(id));
    }

    /**
     * 吊销代理令牌（通道请求随即 403）
     */
    @PreAuthorize("@ss.hasPermi('print:agent:reset')")
    @Log(title = "打印代理吊销", businessType = BusinessType.UPDATE)
    @PutMapping("/revoke/{id}")
    public AjaxResult revoke(@PathVariable Long id)
    {
        return toAjax(printAgentService.revokeAgent(id));
    }

    /**
     * 删除代理注册
     */
    @PreAuthorize("@ss.hasPermi('print:agent:remove')")
    @Log(title = "打印代理", businessType = BusinessType.DELETE)
    @DeleteMapping("/{ids}")
    public AjaxResult remove(@PathVariable Long[] ids)
    {
        return toAjax(printAgentService.deleteAgent(ids));
    }
}
