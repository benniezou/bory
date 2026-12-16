package com.bory.mes.production.service.impl;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.StringUtils;
import com.bory.mes.production.domain.WorkCenter;
import com.bory.mes.production.mapper.WorkCenterMapper;
import com.bory.mes.production.service.IWorkCenterService;
import com.bory.gad.site.domain.Site;
import com.bory.gad.site.mapper.SiteMapper;
import com.bory.system.number.service.BusinessNumberService;
import com.bory.system.service.ISysDeleteLogService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 工作中心主档 Service 实现（Q089 / BORY-12-0168）
 * <p>
 * 编码口径与 Q048/Q062 对齐：主键由服务端预生成（编码日志按 business_id 反查），
 * 取号前先跑存量流水对齐守卫（迁移/手工导入的旧编码可能已占用序列下界），
 * 再由统一编码中心 WORK_CENTER 发号（WC-YYYYMM-XXXXX）。编码创建后不可改；
 * 删除为逻辑删除，且被有效报工单引用即拒绝（报工是过程事实，不随主档删除漂移）。
 * </p>
 *
 * @author bory
 * @date 2026-12-23
 */
@Service
public class WorkCenterServiceImpl implements IWorkCenterService
{
    /** 统一编码中心业务类型（sys_number_rule.rule_code='WORK_CENTER'） */
    private static final String BUSINESS_TYPE_WC = "WORK_CENTER";

    private static final String SITE_ENABLED = "ENABLED";

    private static final String DEL_EXIST = "0";

    @Autowired
    private WorkCenterMapper workCenterMapper;

    @Autowired
    private SiteMapper siteMapper;

    @Autowired
    private BusinessNumberService businessNumberService;

    @Autowired
    private ISysDeleteLogService deleteLogService;

    @Override
    public IPage<WorkCenter> selectWorkCenterPage(Page<WorkCenter> page, WorkCenter query)
    {
        WorkCenter q = query == null ? new WorkCenter() : query;
        LambdaQueryWrapper<WorkCenter> wrapper = new LambdaQueryWrapper<WorkCenter>()
                .like(StringUtils.hasText(q.getWcCode()), WorkCenter::getWcCode, q.getWcCode())
                .like(StringUtils.hasText(q.getWcName()), WorkCenter::getWcName, q.getWcName())
                .eq(q.getWorkshopSiteId() != null, WorkCenter::getWorkshopSiteId, q.getWorkshopSiteId())
                .eq(StringUtils.hasText(q.getStatus()), WorkCenter::getStatus, q.getStatus())
                .eq(StringUtils.hasText(q.getProductionLine()), WorkCenter::getProductionLine, q.getProductionLine())
                .orderByDesc(WorkCenter::getId);
        IPage<WorkCenter> result = workCenterMapper.selectPage(page, wrapper);
        fillWorkshopSiteNames(result.getRecords());
        return result;
    }

