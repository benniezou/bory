package com.bory.asset.service.impl;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.asset.domain.AssetConstants;
import com.bory.asset.domain.AssetInfo;
import com.bory.asset.domain.AssetInspectionRecord;
import com.bory.asset.domain.AssetInspectionRecordDetail;
import com.bory.asset.domain.AssetInspectionTemplate;
import com.bory.asset.domain.AssetInspectionTemplateItem;
import com.bory.asset.domain.AssetRepairRecord;
import com.bory.asset.domain.dto.AssetInspectionExecuteDTO;
import com.bory.asset.domain.dto.AssetInspectionTemplateSaveDTO;
import com.bory.asset.domain.vo.AssetInspectionDetailVO;
import com.bory.asset.mapper.AssetInfoMapper;
import com.bory.asset.mapper.AssetInspectionRecordDetailMapper;
import com.bory.asset.mapper.AssetInspectionRecordMapper;
import com.bory.asset.mapper.AssetInspectionTemplateItemMapper;
import com.bory.asset.mapper.AssetInspectionTemplateMapper;
import com.bory.asset.mapper.AssetRepairRecordMapper;
import com.bory.asset.service.IAssetInspectionService;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.DateUtils;
import com.bory.common.utils.StringUtils;
import com.bory.system.service.IBusinessCodeService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 资产点检服务实现
 * <p>
 * 口径（design §4.5）：模板明细为整体替换；执行点检先锁资产再逐项判定，
 * NUMERIC 越界由服务端强制 ABNORMAL（不采信前端结论），总体异常时同事务自动报修：
 * 已有 PENDING/REPAIRING 工单则复用，否则新建并把资产置 REPAIRING。
 * 模板删除守卫：已被点检记录引用时仅允许停用。
 * </p>
 *
 * @author bory
 * @date 2026-12-02
 */
@Service
public class AssetInspectionServiceImpl implements IAssetInspectionService
{
    private static final String STATUS_REPAIRING = "REPAIRING";
    private static final String STATUS_SCRAPPED = "SCRAPPED";

    /** 逻辑删除标记（库内删除值） */
    private static final String DEL_FLAG_DELETED = "2";

    /** 模板状态：0 正常 */
    private static final String TEMPLATE_ENABLED = "0";

    private static final String RESULT_NORMAL = "NORMAL";
    private static final String RESULT_ABNORMAL = "ABNORMAL";

    private static final String VALUE_NUMERIC = "NUMERIC";
    private static final String VALUE_BOOLEAN = "BOOLEAN";

    private static final String REPAIR_PENDING = "PENDING";
    private static final String REPAIR_SOURCE_INSPECTION = "INSPECTION";

    private static final String RULE_CODE_INSPECTION = "ASSET_INSPECTION";
    private static final String RULE_CODE_REPAIR = "ASSET_REPAIR";

    @Autowired
    private AssetInfoMapper assetInfoMapper;

    @Autowired
    private AssetInspectionTemplateMapper templateMapper;

    @Autowired
    private AssetInspectionTemplateItemMapper templateItemMapper;

    @Autowired
    private AssetInspectionRecordMapper recordMapper;

    @Autowired
    private AssetInspectionRecordDetailMapper recordDetailMapper;

    @Autowired
    private AssetRepairRecordMapper repairMapper;

