package com.bory.mes.production.service.impl;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.core.domain.entity.SysUser;
import com.bory.common.event.ProductionOrderStatusEvent;
import com.bory.common.exception.ServiceException;
import com.bory.inventory.domain.InventoryBalance;
import com.bory.inventory.domain.InventoryIssue;
import com.bory.inventory.domain.InventoryIssueItem;
import com.bory.inventory.domain.InventoryReservation;
import com.bory.inventory.domain.StockReceipt;
import com.bory.inventory.domain.StockReceiptItem;
import com.bory.inventory.domain.dto.ReceiptPostRequest;
import com.bory.inventory.domain.dto.ReserveFifoCommand;
import com.bory.inventory.service.IInventoryAllocationService;
import com.bory.inventory.service.IInventoryIssueService;
import com.bory.inventory.service.IInventoryPostingService;
import com.bory.inventory.service.IInventoryReservationService;
import com.bory.inventory.service.IStockReceiptService;
import com.bory.gad.eam.domain.EamEquipment;
import com.bory.gad.eam.mapper.EamEquipmentMapper;
import com.bory.mes.mold.domain.Mold;
import com.bory.mes.mold.domain.MoldUsage;
import com.bory.mes.mold.domain.dto.StartUsageDTO;
import com.bory.mes.mold.mapper.MoldMapper;
import com.bory.mes.mold.service.IMoldUsageService;
import com.bory.material.domain.Material;
import com.bory.material.domain.MaterialBom;
import com.bory.material.domain.MaterialBomItem;
import com.bory.material.domain.vo.MaterialBomTreeNodeVO;
import com.bory.material.service.IMaterialBomEngineService;
import com.bory.material.service.IMaterialBomService;
import com.bory.material.service.MaterialInfoFiller;
import com.bory.mes.production.domain.MrpProductionSuggestion;
import com.bory.mes.production.domain.MrpPurchaseSuggestion;
import com.bory.mes.production.domain.ProdEmployee;
import com.bory.mes.production.domain.ProductionOrder;
import com.bory.mes.production.domain.ProductionOrderMaterial;
import com.bory.mes.production.domain.ProductionOrderMrpRel;
import com.bory.mes.production.domain.ProductionWorkReport;
import com.bory.mes.production.domain.WorkCenter;
import com.bory.mes.production.domain.dto.MoCompleteRequest;
import com.bory.mes.production.domain.dto.MoPickRequest;
import com.bory.mes.production.domain.vo.MoReleaseResultVO;
import com.bory.mes.production.domain.vo.WorkshopLoadVO;
import com.bory.mes.production.mapper.MrpProductionSuggestionMapper;
import com.bory.mes.production.mapper.MrpPurchaseSuggestionMapper;
import com.bory.mes.production.mapper.ProdEmployeeMapper;
import com.bory.mes.production.mapper.ProductionOrderMaterialMapper;
import com.bory.mes.production.mapper.ProductionOrderMapper;
import com.bory.mes.production.mapper.ProductionOrderMrpRelMapper;
import com.bory.mes.production.mapper.ProductionWorkReportMapper;
import com.bory.mes.production.mapper.WorkCenterMapper;
import com.bory.mes.production.service.IProductionOrderService;
import com.bory.mes.production.service.MrpLinkedRecalcService;
import com.bory.mes.production.service.ProductionOrderStateLogWriter;
import com.bory.qms.constant.QmsStatus;
import com.bory.qms.domain.QmQualityHold;
import com.bory.qms.service.IQualityHoldService;
import com.bory.gad.site.domain.Site;
import com.bory.gad.site.mapper.SiteMapper;
import com.bory.system.mapper.SysUserMapper;
import com.bory.system.number.service.BusinessNumberService;
import com.bory.system.service.ISysDeleteLogService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

/**
 * 生产工单服务实现
 * <p>
 * 本类只做两件事：维护工单自身的数量与状态，以及把库存动作翻译成 bory-inventory 的
 * 预占/出库/入库单据。库存数据一律经库存域服务读写，绝不直连 inv_balance / inv_transaction
 * 的 Mapper；锁料由库存分配服务按「先锁余额行再取权威可用量」的固定口径分配，避免快照读
 * 超锁后预占服务抛异常连带整个事务回滚；缺口同步落 mrp_purchase_suggestion，让计划员在
 * 一个入口就能看到齐套结论与待采购量。
 * </p>
 *
 * @author bory
 * @date 2026-12-01
 */
@Service
public class ProductionOrderServiceImpl implements IProductionOrderService
{
    /** 工单状态（字典 erp_mo_status） */
    private static final String MO_DRAFT = "DRAFT";

    private static final String MO_RELEASED = "RELEASED";

    private static final String MO_IN_PROGRESS = "IN_PROGRESS";

    private static final String MO_PARTIAL = "PARTIAL_COMPLETED";

    private static final String MO_COMPLETED = "COMPLETED";

    private static final String MO_CANCELLED = "CANCELLED";

    /** 暂停（Q096）：保留预占与齐套状态，恢复时按实况回到 RELEASED/IN_PROGRESS/PARTIAL_COMPLETED */
    private static final String MO_PAUSED = "PAUSED";

    /** 关闭（Q096）：终止未完数量并释放残留预占，属终态 */
    private static final String MO_CLOSED = "CLOSED";

    /** 暂停/关闭原因长度上限：超出直接拒绝，避免超长文本灌入状态日志扩展字段 */
    private static final int REASON_MAX_LENGTH = 200;

    /** 有效质量冻结状态（Q096 关闭前校验：完全冻结与部分释放均仍锁着产出） */
    private static final List<String> ACTIVE_QUALITY_HOLD_STATUSES = List.of(
            QmsStatus.HoldStatus.HELD, QmsStatus.HoldStatus.PARTIAL_RELEASE);

    /** 齐套状态（字典 erp_mo_reserve_status） */
    private static final String KIT_UNRESERVED = "UNRESERVED";

    private static final String KIT_PARTIAL = "PARTIAL";

    private static final String KIT_RESERVED = "RESERVED";

    private static final String KIT_RELEASED = "RELEASED";

    /** 工单类型 / 来源类型默认值（字典 erp_mo_type、erp_mo_source_type） */
    private static final String MO_TYPE_STANDARD = "STANDARD";

    private static final String SOURCE_MANUAL = "MANUAL";

    /** 供料方式（字典 erp_mo_supply_type） */
    private static final String SUPPLY_PICK = "PICK";

    private static final String SUPPLY_BACKFLUSH = "BACKFLUSH";

    /** BOM 供应方式（字典 erp_bom_supply_type）：2 倒冲扣料、3 虚拟件展开 */
    private static final String BOM_SUPPLY_BACKFLUSH = "2";

    private static final String BOM_SUPPLY_PHANTOM = "3";

    /** BOM 类型（字典 erp_bom_type）：1 制造 BOM，与 bory-md selectDefaultPublishedBom 口径一致 */
    private static final String BOM_TYPE_MANUFACTURE = "1";

    /** 编码业务类型：工单 / 报工 / MRP 建议（与 sys_number_rule.business_type 一致，不是 rule_code） */
    private static final String BUSINESS_TYPE_MO = "PRODUCTION_ORDER";

    private static final String BUSINESS_TYPE_REPORT = "WORK_REPORT";

    private static final String BUSINESS_TYPE_MRP = "MRP_SUGGESTION";

    /** 库存单据与预占统一的来源单据类型 */
    private static final String SOURCE_DOC_TYPE = "PRODUCTION_ORDER";

    /** 出库类型：生产领料；入库类型：生产入库 */
    private static final String ISSUE_TYPE_PICK = "PRODUCTION_PICK";

    private static final String RECEIPT_TYPE_PRODUCTION = "PRODUCTION";

    /** MRP 建议状态（字典 erp_mrp_status） */
    private static final String MRP_OPEN = "OPEN";

    private static final String MRP_IGNORED = "IGNORED";

    /** MRP 生产建议状态：已下推（字典 erp_mrp_status） */
    private static final String MPS_CONVERTED = "CONVERTED";

    private static final String STOCK_AVAILABLE = "AVAILABLE";

    private static final String SITE_ENABLED = "ENABLED";

    /** 工作中心启用态（Q089，与 site 主档口径一致） */
    private static final String WORK_CENTER_ENABLED = "ENABLED";

    /** sys_user 账号正常态（0正常 1停用，Q090 报工人员校验用） */
    private static final String USER_STATUS_NORMAL = "0";

    /** 生产人员档案启用态（Q090，与 work_center 主档口径一致） */
    private static final String EMPLOYEE_ENABLED = "ENABLED";

    /** 设备台账不可报工状态（字典 erp_equipment_status，Q091：故障维修/计划保养/已报废拒报） */
    private static final Set<String> EQUIPMENT_REPORT_BLOCKED =
            Set.of("REPAIRING", "MAINTENANCE", "SCRAPPED");

    /** 可自动上模的模具状态（Q091，与 AMS startUsage 口径一致） */
    private static final String MOLD_AVAILABLE = "AVAILABLE";

    /** 模具使用类型：生产（字典 erp_mold_usage_type） */
    private static final String USAGE_TYPE_PRODUCTION = "PRODUCTION";

    private static final String MATERIAL_NORMAL = "0";

    private static final String DEL_EXIST = "0";

    private static final String YES = "1";

    private static final BigDecimal HUNDRED = new BigDecimal("100");

    /** 数量统一保留 4 位小数（与表列 decimal(18,4) 对齐），单耗保留 6 位 */
    private static final int QTY_SCALE = 4;

    /** 数量列 decimal(18,4) 的整数位上限：达到 10^14 即溢出，入口直接拒绝 */
    private static final BigDecimal MAX_QTY = new BigDecimal("100000000000000");

    private static final int USAGE_SCALE = 6;

    /** 联动重算溯源时最多携带的受影响物料编码个数 */
    private static final int AFFECTED_ITEM_LIMIT = 20;

    private static final BigDecimal ZERO_QTY = BigDecimal.ZERO.setScale(QTY_SCALE);

    @Autowired
    private ProductionOrderMapper moMapper;

    @Autowired
    private ProductionOrderMaterialMapper moMaterialMapper;

    @Autowired
    private ProductionWorkReportMapper reportMapper;

    @Autowired
    private WorkCenterMapper workCenterMapper;

    /** 设备台账只读校验（Q091：报工 equipment_code 接 md_equipment） */
    @Autowired
    private EamEquipmentMapper eamEquipmentMapper;

    /** 模具主档只读校验（Q091：报工接 AMS 模具使用记录） */
    @Autowired
    private MoldMapper moldMapper;

    /** 模具使用服务（Q091：报工接续 USING 记录 / 自动上模走 AMS 唯一入口） */
    @Autowired
    private IMoldUsageService moldUsageService;

    /** Q090 报工人员事实源：sys_user 存在性校验 + 生产人员档案停用守卫 */
    @Autowired
    private SysUserMapper sysUserMapper;

    @Autowired
    private ProdEmployeeMapper prodEmployeeMapper;

    @Autowired
    private MrpPurchaseSuggestionMapper suggestionMapper;

    @Autowired
    private IInventoryAllocationService allocationService;

    @Autowired
    private SiteMapper siteMapper;

    @Autowired
    private MaterialInfoFiller materialInfoFiller;

    /** 统一业务编码引擎（替代旧编码中心 IBusinessCodeService） */
    @Autowired
    private BusinessNumberService businessNumberService;

    @Autowired
    private IMaterialBomService materialBomService;

    /** BOM 引擎（bory-md）：多层展开 + 循环引用守卫，工单用料快照的虚拟件穿透走这里 */
    @Autowired
    private IMaterialBomEngineService materialBomEngineService;

    @Autowired
    private IInventoryReservationService reservationService;

    @Autowired
    private IInventoryIssueService issueService;

    @Autowired
    private IStockReceiptService receiptService;

    @Autowired
    private IInventoryPostingService postingService;

    @Autowired
    private ProductionOrderStateLogWriter stateLogWriter;

    @Autowired
    private ISysDeleteLogService deleteLogService;

    @Autowired
    private MrpLinkedRecalcService linkedRecalcService;

    @Autowired
    private ProductionOrderMrpRelMapper relMapper;

    @Autowired
    private MrpProductionSuggestionMapper productionSuggestionMapper;

    /** 质量冻结事实源（Q096 关闭前校验：按产出物料 + 批次查有效冻结） */
    @Autowired
    private IQualityHoldService qualityHoldService;

    /** 状态变更事件发布器（Q094：联动 PMC 排程任务状态回写；裸构造的单测环境可为空） */
    @Autowired(required = false)
    private ApplicationEventPublisher eventPublisher;

