package com.bory.gad.eam.service.impl;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Arrays;
import java.util.Date;
import java.util.List;
import java.util.Map;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.gad.asset.domain.AssetConstants;
import com.bory.gad.asset.domain.AssetInfo;
import com.bory.gad.asset.service.impl.AssetAuditSupport;
import com.bory.gad.eam.domain.AssetRepairRecord;
import com.bory.gad.eam.domain.dto.AssetRepairCompleteDTO;
import com.bory.gad.eam.domain.dto.AssetRepairCreateDTO;
import com.bory.gad.eam.domain.vo.AssetRepairCostVO;
import com.bory.gad.asset.mapper.AssetInfoMapper;
import com.bory.gad.eam.mapper.AssetRepairPartMapper;
import com.bory.gad.eam.mapper.AssetRepairRecordMapper;
import com.bory.gad.eam.service.IAssetRepairService;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.DateUtils;
import com.bory.common.utils.StringUtils;
import com.bory.system.service.IBusinessCodeService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 资产维修工单服务实现
 * <p>
 * 口径（design §4.5）：报修/开始/完结/无法修复均锁行后迁移；工单与资产状态同一事务。
 * 状态机（design §4.8）：报修与点检异常将资产置 REPAIRING；完结按保管人恢复 IN_USE / IDLE；
 * 无法修复时工单 UNREPAIRABLE 而资产保持 REPAIRING，等待报废流程处置。
 * </p>
 *
 * @author bory
 * @date 2026-12-02
 */
@Service
public class AssetRepairServiceImpl implements IAssetRepairService
{
    private static final String STATUS_IDLE = "IDLE";
    private static final String STATUS_IN_USE = "IN_USE";
    private static final String STATUS_REPAIRING = "REPAIRING";
    private static final String STATUS_SCRAPPED = "SCRAPPED";

    /** 逻辑删除标记（库内删除值） */
    private static final String DEL_FLAG_DELETED = "2";

    private static final String REPAIR_PENDING = "PENDING";
    private static final String REPAIR_IN_PROGRESS = "REPAIRING";
    private static final String REPAIR_COMPLETED = "COMPLETED";
    private static final String REPAIR_UNREPAIRABLE = "UNREPAIRABLE";

    private static final String SOURCE_MANUAL = "MANUAL";

    private static final String RULE_CODE_REPAIR = "ASSET_REPAIR";

    @Autowired
    private AssetInfoMapper assetInfoMapper;

    @Autowired
    private AssetRepairRecordMapper repairMapper;

    @Autowired
    private AssetRepairPartMapper partMapper;

