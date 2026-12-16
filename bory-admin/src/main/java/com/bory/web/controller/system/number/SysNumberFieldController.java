package com.bory.web.controller.system.number;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.system.number.engine.NumberFieldCatalog;
import com.bory.system.number.engine.NumberFieldDef;
import com.bory.system.number.enums.NumberResetType;
import com.bory.system.number.enums.NumberRuleStatus;
import com.bory.system.number.enums.NumberSegmentType;
import com.bory.system.number.enums.NumberSequenceScope;

/**
 * 统一业务编码字段目录 查询接口
 * <p>
 * 字段目录由后端维护（内置 + 业务模块 NumberFieldProvider 注册），前端只读，
 * 不允许通过接口注册任意 Java 属性，从源头杜绝管理员拼出越权字段。
 *
 * @author bory
 */
@RestController
@RequestMapping("/system/number/field")
public class SysNumberFieldController extends BaseController
{
    @Autowired
    private NumberFieldCatalog fieldCatalog;

    /**
     * 某业务类型的可用字段
     */
    @PreAuthorize("@ss.hasPermi('system:number:field')")
    @GetMapping("/list")
    public AjaxResult list(@RequestParam(required = false) String businessType)
    {
        List<NumberFieldDef> fields = fieldCatalog.listByBusinessType(businessType);
        List<Map<String, Object>> rows = new ArrayList<>(fields.size());
        for (NumberFieldDef def : fields)
        {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("field", def.getField());
            row.put("label", def.getLabel());
            rows.add(row);
        }
        return success(rows);
    }

    /**
     * 已注册字段的业务类型
     */
    @PreAuthorize("@ss.hasPermi('system:number:field')")
    @GetMapping("/business")
    public AjaxResult businessTypes()
    {
        return success(fieldCatalog.businessTypes());
    }

    /**
     * 片段类型目录
     */
    @PreAuthorize("@ss.hasPermi('system:number:field')")
    @GetMapping("/segment-types")
    public AjaxResult segmentTypes()
    {
        List<Map<String, Object>> rows = new ArrayList<>();
        for (NumberSegmentType type : NumberSegmentType.values())
        {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("code", type.name());
            row.put("label", type.getLabel());
            row.put("description", type.getDescription());
            rows.add(row);
        }
        return success(rows);
    }

    /**
     * 推荐日期格式
     */
    @PreAuthorize("@ss.hasPermi('system:number:field')")
    @GetMapping("/date-formats")
    public AjaxResult dateFormats()
    {
        List<Map<String, Object>> rows = new ArrayList<>();
        rows.add(dateFormat("yyyyMMdd", "日期 20261204"));
        rows.add(dateFormat("yyyyMM", "年月 202612"));
        rows.add(dateFormat("yyMM", "年月简写 2612"));
        rows.add(dateFormat("yyyy", "四位年份 2026"));
        rows.add(dateFormat("yy", "两位年份 26"));
        rows.add(dateFormat("yyyyMMddHH", "日期+小时 2026120415"));
        return success(rows);
    }

    /**
     * 重置周期目录
     */
    @PreAuthorize("@ss.hasPermi('system:number:field')")
    @GetMapping("/reset-types")
    public AjaxResult resetTypes()
    {
        List<Map<String, Object>> rows = new ArrayList<>();
        for (NumberResetType type : NumberResetType.values())
        {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("code", type.name());
            row.put("periodPattern", type.getPeriodPattern());
            row.put("minDatePattern", type.getDatePattern());
            rows.add(row);
        }
        return success(rows);
    }

    /**
     * 流水范围目录
     */
    @PreAuthorize("@ss.hasPermi('system:number:field')")
    @GetMapping("/sequence-scopes")
    public AjaxResult sequenceScopes()
    {
        List<Map<String, Object>> rows = new ArrayList<>();
        for (NumberSequenceScope scope : NumberSequenceScope.values())
        {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("code", scope.name());
            row.put("defaultField", scope.getDefaultField());
            rows.add(row);
        }
        return success(rows);
    }

    /**
     * 规则状态目录
     */
    @PreAuthorize("@ss.hasPermi('system:number:field')")
    @GetMapping("/rule-statuses")
    public AjaxResult ruleStatuses()
    {
        List<Map<String, Object>> rows = new ArrayList<>();
        for (NumberRuleStatus status : NumberRuleStatus.values())
        {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("code", status.getCode());
            row.put("name", status.name());
            rows.add(row);
        }
        return success(rows);
    }

    private Map<String, Object> dateFormat(String value, String label)
    {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("value", value);
        row.put("label", label);
        return row;
    }
}