    @Autowired
    private IBusinessCodeService businessCodeService;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long saveTemplate(AssetInspectionTemplateSaveDTO dto)
    {
        if (dto == null)
        {
            throw new ServiceException("点检模板不能为空");
        }
        String code = requireText(dto.getTemplateCode(), "模板编码不能为空");
        String name = requireText(dto.getTemplateName(), "模板名称不能为空");
        if (dto.getItems() == null || dto.getItems().isEmpty())
        {
            throw new ServiceException("点检模板至少需要一个检查项");
        }
        long duplicates = templateMapper.selectCount(new LambdaQueryWrapper<AssetInspectionTemplate>()
                .eq(AssetInspectionTemplate::getCompanyId, AssetConstants.DEFAULT_COMPANY_ID)
                .eq(AssetInspectionTemplate::getTemplateCode, code)
                .ne(dto.getId() != null, AssetInspectionTemplate::getId, dto.getId()));
        if (duplicates > 0)
        {
            throw new ServiceException("模板编码已存在：" + code);
        }

        AssetInspectionTemplate template = new AssetInspectionTemplate();
        template.setId(dto.getId());
        template.setCompanyId(AssetConstants.DEFAULT_COMPANY_ID);
        template.setTemplateCode(code);
        template.setTemplateName(name);
        template.setAssetCategory(dto.getAssetCategory());
        template.setCycleType(dto.getCycleType());
        // 修改时未传 status 保持库内值（updateById 跳过 null），避免停用模板被静默重置为正常
        template.setStatus(StringUtils.isNotEmpty(dto.getStatus()) ? dto.getStatus()
                : (dto.getId() == null ? TEMPLATE_ENABLED : null));
        template.setRemark(dto.getRemark());
        try
        {
            if (dto.getId() == null)
            {
                templateMapper.insert(template);
            }
            else
            {
                if (templateMapper.selectById(dto.getId()) == null)
                {
                    throw new ServiceException("点检模板不存在：" + dto.getId());
                }
                templateMapper.updateById(template);
                // 明细整体替换：先物理删除再按提交顺序重建
                templateItemMapper.delete(new LambdaQueryWrapper<AssetInspectionTemplateItem>()
                        .eq(AssetInspectionTemplateItem::getTemplateId, template.getId()));
            }
        }
        catch (DuplicateKeyException e)
        {
            // 并发下由 uk_insp_tpl_code 兜底，转业务文案
            throw new ServiceException("模板编码已存在：" + code);
        }

        int sort = 0;
        for (AssetInspectionTemplateSaveDTO.Item item : dto.getItems())
        {
            String itemName = requireText(item.getItemName(), "检查项名称不能为空");
            String valueType = requireText(item.getValueType(), "检查项值类型不能为空：" + itemName);
            if (!VALUE_NUMERIC.equals(valueType) && !VALUE_BOOLEAN.equals(valueType))
            {
                throw new ServiceException("检查项值类型仅支持 BOOLEAN/NUMERIC：" + itemName);
            }
            AssetInspectionTemplateItem entity = new AssetInspectionTemplateItem();
            entity.setCompanyId(AssetConstants.DEFAULT_COMPANY_ID);
            entity.setTemplateId(template.getId());
            entity.setItemName(itemName);
            entity.setCheckMethod(item.getCheckMethod());
            entity.setValueType(valueType);
            entity.setLowerLimit(item.getLowerLimit());
            entity.setUpperLimit(item.getUpperLimit());
            entity.setUnit(item.getUnit());
            entity.setSortOrder(item.getSortOrder() == null ? ++sort : item.getSortOrder());
            templateItemMapper.insert(entity);
        }
        return template.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteTemplate(Long id)
    {
        if (templateMapper.selectById(id) == null)
        {
            throw new ServiceException("点检模板不存在：" + id);
        }
        if (recordMapper.selectCount(new LambdaQueryWrapper<AssetInspectionRecord>()
                .eq(AssetInspectionRecord::getTemplateId, id)) > 0)
        {
            throw new ServiceException("模板已被点检记录引用，仅允许停用");
        }
        templateItemMapper.delete(new LambdaQueryWrapper<AssetInspectionTemplateItem>()
                .eq(AssetInspectionTemplateItem::getTemplateId, id));
        templateMapper.deleteById(id);
    }

    @Override
    public IPage<AssetInspectionTemplate> selectTemplatePage(Page<AssetInspectionTemplate> page,
            AssetInspectionTemplate query)
    {
        LambdaQueryWrapper<AssetInspectionTemplate> wrapper = new LambdaQueryWrapper<AssetInspectionTemplate>()
                .eq(AssetInspectionTemplate::getCompanyId, AssetConstants.DEFAULT_COMPANY_ID);
        if (query != null)
        {
            if (StringUtils.isNotEmpty(query.getTemplateCode()))
            {
                wrapper.like(AssetInspectionTemplate::getTemplateCode, query.getTemplateCode().trim());
            }
            if (StringUtils.isNotEmpty(query.getTemplateName()))
            {
                wrapper.like(AssetInspectionTemplate::getTemplateName, query.getTemplateName().trim());
            }
            if (StringUtils.isNotEmpty(query.getAssetCategory()))
            {
                wrapper.eq(AssetInspectionTemplate::getAssetCategory, query.getAssetCategory());
            }
            if (StringUtils.isNotEmpty(query.getCycleType()))
            {
                wrapper.eq(AssetInspectionTemplate::getCycleType, query.getCycleType());
            }
            if (StringUtils.isNotEmpty(query.getStatus()))
            {
                wrapper.eq(AssetInspectionTemplate::getStatus, query.getStatus());
            }
        }
        wrapper.orderByDesc(AssetInspectionTemplate::getGmtCreate).orderByDesc(AssetInspectionTemplate::getId);
        return templateMapper.selectPage(page, wrapper);
    }

    @Override
    public AssetInspectionTemplate selectTemplateDetail(Long id)
    {
        AssetInspectionTemplate template = templateMapper.selectOne(new LambdaQueryWrapper<AssetInspectionTemplate>()
                .eq(AssetInspectionTemplate::getId, id)
                .eq(AssetInspectionTemplate::getCompanyId, AssetConstants.DEFAULT_COMPANY_ID));
        if (template == null)
        {
            throw new ServiceException("点检模板不存在：" + id);
        }
        template.setItems(templateItemMapper.selectList(new LambdaQueryWrapper<AssetInspectionTemplateItem>()
                .eq(AssetInspectionTemplateItem::getTemplateId, id)
                .orderByAsc(AssetInspectionTemplateItem::getSortOrder)
                .orderByAsc(AssetInspectionTemplateItem::getId)));
        return template;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long executeInspection(AssetInspectionExecuteDTO dto)
    {
        if (dto == null || dto.getAssetId() == null)
        {
            throw new ServiceException("资产不能为空");
        }
        if (dto.getTemplateId() == null)
        {
            throw new ServiceException("点检模板不能为空");
        }
        // 行锁：同一资产并发点检时，异常报修与资产状态迁移必须串行
        AssetInfo asset = assetInfoMapper.selectByIdForUpdate(dto.getAssetId());
        if (asset == null || DEL_FLAG_DELETED.equals(asset.getDelFlag()))
        {
            throw new ServiceException("资产不存在或已删除：" + dto.getAssetId());
        }
        if (STATUS_SCRAPPED.equals(asset.getAssetStatus()))
        {
            throw new ServiceException("已报废资产不允许点检");
        }
        AssetInspectionTemplate template = templateMapper.selectById(dto.getTemplateId());
        if (template == null || !TEMPLATE_ENABLED.equals(template.getStatus()))
        {
            throw new ServiceException("点检模板不存在或已停用");
        }
        if (!Objects.equals(template.getAssetCategory(), asset.getAssetCategory()))
        {
            throw new ServiceException("模板适用大类与资产不一致");
        }

        List<AssetInspectionTemplateItem> items = templateItemMapper.selectList(
                new LambdaQueryWrapper<AssetInspectionTemplateItem>()
                        .eq(AssetInspectionTemplateItem::getTemplateId, template.getId())
                        .orderByAsc(AssetInspectionTemplateItem::getSortOrder)
                        .orderByAsc(AssetInspectionTemplateItem::getId));
        if (items.isEmpty())
        {
            throw new ServiceException("点检模板未配置检查项");
        }

        Map<Long, AssetInspectionExecuteDTO.ItemResult> submitted = new LinkedHashMap<>();
        if (dto.getItems() != null)
        {
            for (AssetInspectionExecuteDTO.ItemResult row : dto.getItems())
            {
                if (row.getTemplateItemId() == null)
                {
                    throw new ServiceException("检查项ID不能为空");
                }
                if (submitted.put(row.getTemplateItemId(), row) != null)
                {
                    throw new ServiceException("检查项重复提交：" + row.getTemplateItemId());
                }
            }
        }
        Set<Long> templateItemIds = new HashSet<>();
        for (AssetInspectionTemplateItem item : items)
        {
            templateItemIds.add(item.getId());
        }
        for (Long submittedId : submitted.keySet())
        {
            if (!templateItemIds.contains(submittedId))
            {
                throw new ServiceException("检查项不属于该模板：" + submittedId);
            }
        }

        boolean abnormal = false;
        List<AssetInspectionRecordDetail> details = new ArrayList<>();
        for (AssetInspectionTemplateItem item : items)
        {
            AssetInspectionExecuteDTO.ItemResult row = submitted.get(item.getId());
            if (row == null)
            {
                throw new ServiceException("缺少检查项结果：" + item.getItemName());
            }
            String checkResult = normalizeResult(row.getCheckResult(), item.getItemName());
            String abnormalDesc = row.getAbnormalDesc();
            BigDecimal measuredVal = null;
            if (VALUE_NUMERIC.equals(item.getValueType()))
            {
                if (row.getMeasuredVal() == null)
                {
                    throw new ServiceException("数值型检查项必须填写实测值：" + item.getItemName());
                }
                // 与 decimal(18,4) 落库精度对齐后再比较，避免「落库看正常、判定异常」
                measuredVal = row.getMeasuredVal().setScale(4, RoundingMode.HALF_UP);
                boolean below = item.getLowerLimit() != null && measuredVal.compareTo(item.getLowerLimit()) < 0;
                boolean above = item.getUpperLimit() != null && measuredVal.compareTo(item.getUpperLimit()) > 0;
                if (below || above)
                {
                    // 越界由服务端强制异常，不信任前端结论
                    checkResult = RESULT_ABNORMAL;
                    if (StringUtils.isEmpty(abnormalDesc))
                    {
                        abnormalDesc = outOfRangeDesc(item, measuredVal);
                    }
                }
                else if (checkResult == null)
                {
                    checkResult = RESULT_NORMAL;
                }
            }
            else if (VALUE_BOOLEAN.equals(item.getValueType()))
            {
                if (checkResult == null)
                {
                    throw new ServiceException("布尔型检查项必须给出结论：" + item.getItemName());
                }
            }
            else
            {
                throw new ServiceException("不支持的检查项值类型：" + item.getValueType());
            }
            if (RESULT_ABNORMAL.equals(checkResult) && StringUtils.isEmpty(abnormalDesc))
            {
                throw new ServiceException("异常项必须填写异常描述：" + item.getItemName());
            }
            abnormal = abnormal || RESULT_ABNORMAL.equals(checkResult);

            AssetInspectionRecordDetail detail = new AssetInspectionRecordDetail();
            detail.setCompanyId(AssetConstants.DEFAULT_COMPANY_ID);
            detail.setTemplateItemId(item.getId());
            detail.setItemName(item.getItemName());
            detail.setMeasuredVal(measuredVal);
            detail.setCheckResult(checkResult);
            detail.setAbnormalDesc(abnormalDesc);
            details.add(detail);
        }

        AssetInspectionRecord record = new AssetInspectionRecord();
        record.setCompanyId(AssetConstants.DEFAULT_COMPANY_ID);
        record.setRecordNo(businessCodeService.generate(RULE_CODE_INSPECTION));
        record.setAssetId(asset.getId());
        record.setAssetCode(asset.getAssetCode());
        record.setAssetName(asset.getAssetName());
        record.setTemplateId(template.getId());
        record.setInspectorId(AssetAuditSupport.currentUserId());
        record.setInspectorName(AssetAuditSupport.currentOperatorName());
        record.setInspectTime(dto.getInspectTime() == null ? LocalDateTime.now() : dto.getInspectTime());
        record.setOverallResult(abnormal ? RESULT_ABNORMAL : RESULT_NORMAL);
        recordMapper.insert(record);

        for (AssetInspectionRecordDetail detail : details)
        {
            detail.setRecordId(record.getId());
            recordDetailMapper.insert(detail);
        }

        if (abnormal)
        {
            Long repairId = triggerRepair(asset, record);
            record.setTriggeredRepairId(repairId);
            // 稀疏更新：只写触发工单ID与审计列，不整行回写（避免旧快照覆盖并发修改）
            int rows = recordMapper.update(null, new LambdaUpdateWrapper<AssetInspectionRecord>()
                    .eq(AssetInspectionRecord::getId, record.getId())
                    .set(AssetInspectionRecord::getTriggeredRepairId, repairId)
                    .set(AssetInspectionRecord::getUpdateBy, AssetAuditSupport.currentOperator())
                    .set(AssetInspectionRecord::getUpdateByName, AssetAuditSupport.currentOperatorName())
                    .set(AssetInspectionRecord::getGmtModified, new Date()));
            if (rows <= 0)
            {
                throw new ServiceException("点检记录回写失败：" + record.getId());
            }
        }
        return record.getId();
    }

    @Override
    public IPage<AssetInspectionRecord> selectRecordPage(Page<AssetInspectionRecord> page,
            AssetInspectionRecord query)
    {
        LambdaQueryWrapper<AssetInspectionRecord> wrapper = new LambdaQueryWrapper<AssetInspectionRecord>()
                .eq(AssetInspectionRecord::getCompanyId, AssetConstants.DEFAULT_COMPANY_ID);
        if (query != null)
        {
            if (StringUtils.isNotEmpty(query.getRecordNo()))
            {
                wrapper.like(AssetInspectionRecord::getRecordNo, query.getRecordNo().trim());
            }
            if (StringUtils.isNotEmpty(query.getAssetCode()))
            {
                wrapper.like(AssetInspectionRecord::getAssetCode, query.getAssetCode().trim());
            }
            if (query.getAssetId() != null)
            {
                wrapper.eq(AssetInspectionRecord::getAssetId, query.getAssetId());
            }
            if (query.getTemplateId() != null)
            {
                wrapper.eq(AssetInspectionRecord::getTemplateId, query.getTemplateId());
            }
            if (StringUtils.isNotEmpty(query.getOverallResult()))
            {
                wrapper.eq(AssetInspectionRecord::getOverallResult, query.getOverallResult());
            }
            // 日期范围沿用 beginTime/endTime 键名，按点检时间过滤；结束日按次日零点开区间
            Map<String, Object> params = query.getParams();
            Date begin = toDateSafely(params.get("beginTime"));
            Date end = toDateSafely(params.get("endTime"));
            if (begin != null)
            {
                wrapper.ge(AssetInspectionRecord::getInspectTime, begin);
            }
            if (end != null)
            {
                wrapper.lt(AssetInspectionRecord::getInspectTime, endExclusive(end));
            }
        }
        wrapper.orderByDesc(AssetInspectionRecord::getInspectTime).orderByDesc(AssetInspectionRecord::getId);
        return recordMapper.selectPage(page, wrapper);
    }

    @Override
    public AssetInspectionDetailVO selectRecordDetail(Long id)
    {
        AssetInspectionRecord record = recordMapper.selectOne(new LambdaQueryWrapper<AssetInspectionRecord>()
                .eq(AssetInspectionRecord::getId, id)
                .eq(AssetInspectionRecord::getCompanyId, AssetConstants.DEFAULT_COMPANY_ID));
        if (record == null)
        {
            throw new ServiceException("点检记录不存在：" + id);
        }
        AssetInspectionDetailVO vo = new AssetInspectionDetailVO();
        vo.setRecord(record);
        vo.setDetails(recordDetailMapper.selectList(new LambdaQueryWrapper<AssetInspectionRecordDetail>()
                .eq(AssetInspectionRecordDetail::getRecordId, id)
                .orderByAsc(AssetInspectionRecordDetail::getId)));
        return vo;
    }

    /**
     * 点检异常自动报修：已有未完结工单则复用，否则新建并把资产置 REPAIRING。
     */
    private Long triggerRepair(AssetInfo asset, AssetInspectionRecord record)
    {
        List<AssetRepairRecord> open = repairMapper.selectList(new LambdaQueryWrapper<AssetRepairRecord>()
                .eq(AssetRepairRecord::getCompanyId, AssetConstants.DEFAULT_COMPANY_ID)
                .eq(AssetRepairRecord::getAssetId, asset.getId())
                .in(AssetRepairRecord::getRepairStatus, Arrays.asList(REPAIR_PENDING, STATUS_REPAIRING))
                .orderByAsc(AssetRepairRecord::getId));
        if (open != null && !open.isEmpty())
        {
            // 复用分支仍幂等校正资产状态：历史「工单未结而资产非 REPAIRING」的脏态在此收敛
            markAssetRepairing(asset);
            return open.get(0).getId();
        }
        AssetRepairRecord repair = new AssetRepairRecord();
        repair.setCompanyId(AssetConstants.DEFAULT_COMPANY_ID);
        repair.setRepairNo(businessCodeService.generate(RULE_CODE_REPAIR));
        repair.setAssetId(asset.getId());
        repair.setAssetCode(asset.getAssetCode());
        repair.setAssetName(asset.getAssetName());
        repair.setSourceType(REPAIR_SOURCE_INSPECTION);
        repair.setSourceId(record.getId());
        repair.setFaultDesc("点检异常自动报修：" + record.getRecordNo());
        repair.setRepairStatus(REPAIR_PENDING);
        repairMapper.insert(repair);

        markAssetRepairing(asset);
        return repair.getId();
    }

    /** 幂等把资产置 REPAIRING（稀疏 update：只写状态与审计列） */
    private void markAssetRepairing(AssetInfo asset)
    {
        int updated = assetInfoMapper.update(null, new LambdaUpdateWrapper<AssetInfo>()
                .eq(AssetInfo::getId, asset.getId())
                .set(AssetInfo::getAssetStatus, STATUS_REPAIRING)
                .set(AssetInfo::getUpdateBy, AssetAuditSupport.currentOperator())
                .set(AssetInfo::getUpdateByName, AssetAuditSupport.currentOperatorName())
                .set(AssetInfo::getGmtModified, new Date()));
        if (updated <= 0)
        {
            throw new ServiceException("资产不存在或已删除：" + asset.getId());
        }
        asset.setAssetStatus(STATUS_REPAIRING);
    }

    /** 结论归一：去空白转大写；空返回 null；字典外值直接拒绝（防止绕过异常判定） */
    private static String normalizeResult(String checkResult, String itemName)
    {
        if (StringUtils.isEmpty(checkResult))
        {
            return null;
        }
        String result = checkResult.trim().toUpperCase();
        if (!RESULT_NORMAL.equals(result) && !RESULT_ABNORMAL.equals(result))
        {
            throw new ServiceException("检查结论只能是 NORMAL/ABNORMAL：" + itemName);
        }
        return result;
    }

    /** 生成越界描述：只拼接实际配置的单/双边限值，避免出现 [null, 30] */
    private static String outOfRangeDesc(AssetInspectionTemplateItem item, BigDecimal measuredVal)
    {
        StringBuilder range = new StringBuilder();
        if (item.getLowerLimit() != null)
        {
            range.append("下限 ").append(item.getLowerLimit().stripTrailingZeros().toPlainString());
        }
        if (item.getUpperLimit() != null)
        {
            if (range.length() > 0)
            {
                range.append(", ");
            }
            range.append("上限 ").append(item.getUpperLimit().stripTrailingZeros().toPlainString());
        }
        return "实测值 " + measuredVal.stripTrailingZeros().toPlainString() + " 超出范围[" + range + "]";
    }

    /** 去空白后要求非空，否则抛业务异常 */
    private static String requireText(String value, String message)
    {
        if (StringUtils.isEmpty(value) || value.trim().isEmpty())
        {
            throw new ServiceException(message);
        }
        return value.trim();
    }

    /** 安全地把 params 中的日期值（字符串或 Date）解析为 Date，解析失败返回 null */
    private static Date toDateSafely(Object value)
    {
        if (value == null)
        {
            return null;
        }
        if (value instanceof Date)
        {
            return (Date) value;
        }
        return DateUtils.parseDate(value);
    }

    /** 结束日期按「次日零点开区间」处理，避免 yyyy-MM-dd 解析成当日 00:00 后漏掉当天记录 */
    private static Date endExclusive(Date end)
    {
        return Date.from(end.toInstant().atZone(ZoneId.systemDefault()).toLocalDate().plusDays(1)
                .atStartOfDay(ZoneId.systemDefault()).toInstant());
    }
}
