package com.bory.sop.controller;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.common.annotation.Log;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.domain.model.LoginUser;
import com.bory.common.core.domain.entity.Role;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.common.utils.SecurityUtils;
import com.bory.sop.domain.SopMaster;
import com.bory.sop.domain.SopMedia;
import com.bory.sop.domain.SopReview;
import com.bory.sop.domain.SopStep;
import com.bory.sop.domain.SopVersion;
import com.bory.sop.domain.dto.SopNewVersionRequest;
import com.bory.sop.domain.dto.SopPublishRequest;
import com.bory.sop.domain.dto.SopResumeRequest;
import com.bory.sop.domain.dto.SopRetireRequest;
import com.bory.sop.domain.dto.SopReviewDecision;
import com.bory.sop.domain.dto.SopSuspendRequest;
import com.bory.sop.domain.dto.SopVersionUpdateRequest;
import com.bory.sop.service.ISopMasterService;
import com.bory.sop.service.ISopReleaseService;
import com.bory.sop.service.ISopReviewService;
import com.bory.sop.service.ISopVersionService;

/**
 * SOP 标准中心主接口（§10.1）：主档 + 版本状态机命令 + 审核 + 发布 + 快照回放。
 * <p>I3：不存在通用状态更新入口——状态迁移只出现在 submit/review/publish/suspend/resume/retire
 * 命令端点，且全部后端二次校验；PUT 仅承接 DRAFT 内容编辑。</p>
 */
@RestController
@RequestMapping("/sop/standard")
public class SopStandardController extends BaseController
{
    private final ISopMasterService masterService;

    private final ISopVersionService versionService;

    private final ISopReviewService reviewService;

    private final ISopReleaseService releaseService;

    public SopStandardController(ISopMasterService masterService, ISopVersionService versionService,
            ISopReviewService reviewService, ISopReleaseService releaseService)
    {
        this.masterService = masterService;
        this.versionService = versionService;
        this.reviewService = reviewService;
        this.releaseService = releaseService;
    }

    // ---------------- 主档 ----------------

    /**
     * SOP 主档分页列表；mes:esop:rule:list 为 ESOP 规则表单（FE-02）SOP 下拉只读别名，
     * sop:print:issue 为 SOP 打印页版本引用只读别名
     */
    @PreAuthorize("@ss.hasPermi('sop:standard:list') or @ss.hasPermi('mes:esop:rule:list') or @ss.hasPermi('sop:print:issue')")
    @GetMapping("/list")
    public TableDataInfo list(SopMaster query,
            @RequestParam(value = "pageNum", defaultValue = "1") int pageNum,
            @RequestParam(value = "pageSize", defaultValue = "10") int pageSize)
    {
        IPage<?> page = masterService.page(query, pageNum, pageSize);
        TableDataInfo table = new TableDataInfo(page.getRecords(), page.getTotal());
        table.setCode(200);
        table.setMsg("查询成功");
        return table;
    }