    @Autowired
    private IBusinessCodeService businessCodeService;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createRepair(AssetRepairCreateDTO dto)
    {
        if (dto == null || dto.getAssetId() == null)
        {
            throw new ServiceException("资产不能为空");
        }
        // 入参校验前置：编码生成在 REQUIRES_NEW 独立事务中提交，主事务回滚不退号，非法入参不应耗号
        String faultDesc = requireText(dto.getFaultDesc(), "故障描述不能为空");
        // 行锁：同资产并发报修时，未完结工单守卫与资产状态迁移必须串行
        AssetInfo asset = assetInfoMapper.selectByIdForUpdate(dto.getAssetId());
        if (asset == null || DEL_FLAG_DELETED.equals(asset.getDelFlag()))
        {
            throw new ServiceException("资产不存在或已删除：" + dto.getAssetId());
        }
        if (STATUS_SCRAPPED.equals(asset.getAssetStatus()))
        {
            throw new ServiceException("已报废资产不允许报修");
        }
        if (!openRepairs(asset.getId()).isEmpty())
        {
            throw new ServiceException("该资产存在未完结维修单，请先完结");
        }

        AssetRepairRecord repair = new AssetRepairRecord();
        repair.setCompanyId(AssetConstants.DEFAULT_COMPANY_ID);
        repair.setRepairNo(businessCodeService.generate(RULE_CODE_REPAIR));
        repair.setAssetId(asset.getId());
        repair.setAssetCode(asset.getAssetCode());
        repair.setAssetName(asset.getAssetName());
        repair.setSourceType(SOURCE_MANUAL);
        repair.setFaultType(dto.getFaultType());
        repair.setFaultDesc(faultDesc);
        repair.setRepairStatus(REPAIR_PENDING);
        repair.setRepairCost(BigDecimal.ZERO);
        repairMapper.insert(repair);

        markAssetRepairing(asset);
        return repair.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void startRepair(Long id)
    {
        AssetRepairRecord repair = requireRepairForUpdate(id);
        if (!REPAIR_PENDING.equals(repair.getRepairStatus()))
        {
            throw new ServiceException("仅待维修工单可以开始维修");
        }
        LocalDateTime startTime = LocalDateTime.now();
        int rows = repairMapper.update(null, new LambdaUpdateWrapper<AssetRepairRecord>()
                .eq(AssetRepairRecord::getId, repair.getId())
                .eq(AssetRepairRecord::getRepairStatus, REPAIR_PENDING)
                .set(AssetRepairRecord::getRepairStatus, REPAIR_IN_PROGRESS)
                .set(AssetRepairRecord::getStartTime, startTime)
                .set(AssetRepairRecord::getUpdateBy, AssetAuditSupport.currentOperator())
                .set(AssetRepairRecord::getUpdateByName, AssetAuditSupport.currentOperatorName())
                .set(AssetRepairRecord::getGmtModified, new Date()));
        if (rows <= 0)
        {
            throw new ServiceException("维修工单状态已变更，请刷新后重试：" + repair.getId());
        }
        repair.setRepairStatus(REPAIR_IN_PROGRESS);
        repair.setStartTime(startTime);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void completeRepair(AssetRepairCompleteDTO dto)
    {
        if (dto == null || dto.getId() == null)
        {
            throw new ServiceException("维修工单不能为空");
        }
        AssetRepairRecord repair = requireRepairForUpdate(dto.getId());
        requireOpenRepair(repair);

        // 总成本口径（design §3.6）：other_cost 由人工填，备件成本只取已过账出库单快照；
        // 完结时未过账的草稿不计入快照，留给详情页的 currentPartCost 提示差异。
        // 金额统一 2 位：issue_qty/unit_cost 是 6 位，不显式舍入会让 delta 出现分以下假差异
        BigDecimal otherCost = nvl(dto.getOtherCost()).setScale(2, RoundingMode.HALF_UP);
        BigDecimal partCost = nvl(partMapper.sumPostedCostByRepair(repair.getId())).setScale(2, RoundingMode.HALF_UP);
        BigDecimal cost = otherCost.add(partCost);
        LocalDateTime completedTime = LocalDateTime.now();
        Integer downtimeMinutes = downtimeMinutes(repair.getStartTime(), completedTime);
        int rows = repairMapper.update(null, new LambdaUpdateWrapper<AssetRepairRecord>()
                .eq(AssetRepairRecord::getId, repair.getId())
                .in(AssetRepairRecord::getRepairStatus, Arrays.asList(REPAIR_PENDING, REPAIR_IN_PROGRESS))
                .set(AssetRepairRecord::getRepairStatus, REPAIR_COMPLETED)
                .set(AssetRepairRecord::getRepairPersonName, dto.getRepairPersonName())
                .set(AssetRepairRecord::getOtherCost, otherCost)
                .set(AssetRepairRecord::getRepairCost, cost)
                .set(AssetRepairRecord::getSolutionDesc, dto.getSolutionDesc())
                .set(AssetRepairRecord::getCompletedTime, completedTime)
                .set(downtimeMinutes != null, AssetRepairRecord::getDowntimeMinutes, downtimeMinutes)
                .set(AssetRepairRecord::getUpdateBy, AssetAuditSupport.currentOperator())
                .set(AssetRepairRecord::getUpdateByName, AssetAuditSupport.currentOperatorName())
                .set(AssetRepairRecord::getGmtModified, new Date()));
        if (rows <= 0)
        {
            throw new ServiceException("维修工单状态已变更，请刷新后重试：" + repair.getId());
        }
        repair.setRepairStatus(REPAIR_COMPLETED);
        repair.setRepairPersonName(dto.getRepairPersonName());
        repair.setOtherCost(otherCost);
        repair.setRepairCost(cost);
        repair.setSolutionDesc(dto.getSolutionDesc());
        repair.setCompletedTime(completedTime);
        if (downtimeMinutes != null)
        {
            repair.setDowntimeMinutes(downtimeMinutes);
        }

        // 资产恢复：锁行后按保管人回到在用/闲置；已报废或已删除则不动
        AssetInfo asset = assetInfoMapper.selectByIdForUpdate(repair.getAssetId());
        if (asset == null || DEL_FLAG_DELETED.equals(asset.getDelFlag())
                || STATUS_SCRAPPED.equals(asset.getAssetStatus()))
        {
            return;
        }
        String targetStatus = asset.getCustodianId() != null ? STATUS_IN_USE : STATUS_IDLE;
        int assetRows = assetInfoMapper.update(null, new LambdaUpdateWrapper<AssetInfo>()
                .eq(AssetInfo::getId, asset.getId())
                .set(AssetInfo::getAssetStatus, targetStatus)
                .set(AssetInfo::getUpdateBy, AssetAuditSupport.currentOperator())
                .set(AssetInfo::getUpdateByName, AssetAuditSupport.currentOperatorName())
                .set(AssetInfo::getGmtModified, new Date()));
        if (assetRows <= 0)
        {
            throw new ServiceException("资产不存在或已删除：" + asset.getId());
        }
        asset.setAssetStatus(targetStatus);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void markUnrepairable(Long id, String reason)
    {
        AssetRepairRecord repair = requireRepairForUpdate(id);
        requireOpenRepair(repair);

        String solutionDesc = requireText(reason, "无法修复原因不能为空");
        LocalDateTime completedTime = LocalDateTime.now();
        Integer downtimeMinutes = downtimeMinutes(repair.getStartTime(), completedTime);
        int rows = repairMapper.update(null, new LambdaUpdateWrapper<AssetRepairRecord>()
                .eq(AssetRepairRecord::getId, repair.getId())
                .in(AssetRepairRecord::getRepairStatus, Arrays.asList(REPAIR_PENDING, REPAIR_IN_PROGRESS))
                .set(AssetRepairRecord::getRepairStatus, REPAIR_UNREPAIRABLE)
                .set(AssetRepairRecord::getSolutionDesc, solutionDesc)
                .set(AssetRepairRecord::getCompletedTime, completedTime)
                .set(downtimeMinutes != null, AssetRepairRecord::getDowntimeMinutes, downtimeMinutes)
                .set(AssetRepairRecord::getUpdateBy, AssetAuditSupport.currentOperator())
                .set(AssetRepairRecord::getUpdateByName, AssetAuditSupport.currentOperatorName())
                .set(AssetRepairRecord::getGmtModified, new Date()));
        if (rows <= 0)
        {
            throw new ServiceException("维修工单状态已变更，请刷新后重试：" + repair.getId());
        }
        repair.setRepairStatus(REPAIR_UNREPAIRABLE);
        repair.setSolutionDesc(solutionDesc);
        repair.setCompletedTime(completedTime);
        if (downtimeMinutes != null)
        {
            repair.setDowntimeMinutes(downtimeMinutes);
        }
        // 资产保持 REPAIRING，等待报废流程处置
    }

    @Override
    public IPage<AssetRepairRecord> selectRepairPage(Page<AssetRepairRecord> page, AssetRepairRecord query)
    {
        LambdaQueryWrapper<AssetRepairRecord> wrapper = new LambdaQueryWrapper<AssetRepairRecord>()
                .eq(AssetRepairRecord::getCompanyId, AssetConstants.DEFAULT_COMPANY_ID);
        if (query != null)
        {
            if (StringUtils.isNotEmpty(query.getRepairNo()))
            {
                wrapper.like(AssetRepairRecord::getRepairNo, query.getRepairNo().trim());
            }
            if (StringUtils.isNotEmpty(query.getAssetCode()))
            {
                wrapper.like(AssetRepairRecord::getAssetCode, query.getAssetCode().trim());
            }
            if (StringUtils.isNotEmpty(query.getAssetName()))
            {
                wrapper.like(AssetRepairRecord::getAssetName, query.getAssetName().trim());
            }
            if (StringUtils.isNotEmpty(query.getFaultType()))
            {
                wrapper.eq(AssetRepairRecord::getFaultType, query.getFaultType().trim());
            }
            if (query.getAssetId() != null)
            {
                wrapper.eq(AssetRepairRecord::getAssetId, query.getAssetId());
            }
            if (StringUtils.isNotEmpty(query.getRepairStatus()))
            {
                wrapper.eq(AssetRepairRecord::getRepairStatus, query.getRepairStatus());
            }
            if (StringUtils.isNotEmpty(query.getSourceType()))
            {
                wrapper.eq(AssetRepairRecord::getSourceType, query.getSourceType());
            }
            // 日期范围沿用 beginTime/endTime 键名，按创建时间过滤；结束日按次日零点开区间
            Map<String, Object> params = query.getParams();
            Date begin = toDateSafely(params.get("beginTime"));
            Date end = toDateSafely(params.get("endTime"));
            if (begin != null)
            {
                wrapper.ge(AssetRepairRecord::getGmtCreate, begin);
            }
            if (end != null)
            {
                wrapper.lt(AssetRepairRecord::getGmtCreate, endExclusive(end));
            }
        }
        wrapper.orderByDesc(AssetRepairRecord::getGmtCreate).orderByDesc(AssetRepairRecord::getId);
        return repairMapper.selectPage(page, wrapper);
    }

    @Override
    public AssetRepairRecord selectRepairDetail(Long id)
    {
        AssetRepairRecord repair = repairMapper.selectOne(new LambdaQueryWrapper<AssetRepairRecord>()
                .eq(AssetRepairRecord::getId, id)
                .eq(AssetRepairRecord::getCompanyId, AssetConstants.DEFAULT_COMPANY_ID));
        if (repair == null)
        {
            throw new ServiceException("维修工单不存在：" + id);
        }
        return repair;
    }

    @Override
    public AssetRepairCostVO selectRepairCost(Long repairId)
    {
        AssetRepairRecord repair = selectRepairDetail(repairId);
        AssetRepairCostVO vo = new AssetRepairCostVO();
        vo.setRepairId(repair.getId());
        vo.setRepairStatus(repair.getRepairStatus());
        vo.setOtherCost(nvl(repair.getOtherCost()).setScale(2, RoundingMode.HALF_UP));
        vo.setCurrentPartCost(nvl(partMapper.sumPostedCostByRepair(repair.getId())).setScale(2, RoundingMode.HALF_UP));
        // 只有完结工单才有总成本快照：无法修复工单不写 repair_cost，反推会得到负数，不能当成缺额
        if (REPAIR_COMPLETED.equals(repair.getRepairStatus()) && repair.getRepairCost() != null)
        {
            BigDecimal partCost = repair.getRepairCost().subtract(vo.getOtherCost()).max(BigDecimal.ZERO);
            vo.setPartCost(partCost);
            vo.setTotalCost(repair.getRepairCost());
            vo.setDelta(vo.getCurrentPartCost().subtract(partCost));
        }
        return vo;
    }

    @Override
    public BigDecimal selectAssetPartCost(Long assetId)
    {
        if (assetId == null)
        {
            throw new ServiceException("资产不能为空");
        }
        return nvl(partMapper.sumPostedCostByAsset(assetId)).setScale(2, RoundingMode.HALF_UP);
    }

    /** null 当 0，避免 COALESCE 在测试替身与空结果下失效 */
    private static BigDecimal nvl(BigDecimal value)
    {
        return value == null ? BigDecimal.ZERO : value;
    }

    /** 停机分钟 = 完工时间 - 开始维修时间；未开始过（无 startTime）的工单不开算，返回 null */
    private static Integer downtimeMinutes(LocalDateTime startTime, LocalDateTime completedTime)
    {
        if (startTime == null)
        {
            return null;
        }
        return (int) Duration.between(startTime, completedTime).toMinutes();
    }

    /** 同资产未完结工单（PENDING/REPAIRING），按主键升序 */
    private List<AssetRepairRecord> openRepairs(Long assetId)
    {
        return repairMapper.selectList(new LambdaQueryWrapper<AssetRepairRecord>()
                .eq(AssetRepairRecord::getCompanyId, AssetConstants.DEFAULT_COMPANY_ID)
                .eq(AssetRepairRecord::getAssetId, assetId)
                .in(AssetRepairRecord::getRepairStatus, Arrays.asList(REPAIR_PENDING, REPAIR_IN_PROGRESS))
                .orderByAsc(AssetRepairRecord::getId));
    }

    /** 锁工单并校验存在 */
    private AssetRepairRecord requireRepairForUpdate(Long id)
    {
        if (id == null)
        {
            throw new ServiceException("维修工单不能为空");
        }
        AssetRepairRecord repair = repairMapper.selectByIdForUpdate(id);
        if (repair == null)
        {
            throw new ServiceException("维修工单不存在：" + id);
        }
        return repair;
    }

    /** 仅未完结工单允许完结/无法修复 */
    private void requireOpenRepair(AssetRepairRecord repair)
    {
        if (!REPAIR_PENDING.equals(repair.getRepairStatus())
                && !REPAIR_IN_PROGRESS.equals(repair.getRepairStatus()))
        {
            throw new ServiceException("工单已完结，不允许重复操作");
        }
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
