package com.bory.web.controller.production.esop;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.common.exception.ServiceException;
import com.bory.mes.production.domain.MesEsopMatch;
import com.bory.mes.production.domain.dto.EsopMatchReplayDTO;
import com.bory.mes.production.domain.dto.EsopMatchRequestDTO;
import com.bory.mes.production.service.IEsopMatchService;

/**
 * ESOP 匹配Controller（§10：test/execute 分权 Z11——配置者模拟、现场执行各自独立权限码；
 * replay 只读快照恒等 Z06）。
 *
 * @author bory
 * @date 2026-12-28
 */
@RestController
@RequestMapping("/mes/esop/match")
public class MesEsopMatchController extends BaseController
{
    @Autowired
    private IEsopMatchService matchService;

    /** 匹配模拟（TEST：服务端生成一次性键，不占现场幂等空间；FE-07 视图 B 用 replay:simulate 别名） */
    @PreAuthorize("@ss.hasPermi('mes:esop:match:test') or @ss.hasPermi('mes:esop:replay:simulate')")
    @Log(title = "ESOP匹配模拟", businessType = BusinessType.OTHER)
    @PostMapping("/test")
    public AjaxResult test(@RequestBody EsopMatchRequestDTO request)
    {
        return success(matchService.test(request));
    }

    /** 正式匹配（FORMAL：request_key 幂等落库，同键重放零写） */
    @PreAuthorize("@ss.hasPermi('mes:esop:match:execute')")
    @RepeatSubmit
    @Log(title = "ESOP正式匹配", businessType = BusinessType.INSERT)
    @PostMapping("/execute")
    public AjaxResult execute(@RequestBody EsopMatchRequestDTO request)
    {
        return success(matchService.execute(request));
    }

    /** 历史回放（只读快照恒等，绝不重算 Z06） */
    @PreAuthorize("@ss.hasPermi('mes:esop:match:replay') or @ss.hasPermi('mes:esop:replay:query')")
    @GetMapping("/replay/{matchId}")
    public AjaxResult replay(@PathVariable Long matchId)
    {
        return success(matchService.replay(matchId));
    }

    /** 历史回放（FE-03 §七契约路径 POST /mes/esop/match/replay；只读快照恒等，绝不重算 Z06） */
    @PreAuthorize("@ss.hasPermi('mes:esop:match:replay') or @ss.hasPermi('mes:esop:replay:query')")
    @PostMapping("/replay")
    public AjaxResult replayByBody(@RequestBody EsopMatchReplayDTO request)
    {
        if (request == null || request.getMatchId() == null)
        {
            throw new ServiceException("matchId 必填");
        }
        return success(matchService.replay(request.getMatchId()));
    }

    /** 匹配解释（只读）：按已落库快照重渲染逐维度结构化判定，权限复用 query/replay 码 */
    @PreAuthorize("@ss.hasPermi('mes:esop:match:query') or @ss.hasPermi('mes:esop:match:replay') or @ss.hasPermi('mes:esop:replay:query')")
    @GetMapping("/{matchId}/explanation")
    public AjaxResult explanation(@PathVariable Long matchId)
    {
        return success(matchService.explanation(matchId));
    }

    /** 全部候选（含未入选；只读快照回放，FE-03 §七） */
    @PreAuthorize("@ss.hasPermi('mes:esop:match:query') or @ss.hasPermi('mes:esop:match:replay') or @ss.hasPermi('mes:esop:replay:query')")
    @GetMapping("/{matchId}/candidates")
    public AjaxResult candidates(@PathVariable Long matchId)
    {
        return success(matchService.candidates(matchId));
    }

    /** 匹配快照（只读回放，FE-03 §七） */
    @PreAuthorize("@ss.hasPermi('mes:esop:match:query') or @ss.hasPermi('mes:esop:match:replay') or @ss.hasPermi('mes:esop:replay:query')")
    @GetMapping("/{matchId}/snapshot")
    public AjaxResult snapshot(@PathVariable Long matchId)
    {
        return success(matchService.snapshot(matchId));
    }

    @PreAuthorize("@ss.hasPermi('mes:esop:match:query') or @ss.hasPermi('mes:esop:replay:query')")
    @GetMapping("/{matchId}")
    public AjaxResult detail(@PathVariable Long matchId)
    {
        return success(matchService.detail(matchId));
    }

    /** 匹配历史分页（按报工/产品/状态过滤） */
    @PreAuthorize("@ss.hasPermi('mes:esop:match:history') or @ss.hasPermi('mes:esop:replay:query') or @ss.hasPermi('mes:esop:dashboard:query')")
    @GetMapping("/history")
    public TableDataInfo history(MesEsopMatch query)
    {
        return getDataTable(matchService.selectPage(startPage(), query));
    }
}
