package com.bory.web.controller.hrm.person;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.bory.common.annotation.Log;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.common.utils.StringUtils;
import com.bory.hrm.person.domain.EmployeeNoSequence;
import com.bory.hrm.person.dto.EmployeeNoSequenceDtos;
import com.bory.hrm.person.mapper.EmployeeNoSequenceMapper;
import com.bory.hrm.support.CompanyContext;

/**
 * 分类工号序列Controller（spec §5.1）。
 * <p>
 * 公司归属由服务端上下文决定，写入口不接受前端 companyId；number_type 建行后不可变更，
 * 编辑只允许改 number_prefix/number_width/status，采用稀疏补丁（仅 SET 这三个字段）。
 * current_value 不开放编辑（只能由 NoSequenceService 取号推进）。
 * </p>
 *
 * @author bory
 * @date 2026-12-14
 */
@Validated
@RestController
@RequestMapping("/hrm/employee-no-sequence")
public class EmployeeNoSequenceController extends BaseController
{
    @Autowired
    private EmployeeNoSequenceMapper sequenceMapper;

    @Autowired
    private CompanyContext companyContext;

    @PreAuthorize("@ss.hasPermi('hrm:employee-no-sequence:list')")
    @GetMapping("/list")
    public TableDataInfo list(EmployeeNoSequence query)
    {
        // companyId 强制取服务端上下文，查询参数里的 companyId 一律忽略
        LambdaQueryWrapper<EmployeeNoSequence> wrapper = Wrappers.<EmployeeNoSequence>lambdaQuery()
                .eq(EmployeeNoSequence::getCompanyId, companyContext.getCompanyId())
                .eq(StringUtils.isNotEmpty(query.getNumberType()),
                        EmployeeNoSequence::getNumberType, query.getNumberType())
                .eq(StringUtils.isNotEmpty(query.getStatus()),
                        EmployeeNoSequence::getStatus, query.getStatus())
                .orderByAsc(EmployeeNoSequence::getNumberType);
        return getDataTable(sequenceMapper.selectPage(startPage(), wrapper));
    }

    @PreAuthorize("@ss.hasPermi('hrm:employee-no-sequence:query')")
    @GetMapping("/{id}")
    public AjaxResult getInfo(@PathVariable Long id)
    {
        return success(selectByCompany(id));
    }

    @PreAuthorize("@ss.hasPermi('hrm:employee-no-sequence:edit')")
    @Log(title = "工号序列", businessType = BusinessType.UPDATE)
    @PutMapping
    public AjaxResult edit(@Validated @RequestBody EmployeeNoSequenceDtos.UpdateDTO dto)
    {
        EmployeeNoSequence existing = selectByCompany(dto.getId());
        if (existing == null)
        {
            return AjaxResult.error("序列不存在");
        }
        // 稀疏补丁：SET 仅含可编辑三字段（status 未传则跳过），不回写 current_value/company_id/
        // number_type 旧值，避免整行更新覆盖并发取号推进的 current_value；update_time 由
        // DB ON UPDATE CURRENT_TIMESTAMP 自动维护
        EmployeeNoSequence patch = new EmployeeNoSequence();
        patch.setId(dto.getId());
        patch.setNumberPrefix(dto.getNumberPrefix());
        patch.setNumberWidth(dto.getNumberWidth());
        if (dto.getStatus() != null)
        {
            patch.setStatus(dto.getStatus());
        }
        sequenceMapper.updateById(patch);
        return success();
    }

    /** 按 id + 服务端公司上下文取行；跨公司 id 视同不存在。 */
    private EmployeeNoSequence selectByCompany(Long id)
    {
        if (id == null)
        {
            return null;
        }
        return sequenceMapper.selectOne(Wrappers.<EmployeeNoSequence>lambdaQuery()
                .eq(EmployeeNoSequence::getId, id)
                .eq(EmployeeNoSequence::getCompanyId, companyContext.getCompanyId()));
    }
}