    @Override
    public IPage<ProductionOrder> selectMoPage(Page<ProductionOrder> page, ProductionOrder query)
    {
        ProductionOrder q = query == null ? new ProductionOrder() : query;
        LambdaQueryWrapper<ProductionOrder> wrapper = new LambdaQueryWrapper<ProductionOrder>()
                .like(StringUtils.hasText(q.getMoNo()), ProductionOrder::getMoNo, q.getMoNo())
                .eq(StringUtils.hasText(q.getMoType()), ProductionOrder::getMoType, q.getMoType())
                .eq(StringUtils.hasText(q.getSourceType()), ProductionOrder::getSourceType, q.getSourceType())
                .eq(StringUtils.hasText(q.getMoStatus()), ProductionOrder::getMoStatus, q.getMoStatus())
                .eq(StringUtils.hasText(q.getMaterialReserveStatus()),
                        ProductionOrder::getMaterialReserveStatus, q.getMaterialReserveStatus())
                .eq(q.getProductId() != null, ProductionOrder::getProductId, q.getProductId())
                .like(StringUtils.hasText(q.getProductCode()), ProductionOrder::getProductCode, q.getProductCode())
                .like(StringUtils.hasText(q.getProductName()), ProductionOrder::getProductName, q.getProductName())
                .eq(q.getWorkshopSiteId() != null, ProductionOrder::getWorkshopSiteId, q.getWorkshopSiteId())
                .orderByDesc(ProductionOrder::getGmtCreate)
                .orderByDesc(ProductionOrder::getId);
        return moMapper.selectPage(page, wrapper);
    }

