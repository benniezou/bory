package com.bory.qc.service.impl;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.inventory.domain.InventoryBalance;
import com.bory.inventory.domain.dto.QcTransitionCommand;
import com.bory.inventory.domain.dto.QcTransitionLine;
import com.bory.inventory.mapper.InventoryBalanceMapper;
import com.bory.inventory.service.IInventoryPostingService;
import com.bory.qc.domain.QcInspLot;
import com.bory.qc.domain.QcInspStockLink;
import com.bory.qc.domain.QcNcr;
import com.bory.qc.domain.dto.QcNcrDisposeDTO;
import com.bory.qc.mapper.QcInspLotMapper;
import com.bory.qc.mapper.QcInspStockLinkMapper;
import com.bory.qc.mapper.QcNcrMapper;
import com.bory.qc.service.IQcNcrService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

/**
 * 不合格品单服务实现
 * <p>
 * 处置映射（design 4.3）：RTV/SCRAP → HOLD 转 REJECTED；CONCESSION/DOWNGRADE → HOLD 转 AVAILABLE；
 * REWORK 不移动库存，冻结量保留待复检。处置前按 NCR 关联的检验批取桥接行，
 * 再以源待检余额的六维（物料/仓库/库区/库位/批次）锁定 HOLD 余额行后调用库存转换。
 * </p>
 *
 * @author bory
 * @date 2026-12-01
 */
@Service
public class QcNcrServiceImpl implements IQcNcrService
{
    /** NCR 状态 */
    private static final String STATUS_OPEN = "OPEN";
    private static final String STATUS_REVIEWING = "REVIEWING";
    private static final String STATUS_DISPOSING = "DISPOSING";
    private static final String STATUS_CLOSED = "CLOSED";

    /** 处置方式 */
    private static final String DISPOSITION_RTV = "RTV";
    private static final String DISPOSITION_REWORK = "REWORK";
    private static final String DISPOSITION_CONCESSION = "CONCESSION";
    private static final String DISPOSITION_SCRAP = "SCRAP";
    private static final String DISPOSITION_DOWNGRADE = "DOWNGRADE";

    /** 库存状态 */
    private static final String STOCK_HOLD = "HOLD";
    private static final String STOCK_AVAILABLE = "AVAILABLE";
    private static final String STOCK_REJECTED = "REJECTED";

    @Autowired
    private QcNcrMapper ncrMapper;

    @Autowired
    private QcInspStockLinkMapper linkMapper;

    @Autowired
    private QcInspLotMapper lotMapper;

    @Autowired
    private InventoryBalanceMapper balanceMapper;

    @Autowired
    private IInventoryPostingService inventoryPostingService;

    @Override
    public IPage<QcNcr> selectNcrPage(Page<QcNcr> page, QcNcr query)
    {
        QcNcr q = query == null ? new QcNcr() : query;
        LambdaQueryWrapper<QcNcr> wrapper = new LambdaQueryWrapper<QcNcr>()
                .like(StringUtils.hasText(q.getNcrNo()), QcNcr::getNcrNo, q.getNcrNo())
                .like(StringUtils.hasText(q.getMaterialCode()), QcNcr::getMaterialCode, q.getMaterialCode())
                .like(StringUtils.hasText(q.getBatchNo()), QcNcr::getBatchNo, q.getBatchNo())
                .eq(q.getInspId() != null, QcNcr::getInspId, q.getInspId())
                .eq(q.getSupplierId() != null, QcNcr::getSupplierId, q.getSupplierId())
                .eq(StringUtils.hasText(q.getNcrStatus()), QcNcr::getNcrStatus, q.getNcrStatus())
                .eq(StringUtils.hasText(q.getDispositionType()), QcNcr::getDispositionType, q.getDispositionType())
                .eq(StringUtils.hasText(q.getDefectLevel()), QcNcr::getDefectLevel, q.getDefectLevel())
                .orderByDesc(QcNcr::getGmtCreate)
                .orderByDesc(QcNcr::getId);
        return ncrMapper.selectPage(page, wrapper);
    }

