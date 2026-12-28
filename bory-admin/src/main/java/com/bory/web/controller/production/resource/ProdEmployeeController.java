package com.bory.web.controller.production.resource;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.mes.production.domain.ProdEmployee;
import com.bory.mes.production.domain.ProdEmployeeSkill;
import com.bory.mes.production.service.IProdEmployeeService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 生产人员档案 Controller（Q090 / BORY-12-0169）
 * <p>
 * 复用 sys_user 建生产人员扩展（工种/技能/资质/有效期/状态）；编码由统一编码中心
 * PROD_EMPLOYEE 发号。一人一档（user_id 唯一），被工序报工引用或在班组在组即拒删。
 * </p>
 *
 * @author bory
 * @date 2026-12-13
 */
@RestController
@RequestMapping("/production/employee")
public class ProdEmployeeController extends BaseController
{
    @Autowired
    private IProdEmployeeService employeeService;

    /**
     * 人员档案分页列表（编码/姓名/工种模糊，用户/状态精确）；
     * mes:esop:execution:list 为 FE-04 现场工作台选择作业员工的只读别名
     */
    @PreAuthorize("@ss.hasPermi('production:employee:list') or @ss.hasPermi('mes:esop:execution:list')")
    @GetMapping("/list")
    public TableDataInfo list(ProdEmployee query)
    {
        return getDataTable(employeeService.selectEmployeePage(startPage(), query));
    }

    /**
     * 人员档案详情
     */
    @PreAuthorize("@ss.hasPermi('production:employee:query')")
    @GetMapping("/{id}")
    public AjaxResult getInfo(@PathVariable Long id)
    {
        return success(employeeService.selectEmployeeById(id));
    }

    /**
     * 新建人员档案：绑定 sys_user，编码由统一编码中心 PROD_EMPLOYEE 发号
     */
    @PreAuthorize("@ss.hasPermi('production:employee:add')")
    @Log(title = "生产人员档案", businessType = BusinessType.INSERT)
    @RepeatSubmit(interval = 5000, message = "生产人员档案正在创建，请勿重复提交")
    @PostMapping
    public AjaxResult add(@Valid @RequestBody ProdEmployee employee)
    {
        return success(employeeService.createEmployee(employee, getUsername()));
    }

    /**
     * 修改人员档案（编码/user_id 不可改，启停状态在此维护）
     */
    @PreAuthorize("@ss.hasPermi('production:employee:edit')")
    @Log(title = "生产人员档案", businessType = BusinessType.UPDATE)
    @PutMapping
    public AjaxResult edit(@RequestBody ProdEmployee employee)
    {
        employeeService.updateEmployee(employee, getUsername());
        return success();
    }

    /**
     * 批量删除人员档案（被报工引用或在组即拒删）
     */
    @PreAuthorize("@ss.hasPermi('production:employee:remove')")
    @Log(title = "生产人员档案", businessType = BusinessType.DELETE)
    @DeleteMapping("/{ids}")
    public AjaxResult remove(@PathVariable Long[] ids)
    {
        return toAjax(employeeService.deleteEmployeeByIds(ids));
    }

    /**
     * 档案下技能/资质明细（activeOnly=true 仅启用行）
     */
    @PreAuthorize("@ss.hasPermi('production:employee:query')")
    @GetMapping("/{id}/skills")
    public AjaxResult skills(@PathVariable Long id,
                             @RequestParam(defaultValue = "false") boolean activeOnly)
    {
        return success(employeeService.selectSkills(id, activeOnly));
    }

    /**
     * 员工资格只读查询（FE-04 四表分离中"资格"回显载体）：按人员档案 ID 平铺查询技能/资质行，
     * 与 /{id}/skills 同服务，保留 production:employee:query 并接受 FE-04 页面只读别名
     * mes:esop:execution:list。
     */
    @PreAuthorize("@ss.hasPermi('production:employee:query') or @ss.hasPermi('mes:esop:execution:list')")
    @GetMapping("/skill/list")
    public AjaxResult skillList(@RequestParam Long employeeId,
                                @RequestParam(defaultValue = "false") boolean activeOnly)
    {
        return success(employeeService.selectSkills(employeeId, activeOnly));
    }

    /**
     * 新增技能/资质明细（含有效期，valid_until 为空视为长期有效）
     */
    @PreAuthorize("@ss.hasPermi('production:employee:edit')")
    @Log(title = "人员技能资质", businessType = BusinessType.INSERT)
    @PostMapping("/skill")
    public AjaxResult addSkill(@Valid @RequestBody ProdEmployeeSkill skill)
    {
        return success(employeeService.createSkill(skill, getUsername()));
    }

    /**
     * 修改技能/资质明细（不随编辑换人）
     */
    @PreAuthorize("@ss.hasPermi('production:employee:edit')")
    @Log(title = "人员技能资质", businessType = BusinessType.UPDATE)
    @PutMapping("/skill")
    public AjaxResult editSkill(@RequestBody ProdEmployeeSkill skill)
    {
        employeeService.updateSkill(skill, getUsername());
        return success();
    }

    /**
     * 批量删除技能/资质明细
     */
    @PreAuthorize("@ss.hasPermi('production:employee:edit')")
    @Log(title = "人员技能资质", businessType = BusinessType.DELETE)
    @DeleteMapping("/skill/{ids}")
    public AjaxResult removeSkill(@PathVariable Long[] ids)
    {
        return toAjax(employeeService.deleteSkillByIds(ids));
    }
}