    @Override
    public ProductionOrder selectMoById(Long id)
    {
        ProductionOrder mo = moMapper.selectById(id);
        if (mo == null)
        {
            throw new ServiceException("生产工单不存在或已删除");
        }
        mo.setMaterials(loadLines(mo.getId()));
        mo.setReports(reportMapper.selectList(new LambdaQueryWrapper<ProductionWorkReport>()
                .eq(ProductionWorkReport::getMoId, mo.getId())
                .orderByAsc(ProductionWorkReport::getOperationSeq)
                .orderByAsc(ProductionWorkReport::getId)));
        return mo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createMo(ProductionOrder mo, String operator)
    {
        if (mo == null)
        {
            throw new ServiceException("生产工单不能为空");
        }
        if (mo.getProductId() == null)
        {
            throw new ServiceException("产出物料不能为空");
        }
        if (mo.getPlanQty() == null || mo.getPlanQty().signum() <= 0)
        {
            throw new ServiceException("计划数量必须大于 0");
        }
        // 排程日期允许缺省：开工默认今天、完工默认开工当天（库列为非空）
        if (mo.getPlanStartDate() == null)
        {
            mo.setPlanStartDate(LocalDate.now());
        }
        if (mo.getPlanEndDate() == null)
        {
            mo.setPlanEndDate(mo.getPlanStartDate());
        }
        assertPlanDates(mo);

        Material product = loadMaterial(mo.getProductId(), "产出物料");
        if (!MATERIAL_NORMAL.equals(product.getStatus()))
        {
            throw new ServiceException("产出物料【" + product.getMaterialCode() + "】已停用或淘汰，不能下达生产");
        }
        fillProductSnapshot(mo, product);
        fillSiteSnapshot(mo);

        if (!StringUtils.hasText(mo.getMoType()))
        {
            mo.setMoType(MO_TYPE_STANDARD);
        }
        if (!StringUtils.hasText(mo.getSourceType()))
        {
            mo.setSourceType(SOURCE_MANUAL);
        }
        if (mo.getPriority() == null)
        {
            mo.setPriority(5);
        }
        mo.setMoStatus(MO_DRAFT);
        mo.setMaterialReserveStatus(KIT_UNRESERVED);
        mo.setCompletedQty(ZERO_QTY);
        mo.setScrapQty(ZERO_QTY);
        mo.setActualStartTime(null);
        mo.setActualEndTime(null);

        List<ProductionOrderMaterial> lines = mo.getMaterials();
        if (lines == null || lines.isEmpty())
        {
            lines = expandDefaultBom(mo, product);
        }
        else
        {
            normalizeLines(mo, lines);
        }

        // 主键由服务端预生成（忽略前端入参）：编码日志可用 business_id 反查工单
        mo.setId(IdWorker.getId());
        mo.setDelFlag(DEL_EXIST);
        // 取号：与本次保存同事务（REQUIRED），工单插入失败时流水一并回滚；紧贴 insert 缩短行锁持有
        Map<String, Object> numberContext = buildMoNumberContext(mo);
        alignMoSequenceWithExisting(numberContext);        mo.setMoNo(businessNumberService.generate(BUSINESS_TYPE_MO, numberContext, mo.getId()));
        mo.setCreateBy(operator);
        mo.setUpdateBy(operator);
        moMapper.insert(mo);
        saveLines(mo.getId(), lines, operator);
        if (mo.getMrpSuggestionId() != null)
        {
            // MRP 下推建单留痕：批次号与来源建议写进日志，详情页可直接溯源
            stateLogWriter.write(mo, ProductionOrderStateLogWriter.EVENT_MRP_PUSH_CREATE, null, MO_DRAFT,
                    null, KIT_UNRESERVED, 0, mo.getMrpBatchNo(),
                    "{\"mrpSuggestionId\":\"" + mo.getMrpSuggestionId() + "\"}", operator);
        }
        return mo.getId();
    }

    /**
     * 组装工单编码上下文：只放「字段目录内 + 规则真正会用到」的字段。
     * <p>
     * sourceType（MANUAL/MRP_SUGGESTION）属于通用字段，V1 规则未引用；日后要让 MRP 下推单
     * 走独立单号，只需在规则里加条件，无需改动本方法。
     * </p>
     */
    private Map<String, Object> buildMoNumberContext(ProductionOrder mo)
    {
        Map<String, Object> context = new HashMap<>(4);
        context.put("sourceType", mo.getSourceType());
        return context;
    }

    /**
     * 发号序列自愈：迁移或手工导入的存量工单号可能已超过序列当前值，直接取号会撞 uk_mo_no。
     * 先按预览编码解析出当前周期前缀，查出存量最大流水并抬升序列；无存量时不做任何更新。
     */
    private void alignMoSequenceWithExisting(Map<String, Object> numberContext)
    {
        alignSequenceWithExisting(BUSINESS_TYPE_MO, numberContext, moMapper::selectMaxMoSerial);
    }

    /**
     * 通用取号守卫（BORY-12-0119）：存量业务单号由迁移/手工导入产生、序列落后于表内最大流水时，
     * generate 会发出已占用的单号并撞业务表唯一键（Duplicate entry 500）。取号前先按预览编码
     * 解析当前周期前缀，查出该前缀下存量最大流水并抬升序列下界（只升不降）；无存量时不做任何更新。
     * 与 {@code ProductionOrderServiceImpl#alignMoSequenceWithExisting} 同口径，覆盖报工与建议单取号。
     */
    private void alignSequenceWithExisting(String businessType, Map<String, Object> numberContext,
            java.util.function.Function<String, Long> maxSerialFinder)
    {
        String preview = businessNumberService.preview(businessType, numberContext);
        if (!StringUtils.hasText(preview))
        {
            return;
        }
        int serialSeparator = preview.lastIndexOf('-');
        if (serialSeparator < 0 || serialSeparator == preview.length() - 1)
        {
            return;
        }
        Long maxSerial = maxSerialFinder.apply(preview.substring(0, serialSeparator + 1));
        if (maxSerial != null && maxSerial > 0)
        {
            businessNumberService.ensureMinimum(businessType, numberContext, maxSerial);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateMo(ProductionOrder mo, String operator)
    {
        if (mo == null || mo.getId() == null)
        {
            throw new ServiceException("生产工单ID不能为空");
        }
        ProductionOrder existing = lockMo(mo.getId());
        if (!MO_DRAFT.equals(existing.getMoStatus()))
        {
            throw new ServiceException("仅草稿状态的工单允许修改，已下达工单请作废后重建");
        }
        if (mo.getProductId() == null)
        {
            mo.setProductId(existing.getProductId());
        }
        if (mo.getPlanQty() == null || mo.getPlanQty().signum() <= 0)
        {
            throw new ServiceException("计划数量必须大于 0");
        }
        if (mo.getPlanStartDate() == null)
        {
            mo.setPlanStartDate(existing.getPlanStartDate());
        }
        if (mo.getPlanEndDate() == null)
        {
            mo.setPlanEndDate(existing.getPlanEndDate());
        }
        assertPlanDates(mo);

        Material product = loadMaterial(mo.getProductId(), "产出物料");
        if (!MATERIAL_NORMAL.equals(product.getStatus()))
        {
            throw new ServiceException("产出物料【" + product.getMaterialCode() + "】已停用或淘汰，不能下达生产");
        }
        fillProductSnapshot(mo, product);
        fillSiteSnapshot(mo);
        // 单号、状态与数量台账不接受前端改写
        mo.setMoNo(existing.getMoNo());
        mo.setMoStatus(existing.getMoStatus());
        mo.setMaterialReserveStatus(existing.getMaterialReserveStatus());
        mo.setCompletedQty(existing.getCompletedQty());
        mo.setScrapQty(existing.getScrapQty());
        mo.setActualStartTime(existing.getActualStartTime());
        mo.setActualEndTime(existing.getActualEndTime());
        if (mo.getBomId() == null)
        {
            mo.setBomId(existing.getBomId());
            mo.setBomVersion(existing.getBomVersion());
        }
        if (mo.getPriority() == null)
        {
            mo.setPriority(existing.getPriority());
        }
        mo.setCreateBy(null);
        mo.setUpdateBy(operator);
        moMapper.updateById(mo);

        List<ProductionOrderMaterial> lines = mo.getMaterials();
        if (lines == null || lines.isEmpty())
        {
            // 未传用料行时只按新计划数量重算存量需求，单耗与损耗率保持不变
            recalcExistingLines(mo.getId(), mo.getPlanQty(), operator);
            return;
        }
        normalizeLines(mo, lines);
        // 唯一键 uk_mom_line(mo_id, line_no) 含逻辑删除行，整单替换必须物理删旧行
        moMaterialMapper.deleteByMoIdPhysical(mo.getId());
        saveLines(mo.getId(), lines, operator);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int deleteMoByIds(Long[] ids)
    {
        if (ids == null || ids.length == 0)
        {
            throw new ServiceException("请选择要删除的生产工单");
        }
        int count = 0;
        for (Long id : ids)
        {
            if (id == null)
            {
                continue;
            }
            ProductionOrder mo = lockMo(id);
            if (!MO_DRAFT.equals(mo.getMoStatus()))
            {
                throw new ServiceException("工单【" + mo.getMoNo() + "】已下达，不允许删除");
            }
            Map<String, Object> snapshot = new LinkedHashMap<>();
            snapshot.put("id", mo.getId());
            snapshot.put("moNo", mo.getMoNo());
            snapshot.put("productId", mo.getProductId());
            snapshot.put("productCode", mo.getProductCode());
            snapshot.put("productName", mo.getProductName());
            snapshot.put("planQty", mo.getPlanQty());
            snapshot.put("moStatus", mo.getMoStatus());
            deleteLogService.record("MES", "PRODUCTION_ORDER", mo.getId(), mo.getMoNo(), snapshot, null, null);
            moMaterialMapper.deleteByMoIdPhysical(id);
            // 删除前清理同工单号的历史删除行，避免 uk_mo_no 二次软删 1062
            moMapper.purgeDeletedOrderKeys(List.of(id));
            count += moMapper.deleteById(id);
        }
        return count;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public MoReleaseResultVO releaseMo(Long moId, Long warehouseSiteId, String operator)    {
        ProductionOrder mo = lockMo(moId);
        assertStatusIn(mo, "下达", MO_DRAFT, MO_RELEASED, MO_IN_PROGRESS, MO_PARTIAL);
        List<ProductionOrderMaterial> lines = loadLines(moId);
        if (lines.isEmpty())
        {
            throw new ServiceException("工单【" + mo.getMoNo() + "】没有用料行，不能下达");
        }

        Map<Long, List<InventoryReservation>> reservations = reservationsByLine(moId);
        Map<Long, MrpPurchaseSuggestion> openByMaterial = openSuggestions(moId);
        Map<Long, BigDecimal> requiredByMaterial = new LinkedHashMap<>();
        Map<Long, BigDecimal> shortageByMaterial = new LinkedHashMap<>();
        Map<Long, ProductionOrderMaterial> refLineByMaterial = new LinkedHashMap<>();
        BigDecimal totalRequired = ZERO_QTY;
        BigDecimal totalReserved = ZERO_QTY;
        int shortageLines = 0;

        for (ProductionOrderMaterial line : lines)
        {
            BigDecimal required = nvl(line.getRequiredQty());
            // 待锁定量 = 未领量 − 仍在锁的预占；已核销的预占已转成领料量，不能再算作锁料
            BigDecimal outstanding = unissuedOf(line);
            BigDecimal established = establishedQty(reservations.get(line.getId()));
            BigDecimal pending = outstanding.subtract(established);
            if (pending.signum() > 0)
            {
                Long warehouse = line.getIssueWarehouseSiteId() != null
                        ? line.getIssueWarehouseSiteId() : warehouseSiteId;
                if (warehouse == null)
                {
                    throw new ServiceException(String.format("第 %s 行物料【%s】未指定发料仓库，无法锁料",
                            lineNoLabel(line), line.getMaterialCode()));
                }
                BigDecimal got = reserveFifo(mo, line, warehouse, pending, operator);
                established = established.add(got);
                // 锁到的部分不再是缺口，只有库存不够的余额才生成建议
                pending = pending.subtract(got);
            }
            if (pending.signum() > 0)
            {
                // 同一物料可能被多行共用，毛需求与缺口都按物料累加（毛需求口径与 MRP 一致）
                requiredByMaterial.merge(line.getMaterialId(), outstanding, BigDecimal::add);
                shortageByMaterial.merge(line.getMaterialId(), scale(pending), BigDecimal::add);
                refLineByMaterial.putIfAbsent(line.getMaterialId(), line);
                shortageLines++;
            }

            if (established.compareTo(nvl(line.getReservedQty())) != 0)
            {
                ProductionOrderMaterial update = new ProductionOrderMaterial();
                update.setId(line.getId());
                update.setReservedQty(established);
                update.setUpdateBy(operator);
                moMaterialMapper.updateById(update);
            }
            totalRequired = totalRequired.add(required);
            totalReserved = totalReserved.add(established);
        }

        // 本次已齐套的物料，其历史 OPEN 建议随之失效
        for (Map.Entry<Long, MrpPurchaseSuggestion> entry : openByMaterial.entrySet())
        {
            if (!shortageByMaterial.containsKey(entry.getKey()))
            {
                ignoreSuggestion(entry.getValue(), "工单补锁后缺口消失，自动忽略", operator);
            }
        }

        List<MrpPurchaseSuggestion> suggestions = new ArrayList<>();
        // 取号守卫：建议单号存量可能高于序列（迁移/导入无编码日志），循环前对齐一次即可（BORY-12-0119）
        alignSequenceWithExisting(BUSINESS_TYPE_MRP, new HashMap<>(2),
                suggestionMapper::selectMaxSuggestionSerial);
        for (Map.Entry<Long, BigDecimal> entry : shortageByMaterial.entrySet())
        {
            ProductionOrderMaterial ref = refLineByMaterial.get(entry.getKey());
            BigDecimal shortage = scale(entry.getValue());
            // 建议面向采购，可用量取全仓口径
            BigDecimal available = scale(postingService.sumAvailable(entry.getKey(), null));
            MrpPurchaseSuggestion existing = openByMaterial.get(entry.getKey());
            if (existing == null)
            {
                MrpPurchaseSuggestion suggestion = new MrpPurchaseSuggestion();
                // 主键预生成：编码日志可用 business_id 反查建议单
                suggestion.setId(IdWorker.getId());
                suggestion.setSuggestionNo(businessNumberService.generate(BUSINESS_TYPE_MRP, new HashMap<>(2),
                        suggestion.getId()));
                suggestion.setSourceMoId(mo.getId());
                suggestion.setSourceMoNo(mo.getMoNo());
                suggestion.setMaterialId(ref.getMaterialId());
                suggestion.setMaterialCode(ref.getMaterialCode());
                suggestion.setMaterialName(ref.getMaterialName());
                suggestion.setBaseUnitId(ref.getBaseUnitId());
                suggestion.setBaseUom(ref.getBaseUom());
                suggestion.setGrossReqQty(scale(requiredByMaterial.get(entry.getKey())));
                suggestion.setAvailableStockQty(available);
                suggestion.setShortageQty(shortage);
                suggestion.setRequiredDate(mo.getPlanEndDate());
                suggestion.setStatus(MRP_OPEN);
                suggestion.setDelFlag(DEL_EXIST);
                suggestion.setRemark("工单下达锁料缺口");
                suggestion.setCreateBy(operator);
                suggestion.setUpdateBy(operator);
                suggestionMapper.insert(suggestion);
                suggestions.add(suggestion);
            }
            else
            {
                MrpPurchaseSuggestion update = new MrpPurchaseSuggestion();
                update.setId(existing.getId());
                update.setGrossReqQty(scale(requiredByMaterial.get(entry.getKey())));
                update.setAvailableStockQty(available);
                update.setShortageQty(shortage);
                update.setRequiredDate(mo.getPlanEndDate());
                update.setRemark("工单下达补锁更新缺口");
                update.setUpdateBy(operator);
                suggestionMapper.updateById(update);
                existing.setGrossReqQty(update.getGrossReqQty());
                existing.setAvailableStockQty(available);
                existing.setShortageQty(shortage);
                suggestions.add(existing);
            }
        }

        boolean kitted = shortageLines == 0;
        String kitStatus = totalReserved.signum() <= 0 ? KIT_UNRESERVED : (kitted ? KIT_RESERVED : KIT_PARTIAL);
        String fromMoStatus = mo.getMoStatus();
        String fromKitStatus = mo.getMaterialReserveStatus();
        boolean firstRelease = MO_DRAFT.equals(fromMoStatus);
        ProductionOrder update = new ProductionOrder();
        update.setId(mo.getId());
        update.setMaterialReserveStatus(kitStatus);
        // 缺口行数用于看板直接筛「缺几行」；齐套时间只在齐套时刷新，不齐套时保留历史值
        update.setKittingShortageCount(shortageLines);
        if (kitted)
        {
            update.setKittingReleasedTime(LocalDateTime.now());
        }
        if (firstRelease)
        {
            update.setMoStatus(MO_RELEASED);
        }
        update.setUpdateBy(operator);
        moMapper.updateById(update);

        String toMoStatus = firstRelease ? MO_RELEASED : fromMoStatus;
        stateLogWriter.write(mo, ProductionOrderStateLogWriter.EVENT_RELEASE, fromMoStatus, toMoStatus,
                fromKitStatus, kitStatus, firstRelease ? 1 : 0, mo.getMrpBatchNo(),
                "{\"shortageLines\":" + shortageLines + "}", operator);
        if (firstRelease)
        {
            // 草稿转已下达：本工单用料进入 MRP 需求池、产出进入供应池，需补算一轮
            linkedRecalcService.triggerAfterCommit(MrpLinkedRecalcService.TRIGGER_MO_RELEASE,
                    mo.getMoNo(), affectedItemsOf(mo, lines));
            // Q094：下达是真实状态变更（DRAFT→RELEASED），同事务联动 PMC 排程任务回写
            publishMoStatusEvent(mo.getId(), mo.getMoNo(), ProductionOrderStatusEvent.EVENT_RELEASE,
                    fromMoStatus, toMoStatus, operator);
        }

        MoReleaseResultVO vo = new MoReleaseResultVO();
        vo.setMoId(mo.getId());
        vo.setMoNo(mo.getMoNo());
        vo.setMoStatus(toMoStatus);
        vo.setMaterialReserveStatus(kitStatus);
        vo.setTotalRequiredQty(totalRequired);
        vo.setTotalReservedQty(totalReserved);
        vo.setKitted(kitted);
        vo.setShortageLineCount(shortageLines);
        vo.setSuggestions(suggestions);
        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public List<String> pickMaterials(MoPickRequest request, String operator)
    {
        if (request == null || request.getMoId() == null)
        {
            throw new ServiceException("生产工单ID不能为空");
        }
        ProductionOrder mo = lockMo(request.getMoId());
        assertStatusIn(mo, "领料", MO_RELEASED, MO_IN_PROGRESS, MO_PARTIAL);
        List<ProductionOrderMaterial> lines = loadLines(mo.getId());
        if (lines.isEmpty())
        {
            throw new ServiceException("工单【" + mo.getMoNo() + "】没有用料行，不能领料");
        }
        Map<Long, ProductionOrderMaterial> lineMap = new LinkedHashMap<>();
        for (ProductionOrderMaterial line : lines)
        {
            lineMap.put(line.getId(), line);
        }
        Map<Long, List<InventoryReservation>> reservations = reservationsByLine(mo.getId());

        List<PickSlice> slices = new ArrayList<>();
        if (request.getLines() == null || request.getLines().isEmpty())
        {
            for (ProductionOrderMaterial line : lines)
            {
                BigDecimal unissued = unissuedOf(line);
                if (unissued.signum() > 0)
                {
                    slices.addAll(splitPick(mo, line, unissued, reservations.getOrDefault(line.getId(), List.of())));
                }
            }
        }
        else
        {
            for (MoPickRequest.Line req : request.getLines())
            {
                if (req == null || req.getLineId() == null)
                {
                    throw new ServiceException("领料明细的行ID不能为空");
                }
                ProductionOrderMaterial line = lineMap.get(req.getLineId());
                if (line == null)
                {
                    throw new ServiceException("领料明细不属于该工单或已被删除");
                }
                if (req.getQty() == null || req.getQty().signum() <= 0)
                {
                    throw new ServiceException(String.format("第 %s 行领料数量必须大于 0", lineNoLabel(line)));
                }
                BigDecimal qty = scale(req.getQty());
                BigDecimal unissued = unissuedOf(line);
                if (qty.compareTo(unissued) > 0)
                {
                    throw new ServiceException(String.format("第 %s 行领料数量 %s 超过未领量 %s",
                            lineNoLabel(line), plain(qty), plain(unissued)));
                }
                List<PickSlice> lineSlices = splitPick(mo, line, qty,
                        reservations.getOrDefault(line.getId(), List.of()));
                applyManualDimension(lineSlices, req);
                slices.addAll(lineSlices);
            }
        }
        if (slices.isEmpty())
        {
            throw new ServiceException("没有需要领料的用料行（未领量均为 0）");
        }

        Map<Long, List<InventoryIssueItem>> itemsByWarehouse = new LinkedHashMap<>();
        for (PickSlice slice : slices)
        {
            itemsByWarehouse.computeIfAbsent(slice.warehouseSiteId(), key -> new ArrayList<>())
                    .add(slice.item());
        }

        LocalDate pickDate = request.getPickDate() == null ? LocalDate.now() : request.getPickDate();
        String remark = StringUtils.hasText(request.getRemark())
                ? request.getRemark() : "生产领料-" + mo.getMoNo();
        List<String> issueNos = new ArrayList<>();
        Map<Long, BigDecimal> pickedByLine = new HashMap<>();
        for (Map.Entry<Long, List<InventoryIssueItem>> entry : itemsByWarehouse.entrySet())
        {
            InventoryIssue issue = new InventoryIssue();
            issue.setIssueType(ISSUE_TYPE_PICK);
            issue.setSourceDocType(SOURCE_DOC_TYPE);
            issue.setSourceDocId(mo.getId());
            issue.setSourceDocNo(mo.getMoNo());
            issue.setWarehouseSiteId(entry.getKey());
            issue.setReceivingDept(StringUtils.hasText(mo.getWorkshopSiteName())
                    ? mo.getWorkshopSiteName() : "生产车间");
            issue.setIssueDate(pickDate);
            issue.setHandlerName(operator);
            issue.setRemark(remark);
            issue.setItems(entry.getValue());
            Long issueId = issueService.createIssue(issue, operator);
            issueService.postIssue(issueId, operator);
            InventoryIssue posted = issueService.selectIssueById(issueId);
            issueNos.add(posted.getIssueNo());
            for (InventoryIssueItem item : posted.getItems())
            {
                if (item.getSourceLineId() != null)
                {
                    pickedByLine.merge(item.getSourceLineId(), nvl(item.getIssueQty()), BigDecimal::add);
                }
            }
        }

        for (Map.Entry<Long, BigDecimal> entry : pickedByLine.entrySet())
        {
            ProductionOrderMaterial line = lineMap.get(entry.getKey());
            ProductionOrderMaterial update = new ProductionOrderMaterial();
            update.setId(entry.getKey());
            update.setIssuedQty(nvl(line.getIssuedQty()).add(entry.getValue()));
            // 领料会把对应预占核销掉，行上「仍在锁量」同步递减，避免重跑下达时重复锁料
            BigDecimal remainLock = nvl(line.getReservedQty()).subtract(entry.getValue());
            update.setReservedQty(remainLock.signum() > 0 ? remainLock : ZERO_QTY);
            update.setUpdateBy(operator);
            moMaterialMapper.updateById(update);
        }
        boolean pickStarted = MO_RELEASED.equals(mo.getMoStatus());
        if (pickStarted)
        {
            ProductionOrder update = new ProductionOrder();
            update.setId(mo.getId());
            update.setMoStatus(MO_IN_PROGRESS);
            update.setActualStartTime(LocalDateTime.now());
            update.setUpdateBy(operator);
            moMapper.updateById(update);
        }
        stateLogWriter.write(mo, ProductionOrderStateLogWriter.EVENT_PICK, mo.getMoStatus(),
                pickStarted ? MO_IN_PROGRESS : mo.getMoStatus(), mo.getMaterialReserveStatus(),
                mo.getMaterialReserveStatus(), null, mo.getMrpBatchNo(),
                "{\"issueNos\":\"" + String.join(",", issueNos) + "\"}", operator);
        return issueNos;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ProductionWorkReport reportWork(ProductionWorkReport report, String operator)
    {
        if (report == null || report.getMoId() == null)
        {
            throw new ServiceException("生产工单ID不能为空");
        }
        ProductionOrder mo = lockMo(report.getMoId());
        assertStatusIn(mo, "报工", MO_RELEASED, MO_IN_PROGRESS, MO_PARTIAL);
        BigDecimal qualified = scale(report.getQualifiedQty());
        BigDecimal scrap = scale(report.getScrapQty());
        if (qualified.signum() < 0 || scrap.signum() < 0)
        {
            throw new ServiceException("报工数量不能为负数");
        }
        if (qualified.signum() == 0 && scrap.signum() == 0)
        {
            throw new ServiceException("本次合格数量与报废数量不能同时为 0");
        }
        if (report.getOperationSeq() == null || report.getOperationSeq() <= 0)
        {
            report.setOperationSeq(10);
        }
        assertReportWithinPlan(mo, report.getOperationSeq(), qualified.add(scrap));

        // 主键由服务端预生成（忽略前端入参）：编码日志可用 business_id 反查报工单
        report.setId(IdWorker.getId());
        // 取号守卫：存量报工单号可能来自迁移/导入（无编码日志），先抬升序列再取号（BORY-12-0119）
        Map<String, Object> reportNumberContext = new HashMap<>(2);
        alignSequenceWithExisting(BUSINESS_TYPE_REPORT, reportNumberContext,
                reportMapper::selectMaxReportSerial);
        report.setReportNo(businessNumberService.generate(BUSINESS_TYPE_REPORT, reportNumberContext,
                report.getId()));
        report.setMoNo(mo.getMoNo());
        if (report.getWorkstationSiteId() != null)
        {
            report.setWorkstationSiteName(requireSite(report.getWorkstationSiteId(), "工位/产线").getSiteName());
        }
        // Q089 工序引用工作中心主档：只接受存在且启用的工作中心，名称落快照
        if (report.getWorkCenterId() != null)
        {
            WorkCenter workCenter = workCenterMapper.selectById(report.getWorkCenterId());
            if (workCenter == null)
            {
                throw new ServiceException("工作中心不存在或已删除");
            }
            if (!WORK_CENTER_ENABLED.equals(workCenter.getStatus()))
            {
                throw new ServiceException("工作中心【" + workCenter.getWcName() + "】已停用，不能报工");
            }
            report.setWorkCenterName(workCenter.getWcName());
        }
        // Q090 报工人员落 operator_id + 姓名快照：只接受存在且未停用的 sys_user，
        // 生产人员档案（prod_employee）存在但停用即拒报；未传 ID 沿用自由文本口径
        if (report.getOperatorId() != null)
        {
            SysUser user = sysUserMapper.selectById(report.getOperatorId());
            if (user == null)
            {
                throw new ServiceException("报工人员对应的系统用户不存在或已删除");
            }
            if (!USER_STATUS_NORMAL.equals(user.getStatus()))
            {
                throw new ServiceException("报工人员【" + user.getUserName() + "】已停用，不能报工");
            }
            ProdEmployee employee = prodEmployeeMapper.selectByUserId(report.getOperatorId());
            if (employee != null && !EMPLOYEE_ENABLED.equals(employee.getStatus()))
            {
                throw new ServiceException("生产人员【" + employee.getEmpName() + "】档案已停用，不能报工");
            }
            report.setOperatorName(StringUtils.hasText(user.getCnName())
                    ? user.getCnName() : user.getUserName());
        }
        if (!StringUtils.hasText(report.getOperatorName()))
        {
            report.setOperatorName(operator);
        }
        // Q091 设备台账接线：传 equipment_code 即要求存在于 md_equipment 且可用，名称落主档快照
        if (StringUtils.hasText(report.getEquipmentCode()))
        {
            EamEquipment equipment = eamEquipmentMapper.selectOne(new LambdaQueryWrapper<EamEquipment>()
                    .eq(EamEquipment::getEquipCode, report.getEquipmentCode().trim())
                    .last("limit 1"));
            if (equipment == null)
            {
                throw new ServiceException("设备【" + report.getEquipmentCode().trim()
                        + "】不存在于设备台账（md_equipment），不能报工");
            }
            if (EQUIPMENT_REPORT_BLOCKED.contains(
                    equipment.getStatus() == null ? "" : equipment.getStatus().toUpperCase()))
            {
                throw new ServiceException("设备【" + equipment.getAssetName() + "】当前状态为 "
                        + equipment.getStatus() + "（维修/保养/报废中），不能报工");
            }
            report.setEquipmentCode(equipment.getEquipCode());
            report.setEquipmentName(equipment.getAssetName());
        }
        // Q091 模具使用记录接报工：接续该模具进行中的 USING 记录（同工单），AVAILABLE 未上模
        // 则走 AMS 唯一上模入口自动登记 PRODUCTION 使用；异工单占用/停用/报废/非可用状态拒报
        if (report.getMoldId() != null)
        {
            Mold mold = moldMapper.selectById(report.getMoldId());
            if (mold == null)
            {
                throw new ServiceException("模具不存在或已删除：" + report.getMoldId());
            }
            if (mold.getEnabled() == null || mold.getEnabled() != 1)
            {
                throw new ServiceException("模具【" + mold.getMoldName() + "】已停用，不能报工");
            }
            MoldUsage openUsage = moldUsageService.selectOpenUsageByMold(mold.getId());
            if (openUsage != null)
            {
                if (!Objects.equals(openUsage.getProductionOrderId(), mo.getId()))
                {
                    throw new ServiceException("模具【" + mold.getMoldName()
                            + "】已被其他工单上模占用，请先下模再报工");
                }
                report.setMoldUsageId(openUsage.getId());
            }
            else if (MOLD_AVAILABLE.equals(mold.getStatus()))
            {
                StartUsageDTO startUsage = new StartUsageDTO();
                startUsage.setMoldId(mold.getId());
                startUsage.setUsageType(USAGE_TYPE_PRODUCTION);
                startUsage.setMaterialId(mo.getProductId());
                startUsage.setBomId(mo.getBomId());
                startUsage.setProductionOrderId(mo.getId());
                startUsage.setOperationSeq(report.getOperationSeq());
                startUsage.setEquipmentCode(report.getEquipmentCode());
                startUsage.setEquipmentName(report.getEquipmentName());
                startUsage.setRemark("MES 报工自动上模（Q091）");
                report.setMoldUsageId(moldUsageService.startUsage(startUsage, operator));
            }
            else
            {
                throw new ServiceException("模具【" + mold.getMoldName() + "】当前状态为 "
                        + mold.getStatus() + "，无进行中上模记录，不能报工");
            }
            report.setMoldCode(mold.getMoldCode());
            report.setMoldName(mold.getMoldName());
        }
        report.setQualifiedQty(qualified);
        report.setScrapQty(scrap);
        report.setWorkHours(report.getWorkHours() == null || report.getWorkHours().signum() < 0
                ? BigDecimal.ZERO.setScale(2) : report.getWorkHours().setScale(2, RoundingMode.HALF_UP));
        if (report.getReportTime() == null)
        {
            report.setReportTime(LocalDateTime.now());
        }
        report.setDelFlag(DEL_EXIST);
        report.setCreateBy(operator);
        report.setUpdateBy(operator);
        reportMapper.insert(report);

        boolean reportStarted = MO_RELEASED.equals(mo.getMoStatus());
        if (reportStarted)
        {
            ProductionOrder update = new ProductionOrder();
            update.setId(mo.getId());
            update.setMoStatus(MO_IN_PROGRESS);
            update.setActualStartTime(LocalDateTime.now());
            update.setUpdateBy(operator);
            moMapper.updateById(update);
        }
        // 报工频次高，只留状态日志不触发联动重算，避免全量运算被高频事件拖垒
        stateLogWriter.write(mo, ProductionOrderStateLogWriter.EVENT_REPORT, mo.getMoStatus(),
                reportStarted ? MO_IN_PROGRESS : mo.getMoStatus(), mo.getMaterialReserveStatus(),
                mo.getMaterialReserveStatus(), null, mo.getMrpBatchNo(),
                "{\"reportNo\":\"" + report.getReportNo() + "\"}", operator);
        if (reportStarted)
        {
            // Q094：首次报工（RELEASED→IN_PROGRESS）才发事件，后续报工状态无变更不发
            publishMoStatusEvent(mo.getId(), mo.getMoNo(), ProductionOrderStatusEvent.EVENT_REPORT,
                    MO_RELEASED, MO_IN_PROGRESS, operator);
        }
        return report;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long completeMo(MoCompleteRequest request, String operator)
    {
        if (request == null || request.getMoId() == null)
        {
            throw new ServiceException("生产工单ID不能为空");
        }
        ProductionOrder mo = lockMo(request.getMoId());
        assertStatusIn(mo, "完工入库", MO_RELEASED, MO_IN_PROGRESS, MO_PARTIAL);

        BigDecimal planQty = nvl(mo.getPlanQty());
        BigDecimal completed = nvl(mo.getCompletedQty());
        BigDecimal qualified = request.getQualifiedQty() == null
                ? planQty.subtract(completed) : scale(request.getQualifiedQty());
        BigDecimal scrap = scale(request.getScrapQty());
        if (qualified.signum() <= 0)
        {
            throw new ServiceException("本次完工数量必须大于 0，工单已完工 " + plain(completed) + "/" + plain(planQty));
        }
        if (scrap.signum() < 0)
        {
            throw new ServiceException("报废数量不能为负数");
        }
        if (scrap.compareTo(MAX_QTY) >= 0)
        {
            // 超过 decimal(18,4) 整数位上限的值写库会直接溢出，入口给出可读提示
            throw new ServiceException("报废数量 " + plain(scrap) + " 超出系统可存储的数量上限（最多 14 位整数）");
        }
        if (completed.add(qualified).compareTo(planQty) > 0)
        {
            throw new ServiceException(String.format("累计完工数量 %s 超过计划数量 %s",
                    plain(completed.add(qualified)), plain(planQty)));
        }
        assertCompleteWithinReports(mo, completed.add(qualified));

        Long warehouseSiteId = request.getWarehouseSiteId() != null
                ? request.getWarehouseSiteId() : mo.getTargetWarehouseSiteId();
        Long zoneSiteId = request.getZoneSiteId() != null ? request.getZoneSiteId() : mo.getTargetZoneSiteId();
        Long locationSiteId = request.getLocationSiteId() != null
                ? request.getLocationSiteId() : mo.getTargetLocationSiteId();
        if (warehouseSiteId == null || zoneSiteId == null || locationSiteId == null)
        {
            throw new ServiceException("完工入库的仓库、库区、库位均不能为空，请在工单默认库位或本次入库中补全");
        }

        Material product = loadMaterial(mo.getProductId(), "产出物料");
        boolean batchManaged = YES.equals(product.getIsBatch());
        String lotNo = StringUtils.hasText(request.getLotNo()) ? request.getLotNo().trim()
                : (batchManaged ? mo.getMoNo() : null);
        if (batchManaged && !StringUtils.hasText(lotNo))
        {
            throw new ServiceException("产出物料【" + product.getMaterialCode() + "】启用批次管理，请填写批次号");
        }

        // TODO(BORY-12-0117) 完工入库生产成本口径【阻塞待业务裁定，勿硬拍】：
        // 候选口径 A（材料近似）= 该工单 inv_transaction（biz_type=ISSUE、direction=OUT）
        // change_amount 汇总 ÷ 累计完工数量，不含人工与制造费用；候选口径 B（完整实际成本）=
        // A + 报工工时×人工费率 + 制造费用分摊，依赖 FMS 费率档案，落地成本高。
        // 建议先按 A 上线并在工作台留手工改价口（unitPriceTaxExcl 单据侧本就允许人工填价），
        // B 待费率档案就绪再切换。裁定前 production_order 无成本列、material_cost 表为零引用
        // 死档案，严禁自造接入；bory-mes 亦无 inv_transaction 读取路径（类注释禁止直连库存表），
        // 接入时需库存域新增按来源工单聚合出库成本的查询（inventory_issue.source_doc_id）。
        // 下游链路已就绪并有用例锁定：StockReceiptItem.unitPriceTaxExcl → InboundLine.unitCost →
        // 引擎移动加权/空价沿用余额成本（见 StockReceiptInboundCostTest），裁定后 completeMo
        // 只需在此填价，过账口径零改动。
        StockReceiptItem item = new StockReceiptItem();
        item.setMaterialId(product.getId());
        item.setInputQty(qualified);
        item.setInputUom(mo.getBaseUom());
        item.setConversionRate(BigDecimal.ONE);
        item.setLotNo(lotNo);
        item.setProductionDate(request.getProductionDate() == null ? LocalDate.now() : request.getProductionDate());
        item.setZoneSiteId(zoneSiteId);
        item.setLocationSiteId(locationSiteId);
        item.setIqcRequired(0);

        StockReceipt receipt = new StockReceipt();
        receipt.setReceiptType(RECEIPT_TYPE_PRODUCTION);
        receipt.setSourceDocType(SOURCE_DOC_TYPE);
        receipt.setSourceDocId(mo.getId());
        receipt.setSourceDocNo(mo.getMoNo());
        receipt.setWarehouseSiteId(warehouseSiteId);
        receipt.setReceiptDate(LocalDate.now());
        receipt.setHandlerName(operator);
        receipt.setRemark(StringUtils.hasText(request.getRemark())
                ? request.getRemark() : "生产完工入库-" + mo.getMoNo());
        receipt.setItems(new ArrayList<>(List.of(item)));
        Long receiptId = receiptService.createReceipt(receipt, operator);
        receiptService.submitReceipt(receiptId, operator);
        receiptService.auditReceipt(receiptId, operator);
        receiptService.postReceipt(receiptId, new ReceiptPostRequest(), operator);

        boolean allDone = completed.add(qualified).compareTo(planQty) >= 0;
        ProductionOrder update = new ProductionOrder();
        update.setId(mo.getId());
        update.setCompletedQty(completed.add(qualified));
        update.setScrapQty(nvl(mo.getScrapQty()).add(scrap));
        update.setMoStatus(allDone ? MO_COMPLETED : MO_PARTIAL);
        if (MO_RELEASED.equals(mo.getMoStatus()))
        {
            update.setActualStartTime(LocalDateTime.now());
        }
        if (allDone)
        {
            update.setActualEndTime(LocalDateTime.now());
            // 整单完工后残留预占会被释放，齐套状态随之收敛为已释放
            update.setMaterialReserveStatus(KIT_RELEASED);
        }
        update.setUpdateBy(operator);
        moMapper.updateById(update);

        String toMoStatus = allDone ? MO_COMPLETED : MO_PARTIAL;
        String toKitStatus = allDone ? KIT_RELEASED : mo.getMaterialReserveStatus();
        if (allDone)
        {
            // 整单完工后残留预占不再有意义，统一释放避免锁料泄漏
            releaseReservations(mo, operator);
            for (ProductionOrderMaterial line : loadLines(mo.getId()))
            {
                ProductionOrderMaterial lineUpdate = new ProductionOrderMaterial();
                lineUpdate.setId(line.getId());
                lineUpdate.setReservedQty(ZERO_QTY);
                lineUpdate.setUpdateBy(operator);
                moMaterialMapper.updateById(lineUpdate);
            }
        }
        stateLogWriter.write(mo, ProductionOrderStateLogWriter.EVENT_COMPLETE, mo.getMoStatus(), toMoStatus,
                mo.getMaterialReserveStatus(), toKitStatus, allDone ? 1 : 0, mo.getMrpBatchNo(),
                "{\"receiptId\":\"" + receiptId + "\"}", operator);
        if (!toMoStatus.equals(mo.getMoStatus()))
        {
            // Q094：完工入库带来真实状态变更（→PARTIAL_COMPLETED/COMPLETED）才发事件；
            // 部分完工的 PARTIAL→PARTIAL 复算不发，PMC 侧映射后与现值相同，无回写价值
            publishMoStatusEvent(mo.getId(), mo.getMoNo(), ProductionOrderStatusEvent.EVENT_COMPLETE,
                    mo.getMoStatus(), toMoStatus, operator);
        }
        if (allDone)
        {
            // 整单完工：产出从「工单剩余产出」转为库存供应，需补算一轮让供给归位
            linkedRecalcService.triggerAfterCommit(MrpLinkedRecalcService.TRIGGER_MO_COMPLETE,
                    mo.getMoNo(), mo.getProductCode());
        }
        return receiptId;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void cancelMo(Long moId, String operator)
    {
        ProductionOrder mo = lockMo(moId);
        if (MO_CANCELLED.equals(mo.getMoStatus()))
        {
            return;
        }
        if (!MO_DRAFT.equals(mo.getMoStatus()) && !MO_RELEASED.equals(mo.getMoStatus()))
        {
            throw new ServiceException("工单【" + mo.getMoNo() + "】已进入生产或完工，不能作废，请先处理领料与入库单据");
        }
        // 子工单还挂着父工单时，直接作废父单会让子单失去归属，必须先处理子单
        if (moMapper.countActiveChildOrders(moId) > 0)
        {
            throw new ServiceException("工单【" + mo.getMoNo() + "】还有未完工的子工单，请先完工或作废子工单");
        }
        List<ProductionOrderMaterial> lines = loadLines(moId);
        for (ProductionOrderMaterial line : lines)
        {
            if (nvl(line.getIssuedQty()).signum() > 0)
            {
                throw new ServiceException(String.format("第 %s 行物料【%s】已领料 %s，请先退料再作废工单",
                        lineNoLabel(line), line.getMaterialCode(), plain(line.getIssuedQty())));
            }
        }
        if (reportMapper.selectCount(new LambdaQueryWrapper<ProductionWorkReport>()
                .eq(ProductionWorkReport::getMoId, moId)) > 0)
        {
            throw new ServiceException("工单【" + mo.getMoNo() + "】已有报工记录，不能作废");
        }

        releaseReservations(mo, operator);
        for (MrpPurchaseSuggestion open : openSuggestions(moId).values())
        {
            ignoreSuggestion(open, "生产工单作废，建议自动忽略", operator);
        }
        // MRP 下推工单作废：关联建议回到 OPEN，下一轮运算重新评估需求
        restoreMrpSuggestions(mo, operator);
        for (ProductionOrderMaterial line : lines)
        {
            ProductionOrderMaterial update = new ProductionOrderMaterial();
            update.setId(line.getId());
            update.setReservedQty(ZERO_QTY);
            update.setUpdateBy(operator);
            moMaterialMapper.updateById(update);
        }

        ProductionOrder update = new ProductionOrder();
        update.setId(moId);
        update.setMoStatus(MO_CANCELLED);
        update.setMaterialReserveStatus(KIT_RELEASED);
        update.setVoidReason("生产工单作废");
        update.setVoidTime(LocalDateTime.now());
        update.setVoidBy(operator);
        update.setUpdateBy(operator);
        moMapper.updateById(update);

        stateLogWriter.write(mo, ProductionOrderStateLogWriter.EVENT_VOID, mo.getMoStatus(), MO_CANCELLED,
                mo.getMaterialReserveStatus(), KIT_RELEASED, 1, mo.getMrpBatchNo(), null, operator);
        // Q094：作废（DRAFT/RELEASED→CANCELLED）是真实状态变更，联动 PMC 排程任务回写
        publishMoStatusEvent(mo.getId(), mo.getMoNo(), ProductionOrderStatusEvent.EVENT_VOID,
                mo.getMoStatus(), MO_CANCELLED, operator);
        // 作废释放了预占/需求，且下推建议已回滚，需补算一轮让供需重新平衡
        linkedRecalcService.triggerAfterCommit(MrpLinkedRecalcService.TRIGGER_MO_VOID,
                mo.getMoNo(), affectedItemsOf(mo, lines));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void pauseMo(Long moId, String reason, String operator)
    {
        ProductionOrder mo = lockMo(moId);
        // 暂停只在已下达后的在途区间生效：草稿尚未启动、完工/作废/关闭已是终态
        assertStatusIn(mo, "暂停", MO_RELEASED, MO_IN_PROGRESS, MO_PARTIAL);
        String pauseReason = normalizeReason(reason, "暂停原因");

        ProductionOrder update = new ProductionOrder();
        update.setId(mo.getId());
        update.setMoStatus(MO_PAUSED);
        update.setUpdateBy(operator);
        moMapper.updateById(update);

        // 暂停不动物理账面：预占、已领数量、齐套状态原样保留，恢复后可直接续产
        stateLogWriter.write(mo, ProductionOrderStateLogWriter.EVENT_PAUSE, mo.getMoStatus(), MO_PAUSED,
                mo.getMaterialReserveStatus(), mo.getMaterialReserveStatus(), 0, mo.getMrpBatchNo(),
                reasonPayload(pauseReason), operator);
        publishMoStatusEvent(mo.getId(), mo.getMoNo(), ProductionOrderStatusEvent.EVENT_PAUSE,
                mo.getMoStatus(), MO_PAUSED, operator);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void resumeMo(Long moId, String operator)
    {
        ProductionOrder mo = lockMo(moId);
        assertStatusIn(mo, "恢复", MO_PAUSED);
        String toMoStatus = deriveResumeStatus(mo);

        ProductionOrder update = new ProductionOrder();
        update.setId(mo.getId());
        update.setMoStatus(toMoStatus);
        update.setUpdateBy(operator);
        moMapper.updateById(update);

        stateLogWriter.write(mo, ProductionOrderStateLogWriter.EVENT_RESUME, MO_PAUSED, toMoStatus,
                mo.getMaterialReserveStatus(), mo.getMaterialReserveStatus(), 0, mo.getMrpBatchNo(),
                null, operator);
        publishMoStatusEvent(mo.getId(), mo.getMoNo(), ProductionOrderStatusEvent.EVENT_RESUME,
                MO_PAUSED, toMoStatus, operator);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void closeMo(Long moId, String reason, String operator)
    {
        ProductionOrder mo = lockMo(moId);
        // 草稿未启动、作废/关闭已终态，均无「关闭」语义；已完工工单允许关闭以清理残留预占
        assertStatusIn(mo, "关闭", MO_RELEASED, MO_IN_PROGRESS, MO_PARTIAL, MO_PAUSED, MO_COMPLETED);
        String closeReason = normalizeReason(reason, "关闭原因");

        // a) 未完结报工：已报工的合格数量必须先入库或核减报工，不能随关闭一起消失
        BigDecimal reportedQualified = sumReportedQualified(mo.getId());
        if (reportedQualified.compareTo(nvl(mo.getCompletedQty())) > 0)
        {
            throw new ServiceException(String.format(
                    "工单【%s】存在已报工未完工入库的数量（累计合格报工 %s，已完工 %s），请先完成入库或核减报工",
                    mo.getMoNo(), plain(reportedQualified), plain(nvl(mo.getCompletedQty()))));
        }

        // b) 质量冻结：产出物料（启用批次时限定本工单批次）仍被冻结则不允许关闭
        assertNoActiveQualityHold(mo);

        // c) 在途采购建议：缺口尚未处置就关闭会让 MRP 需求与采购动作脱节
        if (!openSuggestions(mo.getId()).isEmpty())
        {
            throw new ServiceException("工单【" + mo.getMoNo() + "】存在未处理的 MRP 采购建议，请先处理采购建议再关闭");
        }

        // d) 残留预占释放口径与完工/作废一致，行上锁定数量同步归零；齐套状态收敛为已释放
        releaseReservations(mo, operator);
        for (ProductionOrderMaterial line : loadLines(mo.getId()))
        {
            if (nvl(line.getReservedQty()).signum() > 0)
            {
                ProductionOrderMaterial lineUpdate = new ProductionOrderMaterial();
                lineUpdate.setId(line.getId());
                lineUpdate.setReservedQty(ZERO_QTY);
                lineUpdate.setUpdateBy(operator);
                moMaterialMapper.updateById(lineUpdate);
            }
        }
        ProductionOrder update = new ProductionOrder();
        update.setId(mo.getId());
        update.setMoStatus(MO_CLOSED);
        update.setMaterialReserveStatus(KIT_RELEASED);
        if (mo.getActualEndTime() == null)
        {
            // 未走到完工的工单以关闭时间作为实际结束，车间负荷与达成率按此归期
            update.setActualEndTime(LocalDateTime.now());
        }
        update.setUpdateBy(operator);
        moMapper.updateById(update);

        stateLogWriter.write(mo, ProductionOrderStateLogWriter.EVENT_CLOSE, mo.getMoStatus(), MO_CLOSED,
                mo.getMaterialReserveStatus(), KIT_RELEASED, 0, mo.getMrpBatchNo(),
                reasonPayload(closeReason), operator);
        publishMoStatusEvent(mo.getId(), mo.getMoNo(), ProductionOrderStatusEvent.EVENT_CLOSE,
                mo.getMoStatus(), MO_CLOSED, operator);
    }

    /**
     * 恢复目标状态按实况推导：已有完工入库 → 部分完工；已开工（首报工/首领料回填过实际开工）
     * → 生产中；否则回到已下达。暂停不改动账面，故这里只读工单自身事实列。
     */
    private String deriveResumeStatus(ProductionOrder mo)
    {
        if (nvl(mo.getCompletedQty()).signum() > 0)
        {
            return MO_PARTIAL;
        }
        return mo.getActualStartTime() != null ? MO_IN_PROGRESS : MO_RELEASED;
    }

    /** 累计合格报工量（逻辑删除由 @TableLogic 过滤，仅统计存续报工） */
    private BigDecimal sumReportedQualified(Long moId)
    {
        List<ProductionWorkReport> rows = reportMapper.selectList(new LambdaQueryWrapper<ProductionWorkReport>()
                .eq(ProductionWorkReport::getMoId, moId));
        BigDecimal total = ZERO_QTY;
        if (rows != null)
        {
            for (ProductionWorkReport row : rows)
            {
                total = total.add(nvl(row.getQualifiedQty()));
            }
        }
        return total;
    }

    /**
     * 关闭前质量冻结守卫：产出物料存在 HELD / PARTIAL_RELEASE 冻结即拦截。
     * 产品启用批次管理时，本工单产出批次为 moNo（与 completeMo 默认批次口径一致），
     * 只校验该批次；未启用批次则按物料全量校验。
     */
    private void assertNoActiveQualityHold(ProductionOrder mo)
    {
        Material product = loadMaterial(mo.getProductId(), "产出物料");
        boolean batchManaged = YES.equals(product.getIsBatch());
        for (String holdStatus : ACTIVE_QUALITY_HOLD_STATUSES)
        {
            QmQualityHold query = new QmQualityHold();
            query.setMaterialId(mo.getProductId());
            query.setHoldStatus(holdStatus);
            if (batchManaged)
            {
                query.setBatchNo(mo.getMoNo());
            }
            IPage<QmQualityHold> holds = qualityHoldService.selectPage(new Page<>(1, 1), query);
            if (holds != null && holds.getRecords() != null && !holds.getRecords().isEmpty())
            {
                throw new ServiceException("工单【" + mo.getMoNo() + "】产出物料/批次存在有效质量冻结（"
                        + holdStatus + "），请先解除冻结再关闭");
            }
        }
    }

    /** 原因归一：空串视同未填，超长直接拒绝（不静默截断） */
    private String normalizeReason(String reason, String label)
    {
        if (!StringUtils.hasText(reason))
        {
            return null;
        }
        String trimmed = reason.trim();
        if (trimmed.length() > REASON_MAX_LENGTH)
        {
            throw new ServiceException(label + "不能超过 " + REASON_MAX_LENGTH + " 个字符");
        }
        return trimmed;
    }

    /** 原因落状态日志 ext_payload：{"reason":"..."}，未填原因写 null 而非空对象 */
    private String reasonPayload(String reason)
    {
        if (!StringUtils.hasText(reason))
        {
            return null;
        }
        return "{\"reason\":\"" + reason.replace("\\", "\\\\").replace("\"", "\\\"") + "\"}";
    }

    @Override
    public List<WorkshopLoadVO> selectWorkshopLoadSummary(Long workshopSiteId, LocalDate beginDate, LocalDate endDate)
    {
        if (beginDate != null && endDate != null && endDate.isBefore(beginDate))
        {
            throw new ServiceException("汇总结束日期不能早于开始日期");
        }
        List<WorkshopLoadVO> list = moMapper.selectWorkshopLoadSummary(workshopSiteId, beginDate, endDate);
        List<WorkshopLoadVO> result = list == null ? new ArrayList<>() : list;
        for (WorkshopLoadVO vo : result)
        {
            BigDecimal plan = nvl(vo.getPlanQty());
            vo.setFinishRate(plan.signum() <= 0 ? BigDecimal.ZERO.setScale(2)
                    : nvl(vo.getCompletedQty()).multiply(HUNDRED).divide(plan, 2, RoundingMode.HALF_UP));
        }
        return result;
    }

    /**
     * 按「已发布 + 默认版本」制造 BOM 展开用料行（BORY-12-0176 虚拟件穿透）。
     * <p>
     * 虚拟件（BOM 供应方式=3）不再丢弃：走 BOM 引擎多层展开取穿透叶子，虚拟件自身不落行，
     * 其链上子件按「本行单耗 × (1 + 本行损耗率/100) × 叶子累计毛量」折算进用料行
     * （叶子行损耗率记 0，链上各级损耗已全部并入单耗，需求重算口径 {@code requiredOf} 不变）；
     * 遇非虚拟件（半成品）即停层，其下级子件属于下级工单快照，不进本单；
     * 无已发布下级 BOM 的虚拟件保留为自身领料行。环引用由引擎显式抛业务异常，不会栈溢出。
     * 单耗 = 分子 / 分母 / BOM 基准产出量。
     * </p>
     */
    private List<ProductionOrderMaterial> expandDefaultBom(ProductionOrder mo, Material product)
    {
        MaterialBom bom = materialBomService.selectDefaultPublishedBom(mo.getProductId());
        if (bom == null || bom.getItems() == null || bom.getItems().isEmpty())
        {
            throw new ServiceException("产品【" + product.getMaterialCode()
                    + "】没有已发布的默认制造 BOM，请先发布 BOM 或手工录入用料行");
        }
        List<MaterialBomItem> items = new ArrayList<>(bom.getItems());
        items.sort(Comparator.comparing(MaterialBomItem::getLineNo, Comparator.nullsLast(Comparator.naturalOrder())));
        // 先穿透虚拟件（引擎批量预加载，环引用即抛业务异常），叶子物料与顶层子件一起批量补档案
        Map<MaterialBomItem, List<MaterialBomTreeNodeVO>> phantomLeaves = new LinkedHashMap<>();
        for (MaterialBomItem item : items)
        {
            if (!BOM_SUPPLY_PHANTOM.equals(item.getSupplyType()) || item.getChildMaterialId() == null)
            {
                continue;
            }
            if (Objects.equals(item.getChildMaterialId(), mo.getProductId()))
            {
                throw new ServiceException("BOM【" + bom.getBomNo() + "】存在引用产出物料自身的子件，请先修正 BOM");
            }
            List<MaterialBomTreeNodeVO> leaves = expandPhantomLeaves(item.getChildMaterialId());
            if (!leaves.isEmpty())
            {
                phantomLeaves.put(item, leaves);
            }
        }
        List<Long> materialIds = new ArrayList<>();
        for (MaterialBomItem item : items)
        {
            if (item.getChildMaterialId() != null)
            {
                materialIds.add(item.getChildMaterialId());
            }
        }
        for (List<MaterialBomTreeNodeVO> leaves : phantomLeaves.values())
        {
            for (MaterialBomTreeNodeVO leaf : leaves)
            {
                if (leaf.getMaterialId() != null && !materialIds.contains(leaf.getMaterialId()))
                {
                    materialIds.add(leaf.getMaterialId());
                }
            }
        }
        Map<Long, Material> children = materialInfoFiller.loadMaterials(
                materialIds.stream().distinct().toList());
        Map<Long, String> unitNames = materialInfoFiller.loadUnitNames(children.values().stream()
                .map(Material::getBaseUnitId).filter(Objects::nonNull).distinct().toList());
        BigDecimal bomBaseQty = positiveOrDefault(bom.getBaseQty(), BigDecimal.ONE);
        List<ProductionOrderMaterial> lines = new ArrayList<>();

        for (MaterialBomItem item : items)
        {
            Material child = item.getChildMaterialId() == null ? null : children.get(item.getChildMaterialId());
            if (child == null)
            {
                throw new ServiceException("BOM【" + bom.getBomNo() + "】第 "
                        + (item.getLineNo() == null ? "-" : item.getLineNo() / 10) + " 行子件物料不存在或已删除");
            }
            if (Objects.equals(child.getId(), mo.getProductId()))
            {
                throw new ServiceException("BOM【" + bom.getBomNo() + "】存在引用产出物料自身的子件，请先修正 BOM");
            }
            List<MaterialBomTreeNodeVO> leaves = phantomLeaves.get(item);
            if (leaves != null)
            {
                appendPhantomLeafLines(mo, bom, item, leaves, children, unitNames, bomBaseQty, lines);
                continue;
            }
            ProductionOrderMaterial line = new ProductionOrderMaterial();
            line.setLineNo((lines.size() + 1) * 10);
            line.setMaterialId(child.getId());
            line.setMaterialCode(child.getMaterialCode());
            line.setMaterialName(child.getMaterialName());
            line.setSpecModel(child.getSpecModel());
            line.setBaseUnitId(child.getBaseUnitId());
            String uom = child.getBaseUnitId() == null ? null : unitNames.get(child.getBaseUnitId());
            line.setBaseUom(StringUtils.hasText(uom) ? uom : item.getChildUnitName());
            line.setUnitUsageQty(unitUsage(item, bomBaseQty));
            line.setScrapRate(scale(item.getScrapRate()));
            line.setRequiredQty(requiredOf(mo.getPlanQty(), line.getUnitUsageQty(), line.getScrapRate()));
            line.setSupplyType(BOM_SUPPLY_BACKFLUSH.equals(item.getSupplyType()) ? SUPPLY_BACKFLUSH : SUPPLY_PICK);
            lines.add(line);
        }
        if (lines.isEmpty())
        {
            throw new ServiceException("BOM【" + bom.getBomNo() + "】展开后没有可领用的子件物料");
        }
        mo.setBomId(bom.getId());
        mo.setBomVersion(bom.getBomVersion());
        return lines;
    }

    /** 引擎多层展开虚拟件并穿透收集用料叶子：虚拟且有下级继续下钻，其余（含无下级 BOM 的虚拟件）落行 */
    private List<MaterialBomTreeNodeVO> expandPhantomLeaves(Long phantomMaterialId)
    {
        MaterialBomTreeNodeVO root = materialBomEngineService
                .expandBomTree(phantomMaterialId, BOM_TYPE_MANUFACTURE, BigDecimal.ONE);
        List<MaterialBomTreeNodeVO> leaves = new ArrayList<>();
        if (root != null)
        {
            collectPhantomLeaves(root.getChildren(), leaves);
        }
        return leaves;
    }

    private void collectPhantomLeaves(List<MaterialBomTreeNodeVO> nodes, List<MaterialBomTreeNodeVO> out)
    {
        for (MaterialBomTreeNodeVO node : nodes)
        {
            boolean drillThrough = BOM_SUPPLY_PHANTOM.equals(node.getSupplyType()) && node.isHasSubBom();
            if (drillThrough)
            {
                collectPhantomLeaves(node.getChildren(), out);
            }
            else
            {
                out.add(node);
            }
        }
    }

    /** 虚拟件叶子折算行：单耗 = 分子/分母/基准量 × (1+虚拟行损耗/100) × 叶子累计毛量（含链上各级损耗） */
    private void appendPhantomLeafLines(ProductionOrder mo, MaterialBom bom, MaterialBomItem item,
            List<MaterialBomTreeNodeVO> leaves, Map<Long, Material> children,
            Map<Long, String> unitNames, BigDecimal bomBaseQty, List<ProductionOrderMaterial> lines)
    {
        BigDecimal scrapFactor = BigDecimal.ONE.add(scale(item.getScrapRate())
                .divide(HUNDRED, 8, RoundingMode.HALF_UP));
        BigDecimal foldFactor = unitUsage(item, bomBaseQty).multiply(scrapFactor);
        for (MaterialBomTreeNodeVO leaf : leaves)
        {
            if (leaf.getMaterialId() == null || Objects.equals(leaf.getMaterialId(), mo.getProductId()))
            {
                throw new ServiceException("BOM【" + bom.getBomNo() + "】虚拟件穿透链存在引用产出物料自身的子件，请先修正 BOM");
            }
            BigDecimal gross = leaf.getTotalGrossQty();
            if (gross == null || gross.signum() <= 0)
            {
                continue;
            }
            Material leafMaterial = children.get(leaf.getMaterialId());
            if (leafMaterial == null)
            {
                throw new ServiceException("BOM【" + bom.getBomNo() + "】虚拟件穿透子件物料不存在或已删除（物料ID: "
                        + leaf.getMaterialId() + "）");
            }
            ProductionOrderMaterial line = new ProductionOrderMaterial();
            line.setLineNo((lines.size() + 1) * 10);
            line.setMaterialId(leafMaterial.getId());
            line.setMaterialCode(leafMaterial.getMaterialCode());
            line.setMaterialName(leafMaterial.getMaterialName());
            line.setSpecModel(leafMaterial.getSpecModel());
            line.setBaseUnitId(leafMaterial.getBaseUnitId());
            String uom = leafMaterial.getBaseUnitId() == null ? null : unitNames.get(leafMaterial.getBaseUnitId());
            line.setBaseUom(StringUtils.hasText(uom) ? uom : leaf.getUnitName());
            line.setUnitUsageQty(foldFactor.multiply(gross).setScale(USAGE_SCALE, RoundingMode.HALF_UP));
            line.setScrapRate(ZERO_QTY);
            line.setRequiredQty(requiredOf(mo.getPlanQty(), line.getUnitUsageQty(), ZERO_QTY));
            line.setSupplyType(BOM_SUPPLY_BACKFLUSH.equals(leaf.getSupplyType()) ? SUPPLY_BACKFLUSH : SUPPLY_PICK);
            lines.add(line);
        }
    }

    /**
     * 前端提交的用料行：补齐物料快照与行号，并按 计划数量 × 单耗 × (1 + 损耗率/100) 重算需求。
     */
    private void normalizeLines(ProductionOrder mo, List<ProductionOrderMaterial> lines)
    {
        List<Long> materialIds = lines.stream().map(ProductionOrderMaterial::getMaterialId)
                .filter(Objects::nonNull).distinct().toList();
        Map<Long, Material> materials = materialInfoFiller.loadMaterials(materialIds);
        Map<Long, String> unitNames = materialInfoFiller.loadUnitNames(materials.values().stream()
                .map(Material::getBaseUnitId).filter(Objects::nonNull).distinct().toList());
        Map<Long, Site> siteCache = new HashMap<>();
        BigDecimal planQty = mo.getPlanQty();

        int index = 1;
        for (ProductionOrderMaterial line : lines)
        {
            if (line == null)
            {
                throw new ServiceException(String.format("第 %d 行用料为空", index));
            }
            Material material = line.getMaterialId() == null ? null : materials.get(line.getMaterialId());
            if (material == null)
            {
                throw new ServiceException(String.format("第 %d 行用料物料不存在或已删除", index));
            }
            if (!MATERIAL_NORMAL.equals(material.getStatus()))
            {
                throw new ServiceException(String.format("第 %d 行物料【%s】已停用或淘汰，不能作为生产用料",
                        index, material.getMaterialCode()));
            }
            line.setMaterialCode(material.getMaterialCode());
            line.setMaterialName(material.getMaterialName());
            line.setSpecModel(material.getSpecModel());
            line.setBaseUnitId(material.getBaseUnitId());
            String uom = material.getBaseUnitId() == null ? null : unitNames.get(material.getBaseUnitId());
            line.setBaseUom(StringUtils.hasText(uom) ? uom : material.getBaseUnitName());

            BigDecimal usage = line.getUnitUsageQty();
            BigDecimal required = line.getRequiredQty();
            if (usage != null && usage.signum() > 0)
            {
                usage = usage.setScale(USAGE_SCALE, RoundingMode.HALF_UP);
            }
            else if (required != null && required.signum() > 0)
            {
                // 只给了需求量时反推单耗，保证「改计划数量重算需求」有依据
                usage = required.divide(planQty, USAGE_SCALE, RoundingMode.HALF_UP);
            }
            else
            {
                throw new ServiceException(String.format("第 %d 行物料【%s】的单耗与需求数量至少填写一个",
                        index, material.getMaterialCode()));
            }
            line.setUnitUsageQty(usage);
            line.setScrapRate(scale(line.getScrapRate()));
            line.setRequiredQty(requiredOf(planQty, usage, line.getScrapRate()));
            line.setReservedQty(ZERO_QTY);
            line.setIssuedQty(ZERO_QTY);
            line.setReturnedQty(ZERO_QTY);
            if (!StringUtils.hasText(line.getSupplyType()))
            {
                line.setSupplyType(SUPPLY_PICK);
            }
            if (line.getIssueWarehouseSiteId() != null)
            {
                Site warehouse = requireSite(siteCache, line.getIssueWarehouseSiteId(), "发料仓库");
                line.setIssueWarehouseName(warehouse.getSiteName());
            }
            if (line.getLineNo() == null || line.getLineNo() <= 0)
            {
                line.setLineNo(index * 10);
            }
            index++;
        }
    }

    private void saveLines(Long moId, List<ProductionOrderMaterial> lines, String operator)
    {
        for (ProductionOrderMaterial line : lines)
        {
            line.setId(null);
            line.setMoId(moId);
            line.setDelFlag(DEL_EXIST);
            line.setCreateBy(operator);
            line.setUpdateBy(operator);
            moMaterialMapper.insert(line);
        }
    }

    private void recalcExistingLines(Long moId, BigDecimal planQty, String operator)
    {
        for (ProductionOrderMaterial line : loadLines(moId))
        {
            BigDecimal usage = line.getUnitUsageQty();
            if (usage == null || usage.signum() <= 0)
            {
                continue;
            }
            ProductionOrderMaterial update = new ProductionOrderMaterial();
            update.setId(line.getId());
            update.setRequiredQty(requiredOf(planQty, usage, nvl(line.getScrapRate())));
            update.setUpdateBy(operator);
            moMaterialMapper.updateById(update);
        }
    }

    private List<ProductionOrderMaterial> loadLines(Long moId)
    {
        List<ProductionOrderMaterial> lines = moMaterialMapper.selectList(
                new LambdaQueryWrapper<ProductionOrderMaterial>()
                        .eq(ProductionOrderMaterial::getMoId, moId)
                        .orderByAsc(ProductionOrderMaterial::getLineNo)
                        .orderByAsc(ProductionOrderMaterial::getId));
        for (ProductionOrderMaterial line : lines)
        {
            line.setUnissuedQty(unissuedOf(line));
        }
        return lines;
    }

    /**
     * 单个用料行的领料拆分：优先命中本行有效预占（带预占ID 供出库引擎核销），
     * 不足部分按发料仓库 FIFO 取自由库存。
     */
    private List<PickSlice> splitPick(ProductionOrder mo, ProductionOrderMaterial line, BigDecimal qty,
            List<InventoryReservation> lineReservations)
    {
        List<PickSlice> slices = new ArrayList<>();
        BigDecimal remaining = qty;

        for (InventoryReservation reservation : lineReservations)
        {
            if (remaining.signum() <= 0)
            {
                break;
            }
            BigDecimal held = nvl(reservation.getReservedQty()).subtract(nvl(reservation.getFulfilledQty()));
            if (held.signum() <= 0)
            {
                continue;
            }
            InventoryBalance balance = reservation.getBalanceId() == null
                    ? null : allocationService.getBalance(reservation.getBalanceId());
            if (balance == null)
            {
                continue;
            }
            // 预占本身已把可用量扣掉，这里能取的是锁定额度，不能再拿 availableQty 当门槛
            BigDecimal onHand = nvl(balance.getOnHandQty());
            BigDecimal take = held.min(remaining).min(onHand).setScale(QTY_SCALE, RoundingMode.DOWN);
            if (take.signum() <= 0)
            {
                continue;
            }
            slices.add(new PickSlice(balance.getWarehouseSiteId(),
                    newIssueItem(line, take, balance, reservation.getId())));
            remaining = remaining.subtract(take);
        }

        if (remaining.signum() > 0)
        {
            Long warehouseSiteId = line.getIssueWarehouseSiteId() != null ? line.getIssueWarehouseSiteId()
                    : (!slices.isEmpty() ? slices.get(0).warehouseSiteId() : mo.getTargetWarehouseSiteId());
            if (warehouseSiteId == null)
            {
                throw new ServiceException(String.format("第 %s 行物料【%s】未指定发料仓库，无法按自由库存领料",
                        lineNoLabel(line), line.getMaterialCode()));
            }
            List<InventoryBalance> balances = allocationService.listAvailableBalancesFifo(line.getMaterialId(),
                    warehouseSiteId);
            for (InventoryBalance balance : balances)
            {
                if (remaining.signum() <= 0)
                {
                    break;
                }
                BigDecimal available = nvl(balance.getAvailableQty());
                BigDecimal take = available.min(remaining).setScale(QTY_SCALE, RoundingMode.DOWN);
                if (take.signum() <= 0)
                {
                    continue;
                }
                slices.add(new PickSlice(balance.getWarehouseSiteId(), newIssueItem(line, take, balance, null)));
                remaining = remaining.subtract(take);
            }
        }

        if (remaining.signum() > 0)
        {
            throw new ServiceException(String.format("物料【%s】库存不足，本次需领 %s，可领 %s",
                    line.getMaterialCode(), plain(qty), plain(qty.subtract(remaining))));
        }
        return slices;
    }

    /**
     * 手工指定库区/库位/批次时覆盖后端挑选结果。出库引擎按「仓库+库区+库位+批次+库存状态」
     * 全等才核销预占，因此维度一旦与预占不一致，就清空 reservationId 改为直接扣自由库存。
     */
    private void applyManualDimension(List<PickSlice> slices, MoPickRequest.Line req)
    {
        Long zoneSiteId = req.getZoneSiteId();
        Long locationSiteId = req.getLocationSiteId();
        String lotNo = StringUtils.hasText(req.getLotNo()) ? req.getLotNo().trim() : null;
        if (zoneSiteId == null && locationSiteId == null && lotNo == null)
        {
            return;
        }
        for (PickSlice slice : slices)
        {
            InventoryIssueItem item = slice.item();
            boolean matches = (zoneSiteId == null || zoneSiteId.equals(item.getZoneSiteId()))
                    && (locationSiteId == null || locationSiteId.equals(item.getLocationSiteId()))
                    && (lotNo == null || lotNo.equals(item.getLotNo()));
            item.setZoneSiteId(zoneSiteId == null ? item.getZoneSiteId() : zoneSiteId);
            item.setLocationSiteId(locationSiteId == null ? item.getLocationSiteId() : locationSiteId);
            item.setLotNo(lotNo == null ? item.getLotNo() : lotNo);
            if (!matches)
            {
                item.setReservationId(null);
            }
        }
    }

    private InventoryIssueItem newIssueItem(ProductionOrderMaterial line, BigDecimal qty, InventoryBalance balance,
            Long reservationId)
    {
        InventoryIssueItem item = new InventoryIssueItem();
        item.setSourceLineId(line.getId());
        item.setMaterialId(balance.getMaterialId() != null ? balance.getMaterialId() : line.getMaterialId());
        item.setMaterialCode(line.getMaterialCode());
        item.setMaterialName(line.getMaterialName());
        item.setSpecModel(line.getSpecModel());
        item.setBaseUnitId(line.getBaseUnitId());
        item.setBaseUom(StringUtils.hasText(balance.getBaseUom()) ? balance.getBaseUom() : line.getBaseUom());
        item.setIssueQty(qty);
        item.setZoneSiteId(balance.getZoneSiteId());
        item.setLocationSiteId(balance.getLocationSiteId());
        item.setLotNo(balance.getLotNo());
        item.setStockStatus(StringUtils.hasText(balance.getStockStatus())
                ? balance.getStockStatus() : STOCK_AVAILABLE);
        item.setReservationId(reservationId);
        return item;
    }

    /**
     * FIFO 锁料：过滤/排序/逐行加锁的分配口径在库存分配服务内统一，这里只描述来源单据
     * 与需求量；分配服务逐行行锁后按权威可用量建预占，避免快照读超锁回滚整单。
     */
    private BigDecimal reserveFifo(ProductionOrder mo, ProductionOrderMaterial line, Long warehouseSiteId,
            BigDecimal need, String operator)
    {
        ReserveFifoCommand command = new ReserveFifoCommand();
        command.setMaterialId(line.getMaterialId());
        command.setWarehouseSiteId(warehouseSiteId);
        command.setNeedQty(need);
        command.setSourceDocType(SOURCE_DOC_TYPE);
        command.setSourceDocId(mo.getId());
        command.setSourceDocNo(mo.getMoNo());
        command.setSourceLineId(line.getId());
        command.setRemark("生产工单下达锁料");
        command.setOperator(operator);
        return allocationService.reserveFifo(command).getLockedQty();
    }

    private void releaseReservations(ProductionOrder mo, String operator)
    {
        List<InventoryReservation> holds = allocationService.listActiveBySourceDoc(SOURCE_DOC_TYPE, mo.getId());
        for (InventoryReservation reservation : holds)
        {
            BigDecimal remaining = nvl(reservation.getReservedQty()).subtract(nvl(reservation.getFulfilledQty()));
            if (remaining.signum() > 0)
            {
                reservationService.release(reservation.getId(), operator);
            }
        }
    }

    private Map<Long, List<InventoryReservation>> reservationsByLine(Long moId)
    {
        List<InventoryReservation> reservations = allocationService.listActiveBySourceDoc(SOURCE_DOC_TYPE, moId);
        Map<Long, List<InventoryReservation>> grouped = new LinkedHashMap<>();
        for (InventoryReservation reservation : reservations)
        {
            if (reservation.getSourceLineId() != null)
            {
                grouped.computeIfAbsent(reservation.getSourceLineId(), key -> new ArrayList<>()).add(reservation);
            }
        }
        return grouped;
    }

    private Map<Long, MrpPurchaseSuggestion> openSuggestions(Long moId)
    {
        List<MrpPurchaseSuggestion> opens = suggestionMapper.selectList(
                new LambdaQueryWrapper<MrpPurchaseSuggestion>()
                        .eq(MrpPurchaseSuggestion::getSourceMoId, moId)
                        .eq(MrpPurchaseSuggestion::getStatus, MRP_OPEN)
                        .orderByAsc(MrpPurchaseSuggestion::getId));
        Map<Long, MrpPurchaseSuggestion> byMaterial = new LinkedHashMap<>();
        for (MrpPurchaseSuggestion open : opens)
        {
            byMaterial.putIfAbsent(open.getMaterialId(), open);
        }
        return byMaterial;
    }

    private void ignoreSuggestion(MrpPurchaseSuggestion suggestion, String remark, String operator)
    {
        MrpPurchaseSuggestion update = new MrpPurchaseSuggestion();
        update.setId(suggestion.getId());
        update.setStatus(MRP_IGNORED);
        update.setRemark(remark);
        update.setUpdateBy(operator);
        suggestionMapper.updateById(update);
    }

    /**
     * MRP 下推工单作废：关联建议回到 OPEN 并物理删除关系行。
     * <p>
     * 已下推工单字段必须用 UpdateWrapper 显式置 null，updateById 会忽略 null 字段。
     * 只回滚仍处于 CONVERTED 且指向本工单的建议，已被后续批次改写的不动。
     * </p>
     */
    private void restoreMrpSuggestions(ProductionOrder mo, String operator)
    {
        List<ProductionOrderMrpRel> rels = relMapper.selectByOrderId(mo.getId());
        for (ProductionOrderMrpRel rel : rels)
        {
            productionSuggestionMapper.update(null, new LambdaUpdateWrapper<MrpProductionSuggestion>()
                    .eq(MrpProductionSuggestion::getId, rel.getSuggestionId())
                    .eq(MrpProductionSuggestion::getStatus, MPS_CONVERTED)
                    .eq(MrpProductionSuggestion::getProductionOrderId, mo.getId())
                    .set(MrpProductionSuggestion::getStatus, MRP_OPEN)
                    .set(MrpProductionSuggestion::getProductionOrderId, null)
                    .set(MrpProductionSuggestion::getProductionOrderNo, null)
                    .set(MrpProductionSuggestion::getUpdateBy, operator));
            relMapper.deleteById(rel.getId());
        }
    }

    /**
     * 受影响物料编码（产出 + 用料，去重限长），只用于重算批次溯源，不参与运算口径。
     */
    private String affectedItemsOf(ProductionOrder mo, List<ProductionOrderMaterial> lines)
    {
        LinkedHashSet<String> codes = new LinkedHashSet<>();
        if (StringUtils.hasText(mo.getProductCode()))
        {
            codes.add(mo.getProductCode());
        }
        if (lines != null)
        {
            for (ProductionOrderMaterial line : lines)
            {
                if (StringUtils.hasText(line.getMaterialCode()))
                {
                    codes.add(line.getMaterialCode());
                }
            }
        }
        return codes.stream().limit(AFFECTED_ITEM_LIMIT).collect(Collectors.joining(","));
    }

    private void fillProductSnapshot(ProductionOrder mo, Material product)
    {
        mo.setProductCode(product.getMaterialCode());
        mo.setProductName(product.getMaterialName());
        mo.setSpecModel(product.getSpecModel());
        mo.setBaseUnitId(product.getBaseUnitId());
        String uom = product.getBaseUnitId() == null ? null
                : materialInfoFiller.loadUnitNames(List.of(product.getBaseUnitId())).get(product.getBaseUnitId());
        mo.setBaseUom(StringUtils.hasText(uom) ? uom : product.getBaseUnitName());
    }

    private void fillSiteSnapshot(ProductionOrder mo)
    {
        Map<Long, Site> cache = new HashMap<>();
        if (mo.getWorkshopSiteId() != null)
        {
            Site workshop = requireSite(cache, mo.getWorkshopSiteId(), "生产车间");
            mo.setWorkshopSiteCode(workshop.getSiteCode());
            mo.setWorkshopSiteName(workshop.getSiteName());
        }
        if (mo.getTargetWarehouseSiteId() == null)
        {
            return;
        }
        Site warehouse = requireSite(cache, mo.getTargetWarehouseSiteId(), "完工入库仓库");
        mo.setTargetWarehouseName(warehouse.getSiteName());
        Site zone = null;
        if (mo.getTargetZoneSiteId() != null)
        {
            zone = requireSite(cache, mo.getTargetZoneSiteId(), "完工入库库区");
            if (!isUnder(zone, warehouse))
            {
                throw new ServiceException("完工入库库区【" + zone.getSiteName() + "】不属于所选仓库");
            }
        }
        if (mo.getTargetLocationSiteId() != null)
        {
            Site location = requireSite(cache, mo.getTargetLocationSiteId(), "完工入库库位");
            if (zone != null && !isUnder(location, zone))
            {
                throw new ServiceException("完工入库库位【" + location.getSiteName() + "】不属于所选库区");
            }
            mo.setTargetLocationCode(location.getSiteCode());
        }
    }

    private Material loadMaterial(Long materialId, String label)
    {
        if (materialId == null)
        {
            throw new ServiceException(label + "不能为空");
        }
        Material material = materialInfoFiller.loadMaterials(List.of(materialId)).get(materialId);
        if (material == null)
        {
            throw new ServiceException(label + "不存在或已删除");
        }
        return material;
    }

    /**
     * 发布工单状态变更事件（Q094，BORY-12-0173）：与状态日志同事务同步发布，
     * 供 PMC 回写排程任务状态（{@code ProductionOrderTaskStatusListener}）。
     * 仅在状态真实变更处调用；裸 new 构造的测试环境无发布器时静默跳过，
     * Spring 容器内 {@code ApplicationEventPublisher} 必然存在。
     */
    private void publishMoStatusEvent(Long moId, String moNo, String eventCode,
            String fromMoStatus, String toMoStatus, String operator)
    {
        if (eventPublisher == null || moId == null || !StringUtils.hasText(toMoStatus)
                || toMoStatus.equals(fromMoStatus))
        {
            return;
        }
        eventPublisher.publishEvent(new ProductionOrderStatusEvent(moId, moNo, eventCode,
                fromMoStatus, toMoStatus, operator));
    }

    private ProductionOrder lockMo(Long moId)
    {
        if (moId == null)
        {
            throw new ServiceException("生产工单ID不能为空");
        }
        ProductionOrder mo = moMapper.selectByIdForUpdate(moId);
        if (mo == null)
        {
            throw new ServiceException("生产工单不存在或已删除");
        }
        return mo;
    }

    private void assertStatusIn(ProductionOrder mo, String action, String... allowed)
    {
        for (String status : allowed)
        {
            if (status.equals(mo.getMoStatus()))
            {
                return;
            }
        }
        throw new ServiceException(String.format("工单【%s】当前状态不允许%s", mo.getMoNo(), action));
    }

    /**
     * 超计划报工守卫：同工单同工序累计（合格+报废）不得超过计划数量。
     * <p>
     * 报工表无工序级计划量，mes_work_order_operation 也未建实体，故按工单 plan_qty 封顶，
     * 且没有可靠的损耗容差来源，不放大上限。
     * </p>
     */
    private void assertReportWithinPlan(ProductionOrder mo, Integer operationSeq, BigDecimal thisQty)
    {
        BigDecimal reported = ZERO_QTY;
        List<ProductionWorkReport> rows = reportMapper.selectList(new LambdaQueryWrapper<ProductionWorkReport>()
                .eq(ProductionWorkReport::getMoId, mo.getId())
                .eq(ProductionWorkReport::getOperationSeq, operationSeq));
        if (rows != null)
        {
            for (ProductionWorkReport row : rows)
            {
                reported = reported.add(nvl(row.getQualifiedQty())).add(nvl(row.getScrapQty()));
            }
        }
        BigDecimal planQty = nvl(mo.getPlanQty());
        BigDecimal total = reported.add(thisQty);
        if (total.compareTo(planQty) > 0)
        {
            throw new ServiceException(String.format("工序 %s 累计报工 %s 超计划数量 %s（已报 %s，本次 %s）",
                    operationSeq, plain(total), plain(planQty), plain(reported), plain(thisQty)));
        }
    }

    /**
     * 完工≤合格报工守卫（BORY-12-0082）：工单已存在有效报工时，累计完工数量
     * 不得超过累计合格报工量（qualified_qty 汇总）。
     * <p>
     * 完工数量直接驱动成品入库过账，超出报工实际合格产出会造成虚增库存与成本。
     * 口径说明：只汇总合格量，报工报废不计入完工额度；无任何有效报工时放行，
     * 维持「未报工直接完工」既有流程（报工不是完工的前置条件）。校验放在完工动作
     * 而非报工动作：completed_qty 唯一写入点是 completeMo，报工只会抬高上限无从拦截。
     * 逻辑删除由 {@code @TableLogic} 过滤，仅统计存续报工。
     * </p>
     */
    private void assertCompleteWithinReports(ProductionOrder mo, BigDecimal thisCompleted)
    {
        List<ProductionWorkReport> rows = reportMapper.selectList(new LambdaQueryWrapper<ProductionWorkReport>()
                .eq(ProductionWorkReport::getMoId, mo.getId()));
        if (rows == null || rows.isEmpty())
        {
            return;
        }
        BigDecimal qualifiedReported = ZERO_QTY;
        for (ProductionWorkReport row : rows)
        {
            qualifiedReported = qualifiedReported.add(nvl(row.getQualifiedQty()));
        }
        if (thisCompleted.compareTo(qualifiedReported) > 0)
        {
            throw new ServiceException(String.format("累计完工数量 %s 超过累计合格报工 %s，请先补报工或核减完工数量",
                    plain(thisCompleted), plain(qualifiedReported)));
        }
    }

    private void assertPlanDates(ProductionOrder mo)
    {
        if (mo.getPlanStartDate() != null && mo.getPlanEndDate() != null
                && mo.getPlanEndDate().isBefore(mo.getPlanStartDate()))
        {
            throw new ServiceException("计划完工日期不能早计划开工日期");
        }
    }

    private Site requireSite(Long siteId, String label)
    {
        return requireSite(new HashMap<>(), siteId, label);
    }

    private Site requireSite(Map<Long, Site> cache, Long siteId, String label)
    {
        Site site = cache.get(siteId);
        if (site == null)
        {
            site = siteId == null ? null : siteMapper.selectById(siteId);
            if (site == null)
            {
                throw new ServiceException(label + "不存在或已删除");
            }
            if (!SITE_ENABLED.equals(site.getStatus()))
            {
                throw new ServiceException(label + "【" + site.getSiteName() + "】已停用");
            }
            cache.put(siteId, site);
        }
        return site;
    }

    private boolean isUnder(Site child, Site parent)
    {
        return parent.getNodePath() != null && child.getNodePath() != null
                && child.getNodePath().startsWith(parent.getNodePath());
    }

    /** 单耗 = 分子 / 分母 / BOM 基准产出量 */
    private BigDecimal unitUsage(MaterialBomItem item, BigDecimal bomBaseQty)
    {
        BigDecimal numerator = positiveOrDefault(item.getNumeratorQty(), BigDecimal.ONE);
        BigDecimal denominator = positiveOrDefault(item.getDenominatorQty(), BigDecimal.ONE);
        return numerator.divide(denominator, USAGE_SCALE, RoundingMode.HALF_UP)
                .divide(bomBaseQty, USAGE_SCALE, RoundingMode.HALF_UP);
    }

    /** 需求量 = 计划数量 × 单耗 × (1 + 损耗率/100)，损耗率是百分数 */
    private BigDecimal requiredOf(BigDecimal planQty, BigDecimal unitUsage, BigDecimal scrapRate)
    {
        BigDecimal rate = BigDecimal.ONE.add(nvl(scrapRate).divide(HUNDRED, 8, RoundingMode.HALF_UP));
        return planQty.multiply(unitUsage).multiply(rate).setScale(QTY_SCALE, RoundingMode.HALF_UP);
    }

    /** 未领量 = 需求 − 已领 + 已退，退料视为需要重新补领 */
    private BigDecimal unissuedOf(ProductionOrderMaterial line)
    {
        BigDecimal unissued = nvl(line.getRequiredQty()).subtract(nvl(line.getIssuedQty()))
                .add(nvl(line.getReturnedQty()));
        return unissued.signum() < 0 ? ZERO_QTY : unissued;
    }

    /** 仍在锁定的预占量 = Σ(预占量 − 已核销量)，核销部分已体现在已领数量里 */
    private BigDecimal establishedQty(List<InventoryReservation> reservations)
    {
        BigDecimal total = ZERO_QTY;
        if (reservations != null)
        {
            for (InventoryReservation reservation : reservations)
            {
                BigDecimal hold = nvl(reservation.getReservedQty()).subtract(nvl(reservation.getFulfilledQty()));
                total = total.add(hold.signum() > 0 ? hold : ZERO_QTY);
            }
        }
        return total;
    }

    private String lineNoLabel(ProductionOrderMaterial line)
    {
        return String.valueOf(line.getLineNo() == null ? 0 : line.getLineNo() / 10);
    }

    private BigDecimal nvl(BigDecimal value)
    {
        return value == null ? ZERO_QTY : value.setScale(QTY_SCALE, RoundingMode.HALF_UP);
    }

    private BigDecimal scale(BigDecimal value)
    {
        return value == null ? ZERO_QTY : value.setScale(QTY_SCALE, RoundingMode.HALF_UP);
    }

    private BigDecimal positiveOrDefault(BigDecimal value, BigDecimal fallback)
    {
        return value == null || value.signum() <= 0 ? fallback : value;
    }

    private String plain(BigDecimal value)
    {
        return value == null ? "0" : value.stripTrailingZeros().toPlainString();
    }

    /** 领料拆分片段：出库明细及其所属发料仓库 */
    private record PickSlice(Long warehouseSiteId, InventoryIssueItem item)
    {
    }
}