    @PreAuthorize("@ss.hasPermi('sop:standard:query') or @ss.hasPermi('sop:standard:edit') or @ss.hasPermi('mes:esop:rule:list') or @ss.hasPermi('mes:esop:replay:query')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id)
    {
        return AjaxResult.success(masterService.getInfo(id));
    }

    @PreAuthorize("@ss.hasPermi('sop:standard:add')")
    @Log(title = "SOP主档", businessType = BusinessType.INSERT)
    @PostMapping
    public AjaxResult add(@RequestBody SopMaster master)
    {
        return AjaxResult.success(masterService.create(master, SecurityUtils.getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('sop:standard:edit')")
    @Log(title = "SOP主档", businessType = BusinessType.UPDATE)
    @PutMapping
    public AjaxResult edit(@RequestBody SopMaster master)
    {
        masterService.update(master, SecurityUtils.getUserId());
        return AjaxResult.success();
    }

    /** 主档启停/归档（X10：与版本状态互不表达）。 */
    @PreAuthorize("@ss.hasPermi('sop:standard:edit')")
    @Log(title = "SOP主档状态", businessType = BusinessType.UPDATE)
    @PutMapping("/{id}/status")
    public AjaxResult changeStatus(@PathVariable("id") Long id, @RequestParam("status") String status)
    {
        masterService.changeStatus(id, status, SecurityUtils.getUserId());
        return AjaxResult.success();
    }

    // ---------------- 版本 ----------------

    /**
     * SOP 版本列表；mes:esop:rule:list 为 ESOP 规则表单（FE-02）版本绑定下拉只读别名
     */
    @PreAuthorize("@ss.hasPermi('sop:standard:list') or @ss.hasPermi('mes:esop:rule:list')")
    @GetMapping("/{id}/versions")
    public AjaxResult versions(@PathVariable("id") Long id)
    {
        List<SopVersion> list = versionService.listBySop(id);
        return AjaxResult.success(list);
    }

    @PreAuthorize("@ss.hasPermi('sop:standard:add')")
    @Log(title = "SOP新版本", businessType = BusinessType.INSERT)
    @PostMapping("/{id}/version")
    public AjaxResult createVersion(@PathVariable("id") Long id, @RequestBody SopNewVersionRequest request)
    {
        return AjaxResult.success(versionService.createDraft(id, request, SecurityUtils.getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('sop:standard:query') or @ss.hasPermi('sop:standard:edit') or @ss.hasPermi('sop:standard:approve') or @ss.hasPermi('mes:esop:replay:query')")
    @GetMapping("/version/{versionId}")
    public AjaxResult versionDetail(@PathVariable("versionId") Long versionId)
    {
        return AjaxResult.success(versionService.detail(versionId));
    }

    /** 草稿步骤全量保存（仅 DRAFT，Service 守卫）。 */
    @PreAuthorize("@ss.hasPermi('sop:standard:edit')")
    @Log(title = "SOP步骤", businessType = BusinessType.UPDATE)
    @PutMapping("/version/{versionId}/steps")
    public AjaxResult saveSteps(@PathVariable("versionId") Long versionId, @RequestBody List<SopStep> steps)
    {
        versionService.saveSteps(versionId, steps, SecurityUtils.getUserId());
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('sop:standard:edit')")
    @Log(title = "SOP资料", businessType = BusinessType.UPDATE)
    @PutMapping("/version/{versionId}/medias")
    public AjaxResult saveMedias(@PathVariable("versionId") Long versionId, @RequestBody List<SopMedia> medias)
    {
        versionService.saveMedias(versionId, medias, SecurityUtils.getUserId());
        return AjaxResult.success();
    }

    /** 草稿版本属性（生效/失效时间、变更说明）；送审必填 effective_time 的唯一写入口。 */
    @PreAuthorize("@ss.hasPermi('sop:standard:edit')")
    @Log(title = "SOP版本属性", businessType = BusinessType.UPDATE)
    @PutMapping("/version/{versionId}")
    public AjaxResult updateVersionAttrs(@PathVariable("versionId") Long versionId,
            @RequestBody SopVersionUpdateRequest request)
    {
        versionService.updateVersionAttrs(versionId, request, SecurityUtils.getUserId());
        return AjaxResult.success();
    }

    // ---------------- 状态机命令（I3：无通用状态 UPDATE） ----------------

    @PreAuthorize("@ss.hasPermi('sop:standard:submit')")
    @Log(title = "SOP提交审核", businessType = BusinessType.UPDATE)
    @PostMapping("/{versionId}/submit")
    public AjaxResult submit(@PathVariable("versionId") Long versionId)
    {
        versionService.submit(versionId, SecurityUtils.getUserId());
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('sop:standard:approve')")
    @Log(title = "SOP审核决策", businessType = BusinessType.UPDATE)
    @PostMapping("/{versionId}/review")
    public AjaxResult review(@PathVariable("versionId") Long versionId, @RequestBody SopReviewDecision decision)
    {
        reviewService.decide(versionId, decision, SecurityUtils.getUserId(), currentRoleKeys());
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('sop:standard:publish')")
    @Log(title = "SOP发布", businessType = BusinessType.UPDATE)
    @PostMapping("/{versionId}/publish")
    public AjaxResult publish(@PathVariable("versionId") Long versionId,
            @RequestBody(required = false) SopPublishRequest request)
    {
        return AjaxResult.success(releaseService.publish(versionId, request, SecurityUtils.getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('sop:standard:withdraw')")
    @Log(title = "SOP暂停", businessType = BusinessType.UPDATE)
    @PostMapping("/{versionId}/suspend")
    public AjaxResult suspend(@PathVariable("versionId") Long versionId, @RequestBody SopSuspendRequest request)
    {
        versionService.suspend(versionId, request, SecurityUtils.getUserId());
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('sop:standard:withdraw')")
    @Log(title = "SOP恢复", businessType = BusinessType.UPDATE)
    @PostMapping("/{versionId}/resume")
    public AjaxResult resume(@PathVariable("versionId") Long versionId, @RequestBody SopResumeRequest request)
    {
        versionService.resume(versionId, request, SecurityUtils.getUserId());
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('sop:standard:withdraw')")
    @Log(title = "SOP废止", businessType = BusinessType.UPDATE)
    @PostMapping("/{versionId}/retire")
    public AjaxResult retire(@PathVariable("versionId") Long versionId, @RequestBody SopRetireRequest request)
    {
        versionService.retire(versionId, request, SecurityUtils.getUserId());
        return AjaxResult.success();
    }

    // ---------------- 只读回放 ----------------

    @PreAuthorize("@ss.hasPermi('sop:standard:version') or @ss.hasPermi('mes:esop:replay:query')")
    @GetMapping("/version/{versionId}/content")
    public AjaxResult content(@PathVariable("versionId") Long versionId)
    {
        return AjaxResult.success(versionService.getSnapshot(versionId));
    }

    @PreAuthorize("@ss.hasPermi('sop:standard:query')")
    @GetMapping("/version/{versionId}/reviews")
    public AjaxResult reviews(@PathVariable("versionId") Long versionId)
    {
        List<SopReview> list = reviewService.listByVersion(versionId);
        return AjaxResult.success(list);
    }

    /** 审核人角色集合（服务端解析；前端隐藏不构成安全控制）。 */
    private Set<String> currentRoleKeys()
    {
        Set<String> keys = new HashSet<>();
        try
        {
            LoginUser loginUser = SecurityUtils.getLoginUser();
            if (loginUser.getUser() != null && loginUser.getUser().getRoles() != null)
            {
                for (Role role : loginUser.getUser().getRoles())
                {
                    if (role.getRoleKey() != null && !role.getRoleKey().isBlank())
                    {
                        keys.add(role.getRoleKey());
                    }
                }
            }
        }
        catch (RuntimeException ignored)
        {
            // 无角色上下文时为空集合（阶段仍可用 reviewer_user_id 精确匹配）
        }
        return keys;
    }
}