    @Override
    public QcNcr selectNcrById(Long id)
    {
        QcNcr ncr = id == null ? null : ncrMapper.selectById(id);
        if (ncr == null)
        {
            throw new ServiceException("不合格品单不存在或已删除");
        }
        return ncr;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void submitReview(Long id, String operator)
    {
        QcNcr ncr = lockNcr(id);
        if (!STATUS_OPEN.equals(ncr.getNcrStatus()))
        {
            throw new ServiceException("只有待评审的不合格品单可以提交评审");
        }
        ncr.setNcrStatus(STATUS_REVIEWING);
        ncr.setHandlerName(operator);
        ncr.setUpdateBy(operator);
        ncrMapper.updateById(ncr);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void approveReview(Long id, String operator)
    {
        QcNcr ncr = lockNcr(id);
        if (!STATUS_REVIEWING.equals(ncr.getNcrStatus()))
        {
            throw new ServiceException("只有评审中的不合格品单可以审批通过");
        }
        ncr.setNcrStatus(STATUS_DISPOSING);
        ncr.setHandlerName(operator);
        ncr.setUpdateBy(operator);
        ncrMapper.updateById(ncr);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void rejectReview(Long id, String operator)
    {
        QcNcr ncr = lockNcr(id);
        if (!STATUS_REVIEWING.equals(ncr.getNcrStatus()))
        {
            throw new ServiceException("只有评审中的不合格品单可以驳回");
        }
        ncr.setNcrStatus(STATUS_OPEN);
        ncr.setHandlerName(operator);
        ncr.setUpdateBy(operator);
        ncrMapper.updateById(ncr);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void dispose(QcNcrDisposeDTO dto, String operator)
    {
        if (dto == null || dto.getId() == null)
        {
            throw new ServiceException("不合格品单ID不能为空");
        }
        if (!StringUtils.hasText(dto.getDispositionType()))
        {
            throw new ServiceException("处置方式不能为空");
        }
        String targetStatus = resolveTargetStatus(dto.getDispositionType());
        QcNcr ncr = lockNcr(dto.getId());
        if (STATUS_CLOSED.equals(ncr.getNcrStatus()))
        {
            throw new ServiceException("该不合格品单已关闭，请勿重复处置");
        }
        if (ncr.getInspId() != null && targetStatus != null)
        {
            moveHoldStock(ncr, targetStatus, dto.getDispositionType(), operator);
        }
        ncr.setDispositionType(dto.getDispositionType());
        ncr.setDispositionOpinion(dto.getDispositionOpinion());
        ncr.setQtyDisposed(nvl(ncr.getQtyNg()));
        ncr.setQtyHold(BigDecimal.ZERO);
        ncr.setNcrStatus(STATUS_CLOSED);
        ncr.setClosedAt(new Date());
        ncr.setHandlerName(operator);
        ncr.setUpdateBy(operator);
        ncrMapper.updateById(ncr);
    }

    @Override
    public Map<String, Object> selectStats()
    {
        Map<String, Object> stats = new LinkedHashMap<>();
        stats.put("openCount", countByStatus(STATUS_OPEN));
        stats.put("reviewingCount", countByStatus(STATUS_REVIEWING));
        stats.put("disposingCount", countByStatus(STATUS_DISPOSING));
        stats.put("closedCount", countByStatus(STATUS_CLOSED));
        stats.put("openHoldQty", sumOpenHoldQty());
        return stats;
    }

    /**
     * 处置方式到库存目标状态的映射；REWORK 返回 null 表示不移动库存。
     */
    private String resolveTargetStatus(String dispositionType)
    {
        switch (dispositionType)
        {
            case DISPOSITION_RTV:
            case DISPOSITION_SCRAP:
                return STOCK_REJECTED;
            case DISPOSITION_CONCESSION:
            case DISPOSITION_DOWNGRADE:
                return STOCK_AVAILABLE;
            case DISPOSITION_REWORK:
                return null;
            default:
                throw new ServiceException("不支持的处置方式: " + dispositionType);
        }
    }

    /**
     * 按检验批桥接行逐行把 HOLD 余额转到目标状态：
     * 先用待检余额行还原六维，再按六维锁定 HOLD 行，避免多库位串行时错行。
     */
    private void moveHoldStock(QcNcr ncr, String targetStatus, String dispositionType, String operator)
    {
        QcInspLot lot = lotMapper.selectById(ncr.getInspId());
        if (lot == null)
        {
            throw new ServiceException("不合格品单关联的检验批不存在或已删除");
        }
        List<QcInspStockLink> links = linkMapper.selectList(new LambdaQueryWrapper<QcInspStockLink>()
                .eq(QcInspStockLink::getInspId, ncr.getInspId())
                .orderByAsc(QcInspStockLink::getId));
        if (links == null || links.isEmpty())
        {
            return;
        }
        List<QcTransitionLine> lines = new ArrayList<>();
        List<QcInspStockLink> disposedLinks = new ArrayList<>();
        int lineNo = 0;
        for (QcInspStockLink link : links)
        {
            BigDecimal holdQty = nvl(link.getQtyHold());
            if (holdQty.signum() <= 0)
            {
                continue;
            }
            InventoryBalance pending = balanceMapper.selectById(link.getStockId());
            if (pending == null)
            {
                throw new ServiceException("检验批关联的待检库存余额不存在，无法处置");
            }
            InventoryBalance hold = balanceMapper.selectForUpdate(pending.getMaterialId(),
                    pending.getWarehouseSiteId(), pending.getZoneSiteId(), pending.getLocationSiteId(),
                    pending.getLotNo(), STOCK_HOLD);
            if (hold == null)
            {
                throw new ServiceException("未找到对应的冻结库存行，无法处置");
            }
            lineNo++;
            QcTransitionLine line = new QcTransitionLine();
            line.setLineNo(lineNo);
            line.setSourceBalanceId(hold.getId());
            line.setFromStatus(STOCK_HOLD);
            line.setToStatus(targetStatus);
            line.setQty(holdQty);
            line.setRemark("NCR " + ncr.getNcrNo() + " 处置: " + dispositionType);
            lines.add(line);
            disposedLinks.add(link);
        }
        if (lines.isEmpty())
        {
            return;
        }
        QcTransitionCommand command = new QcTransitionCommand();
        command.setInspId(lot.getId());
        command.setInspNo(lot.getInspNo());
        command.setEventKey(ncr.getNcrNo());
        command.setOperator(operator);
        command.setLines(lines);
        inventoryPostingService.postQcStatusTransition(command);

        // 冻结量已转出：桥接行 qty_hold 清零，已判不合格数量保留判定值
        for (QcInspStockLink link : disposedLinks)
        {
            link.setQtyHold(BigDecimal.ZERO);
            link.setUpdateBy(operator);
            linkMapper.updateById(link);
        }
    }

    private QcNcr lockNcr(Long id)
    {
        if (id == null)
        {
            throw new ServiceException("不合格品单ID不能为空");
        }
        QcNcr ncr = ncrMapper.selectByIdForUpdate(id);
        if (ncr == null)
        {
            throw new ServiceException("不合格品单不存在或已删除");
        }
        return ncr;
    }

    private Long countByStatus(String ncrStatus)
    {
        return ncrMapper.selectCount(new LambdaQueryWrapper<QcNcr>()
                .eq(QcNcr::getNcrStatus, ncrStatus));
    }

    /**
     * 未关闭单据的冻结总量（HOLD 库存余额的账面口径）。
     */
    private BigDecimal sumOpenHoldQty()
    {
        List<Map<String, Object>> rows = ncrMapper.selectMaps(new QueryWrapper<QcNcr>()
                .select("COALESCE(SUM(qty_hold), 0) AS holdQty")
                .ne("ncr_status", STATUS_CLOSED));
        if (rows == null || rows.isEmpty() || rows.get(0) == null)
        {
            return BigDecimal.ZERO;
        }
        Object value = rows.get(0).get("holdQty");
        return value instanceof BigDecimal ? (BigDecimal) value : BigDecimal.ZERO;
    }

    private BigDecimal nvl(BigDecimal value)
    {
        return value == null ? BigDecimal.ZERO : value;
    }
}