    @Override
    public WorkCenter selectWorkCenterById(Long id)
    {
        if (id == null)
        {
            throw new ServiceException("工作中心ID不能为空");
        }
        WorkCenter wc = workCenterMapper.selectById(id);
        if (wc != null)
        {
            fillWorkshopSiteNames(List.of(wc));
        }
        return wc;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public WorkCenter createWorkCenter(WorkCenter workCenter, String operator)
    {
        if (workCenter == null || !StringUtils.hasText(workCenter.getWcName()))
        {
            throw new ServiceException("工作中心名称不能为空");
        }
        requireSite(workCenter.getWorkshopSiteId());
        String status = StringUtils.hasText(workCenter.getStatus()) ? workCenter.getStatus() : STATUS_ENABLED;
        assertStatus(status);
        assertCapacity(workCenter.getStdDailyCapacity());
        if (StringUtils.hasText(workCenter.getWcCode()))
        {
            throw new ServiceException("工作中心编码由编码中心统一发号，请勿传入");
        }

        // 主键由服务端预生成（忽略前端入参）：编码日志可用 business_id 反查工作中心
        workCenter.setId(IdWorker.getId());
        workCenter.setDelFlag(DEL_EXIST);
        workCenter.setStatus(status);
        Map<String, Object> numberContext = new HashMap<>(2);
        alignSequenceWithExisting(numberContext);
        workCenter.setWcCode(businessNumberService.generate(BUSINESS_TYPE_WC, numberContext, workCenter.getId()));
        workCenter.setCreateBy(operator);
        workCenter.setUpdateBy(operator);
        workCenterMapper.insert(workCenter);
        return workCenter;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateWorkCenter(WorkCenter workCenter, String operator)
    {
        if (workCenter == null || workCenter.getId() == null)
        {
            throw new ServiceException("工作中心ID不能为空");
        }
        WorkCenter existing = workCenterMapper.selectById(workCenter.getId());
        if (existing == null)
        {
            throw new ServiceException("工作中心不存在或已删除");
        }
        if (!StringUtils.hasText(workCenter.getWcName()))
        {
            throw new ServiceException("工作中心名称不能为空");
        }
        requireSite(workCenter.getWorkshopSiteId());
        String status = StringUtils.hasText(workCenter.getStatus()) ? workCenter.getStatus() : existing.getStatus();
        assertStatus(status);
        assertCapacity(workCenter.getStdDailyCapacity());

        WorkCenter update = new WorkCenter();
        update.setId(existing.getId());
        // 编码/删除标志不随编辑入参变化
        update.setWcName(workCenter.getWcName());
        update.setWorkshopSiteId(workCenter.getWorkshopSiteId());
        update.setProductionLine(workCenter.getProductionLine());
        update.setShiftName(workCenter.getShiftName());
        update.setStdDailyCapacity(workCenter.getStdDailyCapacity());
        update.setCapacityUom(workCenter.getCapacityUom());
        update.setOwnerName(workCenter.getOwnerName());
        update.setStatus(status);
        update.setRemark(workCenter.getRemark());
        update.setUpdateBy(operator);
        workCenterMapper.updateById(update);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int deleteWorkCenterByIds(Long[] ids)
    {
        if (ids == null || ids.length == 0)
        {
            throw new ServiceException("请选择要删除的工作中心");
        }
        Set<Long> idSet = new LinkedHashSet<>();
        for (Long id : ids)
        {
            if (id != null)
            {
                idSet.add(id);
            }
        }
        if (idSet.isEmpty())
        {
            throw new ServiceException("请选择要删除的工作中心");
        }
        List<Long> wcIds = new ArrayList<>(idSet);
        List<Long> referenced = workCenterMapper.selectReferencedWcIds(wcIds);
        if (referenced != null && !referenced.isEmpty())
        {
            String codes = workCenterMapper.selectBatchIds(referenced).stream()
                    .map(WorkCenter::getWcCode).collect(Collectors.joining("、"));
            throw new ServiceException("工作中心【" + codes + "】已被工序报工引用，不允许删除，可改为停用");
        }
        int count = 0;
        for (Long id : wcIds)
        {
            WorkCenter wc = workCenterMapper.selectById(id);
            if (wc == null)
            {
                continue;
            }
            Map<String, Object> snapshot = new LinkedHashMap<>();
            snapshot.put("id", wc.getId());
            snapshot.put("wcCode", wc.getWcCode());
            snapshot.put("wcName", wc.getWcName());
            snapshot.put("workshopSiteId", wc.getWorkshopSiteId());
            snapshot.put("stdDailyCapacity", wc.getStdDailyCapacity());
            snapshot.put("status", wc.getStatus());
            deleteLogService.record("MES", "WORK_CENTER", wc.getId(), wc.getWcCode(), snapshot, null, null);
            count += workCenterMapper.deleteById(id);
        }
        return count;
    }

    @Override
    public BigDecimal selectEnabledStdCapacity(Long workshopSiteId)
    {
        if (workshopSiteId == null)
        {
            return null;
        }
        List<WorkCenter> centers = workCenterMapper.selectEnabledBySiteIds(List.of(workshopSiteId));
        BigDecimal total = BigDecimal.ZERO;
        for (WorkCenter wc : centers)
        {
            if (wc.getStdDailyCapacity() != null && wc.getStdDailyCapacity().signum() > 0)
            {
                total = total.add(wc.getStdDailyCapacity());
            }
        }
        return total.signum() > 0 ? total : null;
    }

    @Override
    public List<WorkCenter> selectEnabledBySiteIds(List<Long> siteIds)
    {
        if (siteIds == null || siteIds.isEmpty())
        {
            return List.of();
        }
        return workCenterMapper.selectEnabledBySiteIds(siteIds);
    }

    /** 站点校验：存在且启用（与工单侧 requireSite 同口径，停用车间不允许挂新工作中心） */
    private void requireSite(Long siteId)
    {
        if (siteId == null)
        {
            throw new ServiceException("所属车间不能为空");
        }
        Site site = siteMapper.selectById(siteId);
        if (site == null)
        {
            throw new ServiceException("所属车间不存在或已删除");
        }
        if (!SITE_ENABLED.equals(site.getStatus()))
        {
            throw new ServiceException("所属车间【" + site.getSiteName() + "】已停用");
        }
    }

    private void assertStatus(String status)
    {
        if (!STATUS_ENABLED.equals(status) && !STATUS_DISABLED.equals(status))
        {
            throw new ServiceException("状态只能为 ENABLED（启用）或 DISABLED（停用）");
        }
    }

    private void assertCapacity(BigDecimal capacity)
    {
        if (capacity != null && capacity.signum() < 0)
        {
            throw new ServiceException("标准产能不能为负数");
        }
    }

    /**
     * 通用取号守卫（BORY-12-0119 同口径）：存量工作中心编码可能来自迁移/手工导入，
     * 序列落后表内最大流水时先抬升下界再发号，避免撞 uk_wc_code。
     */
    private void alignSequenceWithExisting(Map<String, Object> numberContext)
    {
        String preview = businessNumberService.preview(BUSINESS_TYPE_WC, numberContext);
        if (!StringUtils.hasText(preview))
        {
            return;
        }
        int serialSeparator = preview.lastIndexOf('-');
        if (serialSeparator < 0 || serialSeparator == preview.length() - 1)
        {
            return;
        }
        Long maxSerial = workCenterMapper.selectMaxWcSerial(preview.substring(0, serialSeparator + 1));
        if (maxSerial != null && maxSerial > 0)
        {
            businessNumberService.ensureMinimum(BUSINESS_TYPE_WC, numberContext, maxSerial);
        }
    }

    /** 车间名称展示回填（主档不存快照列，改名即时生效） */
    private void fillWorkshopSiteNames(List<WorkCenter> rows)
    {
        if (rows == null || rows.isEmpty())
        {
            return;
        }
        List<Long> siteIds = rows.stream().map(WorkCenter::getWorkshopSiteId)
                .filter(java.util.Objects::nonNull).distinct().toList();
        if (siteIds.isEmpty())
        {
            return;
        }
        Map<Long, String> names = siteMapper.selectBatchIds(siteIds).stream()
                .collect(Collectors.toMap(Site::getId, Site::getSiteName, (a, b) -> a));
        for (WorkCenter wc : rows)
        {
            if (wc.getWorkshopSiteId() != null)
            {
                wc.setWorkshopSiteName(names.get(wc.getWorkshopSiteId()));
            }
        }
    }
}
