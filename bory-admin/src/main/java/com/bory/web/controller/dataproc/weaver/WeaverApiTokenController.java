package com.bory.web.controller.dataproc.weaver;

import jakarta.validation.Valid;

import com.bory.common.annotation.Log;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.weaver.domain.WeaverApiToken;
import com.bory.weaver.service.IWeaverApiTokenService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

/**
 * 泛微接口令牌登记（bory-weaver，表 weaver_api_token）。
 *
 * <p>本轮只做登记与展示：不发起对接调用、不刷新令牌、不做加密存储改造，
 * 令牌列不加掩码与脱敏（脱敏策略待定）。权限串一律写字面量，
 * 雪花 ID 出参转字符串，避免 JS 第 16 位之后丢精度。
 * {@code code} 由服务层从 corp_code:app_key 派生，这里不接收前端值。</p>
 *
 * @author bory
 */
@RestController
@RequestMapping("/weaver/apiToken")
public class WeaverApiTokenController extends BaseController
{
    private static final String TITLE = "接口令牌登记";

    @Autowired
    private IWeaverApiTokenService weaverApiTokenService;

    /** 分页列表 */
    @PreAuthorize("@ss.hasPermi('weaver:apiToken:list')")
    @GetMapping("/list")
    public TableDataInfo list(WeaverApiToken query)
    {
        return getDataTable(weaverApiTokenService.selectPage(startPage(), query));
    }

    /** 单条详情 */
    @PreAuthorize("@ss.hasPermi('weaver:apiToken:query')")
    @GetMapping("/{id}")
    public AjaxResult getInfo(@PathVariable("id") Long id)
    {
        return success(weaverApiTokenService.selectById(id));
    }

    /** 按租户唯一标识取登记（跨模块契约 01 第三节承诺的读法） */
    @PreAuthorize("@ss.hasPermi('weaver:apiToken:query')")
    @GetMapping("/byCode")
    public AjaxResult getByCode(@RequestParam("code") String code)
    {
        return success(weaverApiTokenService.selectByCode(code));
    }

    /** 新增，返回新主键字符串 */
    @PreAuthorize("@ss.hasPermi('weaver:apiToken:add')")
    @Log(title = TITLE, businessType = BusinessType.INSERT)
    @PostMapping
    public AjaxResult add(@Valid @RequestBody WeaverApiToken apiToken)
    {
        return AjaxResult.success("操作成功", String.valueOf(weaverApiTokenService.insert(apiToken)));
    }

    /** 全量覆盖更新，需带 version */
    @PreAuthorize("@ss.hasPermi('weaver:apiToken:edit')")
    @Log(title = TITLE, businessType = BusinessType.UPDATE)
    @PutMapping
    public AjaxResult edit(@Valid @RequestBody WeaverApiToken apiToken)
    {
        return toAjax(weaverApiTokenService.update(apiToken));
    }

    /** 批量软删 */
    @PreAuthorize("@ss.hasPermi('weaver:apiToken:remove')")
    @Log(title = TITLE, businessType = BusinessType.DELETE)
    @DeleteMapping("/{ids}")
    public AjaxResult remove(@PathVariable Long[] ids)
    {
        return toAjax(weaverApiTokenService.deleteWeaverApiTokenByIds(ids));
    }
}
