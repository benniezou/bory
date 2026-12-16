package com.bory.gad.purchase.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.BusinessNumberGenerator;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.common.support.RequestFingerprint;
import com.bory.gad.purchase.constants.ItemRules;
import com.bory.gad.purchase.constants.SupplyActions;
import com.bory.gad.purchase.domain.Item;
import com.bory.gad.purchase.domain.StockScrap;
import com.bory.gad.purchase.domain.StockScrapLine;
import com.bory.gad.purchase.dto.StockScrapLineInput;
import com.bory.gad.purchase.dto.StockScrapQuery;
import com.bory.gad.purchase.dto.StockScrapUpsertRequest;
import com.bory.gad.purchase.mapper.ItemMapper;
import com.bory.gad.purchase.mapper.StockScrapLineMapper;
import com.bory.gad.purchase.mapper.StockScrapMapper;
import com.bory.gad.purchase.service.StockScrapService;
import com.bory.gad.purchase.vo.StockScrapLineVO;
import com.bory.gad.purchase.vo.StockScrapVO;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * 库存报废编排（GAD-02.2.6）。
 *
 * <p>状态机：DRAFT → SUBMITTED → APPROVED/REJECTED → POSTED；审批冻结占用（可用→冻结），
 * 处置过账扣减现存与冻结；处置后可由冲销单置为 REVERSED。
 */
@Service
public class StockScrapServiceImpl implements StockScrapService {

    private static final String BIZ = StockScrapTxService.BIZ;

    private static final List<String> DISPOSAL_METHODS = Arrays.asList(
            StockScrap.DISPOSAL_DISCARD, StockScrap.DISPOSAL_RECYCLE, StockScrap.DISPOSAL_OTHER);

    private final StockScrapMapper scrapMapper;

    private final StockScrapLineMapper lineMapper;

    private final ItemMapper itemMapper;

    private final StockScrapTxService txService;

    private final IdempotencyGuard idempotencyGuard;

    private final CompanyScopeResolver companyScopeResolver;

    private final BusinessNumberGenerator numberGenerator;

    public StockScrapServiceImpl(StockScrapMapper scrapMapper, StockScrapLineMapper lineMapper,
                                 ItemMapper itemMapper, StockScrapTxService txService,
                                 IdempotencyGuard idempotencyGuard, CompanyScopeResolver companyScopeResolver,
                                 BusinessNumberGenerator numberGenerator) {
        this.scrapMapper = scrapMapper;
        this.lineMapper = lineMapper;
        this.itemMapper = itemMapper;
        this.txService = txService;
        this.idempotencyGuard = idempotencyGuard;
        this.companyScopeResolver = companyScopeResolver;
        this.numberGenerator = numberGenerator;
    }

    // ------------------------------------------------------------ 查询

    @Override
    public IPage<StockScrapVO> page(StockScrapQuery query) {
        Long companyId = requireCompany(query.getCompanyId());
        long pageNum = query.getPageNum() <= 0L ? 1L : query.getPageNum();
        long pageSize = query.getPageSize() <= 0L ? 10L : Math.min(query.getPageSize(), 200L);
        Page<StockScrap> page = new Page<>(pageNum, pageSize);
        var wrapper = Wrappers.<StockScrap>lambdaQuery()
                .eq(StockScrap::getCompanyId, companyId)
                .eq(StringUtils.hasText(query.getStatus()), StockScrap::getStatus, trim(query.getStatus()))
                .eq(query.getApplicantId() != null, StockScrap::getApplicantId, query.getApplicantId())
                .ge(query.getBeginDate() != null, StockScrap::getScrapDate, query.getBeginDate())
                .le(query.getEndDate() != null, StockScrap::getScrapDate, query.getEndDate())
                .orderByDesc(StockScrap::getCreatedAt)
                .orderByDesc(StockScrap::getId);
        if (StringUtils.hasText(query.getKeyword())) {
            String kw = query.getKeyword().trim();
            wrapper.and(w -> w.like(StockScrap::getScrapNo, kw).or().like(StockScrap::getScrapReason, kw));
        }
        IPage<StockScrap> source = scrapMapper.selectPage(page, wrapper);
        Page<StockScrapVO> result = new Page<>(source.getCurrent(), source.getSize(), source.getTotal());
        OperatorContext operator = OperatorContext.current();
        result.setRecords(source.getRecords().stream()
                .map(scrap -> toVO(scrap, null, null, operator))
                .collect(Collectors.toList()));
        return result;
    }

    @Override
    public StockScrapVO detail(Long companyId, Long id) {
        Long company = requireCompany(companyId);
        StockScrap scrap = require(company, id);
        List<StockScrapLine> lines = listLines(id);
        return toVO(scrap, lines, loadItems(lines), OperatorContext.current());
    }

    @Override
    public List<String> availableActions(Long companyId, Long id) {
        Long company = requireCompany(companyId);
        StockScrap scrap = require(company, id);
        return actionsOf(scrap, OperatorContext.current());
    }

    // ------------------------------------------------------------ 写动作

    @Override
    public String create(StockScrapUpsertRequest request, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = fingerprint("CREATE", companyId, null, request);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        StockScrap scrap = new StockScrap();
        applyHeader(scrap, request, companyId, operator);
        scrap.setScrapNo(numberGenerator.next(StockScrapTxService.NUMBER_BIZ, null));
        scrap.setStatus(StockScrap.STATUS_DRAFT);
        List<StockScrapLine> lines = buildLines(companyId, request.getLines());
        return String.valueOf(txService.create(scrap, lines, operator, key, fingerprint, "CREATE"));
    }

    @Override
    public void update(StockScrapUpsertRequest request, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        StockScrap current = require(companyId, request.getId());
        if (!StockScrap.STATUS_DRAFT.equals(current.getStatus())) {
            throw new ServiceException("仅草稿报废单可修改，当前状态：" + current.getStatus());
        }
        String fingerprint = fingerprint("UPDATE", companyId, current.getId(), request);
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        StockScrap patch = new StockScrap();
        applyHeader(patch, request, companyId, operator);
        patch.setId(current.getId());
        patch.setScrapNo(current.getScrapNo());
        txService.update(companyId, patch, buildLines(companyId, request.getLines()),
                operator, key, fingerprint);
    }

    @Override
    public void submit(Long companyIdRaw, Long id, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(companyIdRaw);
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        StockScrap current = require(companyId, id);
        if (!StockScrap.STATUS_DRAFT.equals(current.getStatus())) {
            throw new ServiceException("仅草稿报废单可提交，当前状态：" + current.getStatus());
        }
        String fingerprint = fingerprint("SUBMIT", companyId, id, null);
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        if (listLines(id).isEmpty()) {
            throw new ServiceException("报废明细为空，不能提交");
        }
        StockScrap patch = new StockScrap();
        patch.setStatus(StockScrap.STATUS_SUBMITTED);
        patch.setScrapNo(current.getScrapNo());
        patch.setSubmittedAt(LocalDateTime.now());
        txService.transition(companyId, id, StockScrap.STATUS_DRAFT, patch, SupplyActions.SUBMIT,
                null, null, null, operator, key, fingerprint);
    }

    /** 审批通过：冻结报废占用（可用→冻结）。 */
    @Override
    public void approve(Long companyIdRaw, Long id, String comment, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(companyIdRaw);
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        StockScrap current = require(companyId, id);
        if (!StockScrap.STATUS_SUBMITTED.equals(current.getStatus())) {
            throw new ServiceException("仅已提交的报废单可审批，当前状态：" + current.getStatus());
        }
        assertNotSelfReview(current, operator, "审批");
        String fingerprint = fingerprint("APPROVE", companyId, id, null);
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        String text = trimToNull(comment, 500);
        StockScrap patch = new StockScrap();
        patch.setStatus(StockScrap.STATUS_APPROVED);
        patch.setScrapNo(current.getScrapNo());
        patch.setReviewResult(StockScrap.REVIEW_APPROVED);
        patch.setReviewerId(operator.getOperatorId());
        patch.setReviewedAt(LocalDateTime.now());
        patch.setReviewComment(text);
        txService.approve(companyId, current, listLines(id), patch, text, operator, key, fingerprint);
    }

    @Override
    public void reject(Long companyIdRaw, Long id, String reason, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(companyIdRaw);
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        StockScrap current = require(companyId, id);
        if (!StockScrap.STATUS_SUBMITTED.equals(current.getStatus())) {
            throw new ServiceException("仅已提交的报废单可驳回，当前状态：" + current.getStatus());
        }
        assertNotSelfReview(current, operator, "驳回");
        String text = requireText(reason, "驳回原因", 500);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, "REJECT", str(companyId), str(id), trim(text)));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        StockScrap patch = new StockScrap();
        patch.setStatus(StockScrap.STATUS_REJECTED);
        patch.setScrapNo(current.getScrapNo());
        patch.setReviewResult(StockScrap.REVIEW_REJECTED);
        patch.setReviewerId(operator.getOperatorId());
        patch.setReviewedAt(LocalDateTime.now());
        patch.setReviewComment(text);
        txService.transition(companyId, id, StockScrap.STATUS_SUBMITTED, patch, SupplyActions.REJECT,
                current.getReviewResult(), StockScrap.REVIEW_REJECTED, text, operator, key, fingerprint);
    }

    /** 处置过账：处置人不得是申请人、制单人或审核人。 */
    @Override
    public void dispose(Long companyIdRaw, Long id, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(companyIdRaw);
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        StockScrap current = require(companyId, id);
        if (!StockScrap.STATUS_APPROVED.equals(current.getStatus())) {
            throw new ServiceException("仅审批通过的报废单可处置过账，当前状态：" + current.getStatus());
        }
        if (Objects.equals(current.getApplicantId(), operator.getOperatorId())
                || Objects.equals(current.getCreatedBy(), operator.getOperatorId())
                || Objects.equals(current.getReviewerId(), operator.getOperatorId())) {
            throw new ServiceException("处置人不能是申请人、制单人或审核人本人，请由其他人员执行");
        }
        String fingerprint = fingerprint("DISPOSE", companyId, id, null);
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        txService.dispose(companyId, current, listLines(id), operator, key, fingerprint);
    }

    @Override
    public void cancel(Long companyIdRaw, Long id, String reason, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(companyIdRaw);
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        StockScrap current = require(companyId, id);
        String status = current.getStatus();
        boolean cancellable = StockScrap.STATUS_DRAFT.equals(status) || StockScrap.STATUS_SUBMITTED.equals(status)
                || StockScrap.STATUS_REJECTED.equals(status) || StockScrap.STATUS_APPROVED.equals(status);
        if (!cancellable) {
            throw new ServiceException("已处置过账的报废单不能取消，请走冲销；当前状态：" + status);
        }
        String text = requireText(reason, "取消原因", 500);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, "CANCEL", str(companyId), str(id), trim(text)));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        txService.cancel(companyId, current, listLines(id), text, operator, key, fingerprint);
    }

    @Override
    public void remove(Long companyIdRaw, Long id, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(companyIdRaw);
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        StockScrap current = require(companyId, id);
        if (!StockScrap.STATUS_DRAFT.equals(current.getStatus())) {
            throw new ServiceException("仅草稿报废单可删除；已提交的请改用取消");
        }
        String fingerprint = fingerprint("REMOVE", companyId, id, null);
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        txService.remove(companyId, current, operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 内部

    private void assertNotSelfReview(StockScrap current, OperatorContext operator, String action) {
        if (Objects.equals(current.getCreatedBy(), operator.getOperatorId())
                || Objects.equals(current.getApplicantId(), operator.getOperatorId())) {
            throw new ServiceException("不能由申请人/制单人本人" + action + "，请交由他人处理");
        }
    }

    private void applyHeader(StockScrap scrap, StockScrapUpsertRequest request, Long companyId,
                             OperatorContext operator) {
        String disposal = StringUtils.hasText(request.getDisposalMethod())
                ? request.getDisposalMethod().trim() : StockScrap.DISPOSAL_DISCARD;
        if (!DISPOSAL_METHODS.contains(disposal)) {
            throw new ServiceException("处置方式仅支持 DISCARD/RECYCLE/OTHER");
        }
        scrap.setCompanyId(companyId);
        scrap.setScrapDate(request.getScrapDate() == null ? LocalDateTime.now() : request.getScrapDate());
        scrap.setApplicantId(request.getApplicantId() != null ? request.getApplicantId()
                : operator.getOperatorId());
        scrap.setScrapReason(requireText(request.getScrapReason(), "报废原因", 500));
        scrap.setDisposalMethod(disposal);
        scrap.setRemark(trimToNull(request.getRemark(), 500));
    }

    private List<StockScrapLine> buildLines(Long companyId, List<StockScrapLineInput> inputs) {
        if (inputs == null || inputs.isEmpty()) {
            throw new ServiceException("请至少填写一行报废明细");
        }
        if (inputs.size() > 100) {
            throw new ServiceException("报废明细最多 100 行");
        }
        List<StockScrapLine> lines = new ArrayList<>(inputs.size());
        int no = 1;
        for (StockScrapLineInput input : inputs) {
            if (input == null || input.getItemId() == null) {
                throw new ServiceException("第 " + no + " 行缺少物品");
            }
            if (input.getLocationId() == null) {
                throw new ServiceException("第 " + no + " 行缺少报废仓位");
            }
            if (input.getScrapQty() == null || input.getScrapQty().compareTo(BigDecimal.ZERO) <= 0) {
                throw new ServiceException("第 " + no + " 行报废数量必须大于 0");
            }
            Item item = itemMapper.selectOne(Wrappers.<Item>lambdaQuery()
                    .eq(Item::getId, input.getItemId())
                    .eq(Item::getCompanyId, companyId)
                    .last("LIMIT 1"));
            if (item == null) {
                throw new ServiceException("物品不存在或无权访问（行 " + no + "）");
            }
            if (!ItemRules.STATUS_ACTIVE.equals(item.getStatus())) {
                throw new ServiceException("物品 " + item.getItemCode() + " 非生效状态，不能报废");
            }
            if (!Integer.valueOf(1).equals(item.getInventoryControl())) {
                throw new ServiceException("物品 " + item.getItemCode() + " 未纳入库存管理，不能报废");
            }
            StockScrapLine line = new StockScrapLine();
            line.setLineNo(no++);
            line.setItemId(item.getId());
            line.setLocationId(input.getLocationId());
            line.setLotNo(normalizeLot(input.getLotNo()));
            line.setUnitCode(item.getUnitCode());
            line.setScrapQty(input.getScrapQty());
            line.setReasonDetail(trimToNull(input.getReasonDetail(), 300));
            lines.add(line);
        }
        return lines;
    }

    private List<StockScrapLine> listLines(Long scrapId) {
        return lineMapper.selectList(Wrappers.<StockScrapLine>lambdaQuery()
                .eq(StockScrapLine::getScrapId, scrapId)
                .orderByAsc(StockScrapLine::getLineNo));
    }

    private Map<Long, Item> loadItems(List<StockScrapLine> lines) {
        Map<Long, Item> items = new HashMap<>();
        if (lines == null || lines.isEmpty()) {
            return items;
        }
        List<Long> ids = lines.stream().map(StockScrapLine::getItemId).filter(Objects::nonNull)
                .distinct().collect(Collectors.toList());
        if (!ids.isEmpty()) {
            for (Item item : itemMapper.selectBatchIds(ids)) {
                items.put(item.getId(), item);
            }
        }
        return items;
    }

    private List<String> actionsOf(StockScrap scrap, OperatorContext operator) {
        List<String> actions = new ArrayList<>();
        Long op = operator.getOperatorId();
        boolean self = Objects.equals(scrap.getCreatedBy(), op) || Objects.equals(scrap.getApplicantId(), op);
        String status = scrap.getStatus();
        if (StockScrap.STATUS_DRAFT.equals(status)) {
            actions.addAll(Arrays.asList(SupplyActions.EDIT, SupplyActions.SUBMIT,
                    SupplyActions.CANCEL, SupplyActions.REMOVE));
        } else if (StockScrap.STATUS_SUBMITTED.equals(status)) {
            if (!self) {
                actions.addAll(Arrays.asList(SupplyActions.CONFIRM, SupplyActions.REJECT));
            }
            actions.add(SupplyActions.CANCEL);
        } else if (StockScrap.STATUS_APPROVED.equals(status)) {
            if (!self && !Objects.equals(scrap.getReviewerId(), op)) {
                actions.add(SupplyActions.DISPOSE);
            }
            actions.add(SupplyActions.CANCEL);
        } else if (StockScrap.STATUS_REJECTED.equals(status)) {
            actions.add(SupplyActions.CANCEL);
        } else {
            actions.add(SupplyActions.VIEW);
        }
        return actions;
    }

    private StockScrapVO toVO(StockScrap scrap, List<StockScrapLine> lines, Map<Long, Item> items,
                              OperatorContext operator) {
        StockScrapVO vo = new StockScrapVO();
        vo.setId(String.valueOf(scrap.getId()));
        vo.setCompanyId(String.valueOf(scrap.getCompanyId()));
        vo.setScrapNo(scrap.getScrapNo());
        vo.setScrapDate(dateTime(scrap.getScrapDate()));
        vo.setApplicantId(id(scrap.getApplicantId()));
        vo.setScrapReason(scrap.getScrapReason());
        vo.setDisposalMethod(scrap.getDisposalMethod());
        vo.setStatus(scrap.getStatus());
        vo.setSubmittedAt(dateTime(scrap.getSubmittedAt()));
        vo.setReviewerId(id(scrap.getReviewerId()));
        vo.setReviewedAt(dateTime(scrap.getReviewedAt()));
        vo.setReviewResult(scrap.getReviewResult());
        vo.setReviewComment(scrap.getReviewComment());
        vo.setConfirmedBy(id(scrap.getConfirmedBy()));
        vo.setConfirmedAt(dateTime(scrap.getConfirmedAt()));
        vo.setRemark(scrap.getRemark());
        vo.setCreatedBy(id(scrap.getCreatedBy()));
        vo.setCreatedAt(dateTime(scrap.getCreatedAt()));
        vo.setAvailableActions(actionsOf(scrap, operator));
        if (lines != null) {
            vo.setLines(lines.stream()
                    .map(line -> toLineVO(line, items == null ? null : items.get(line.getItemId())))
                    .collect(Collectors.toList()));
        }
        return vo;
    }

    private StockScrapLineVO toLineVO(StockScrapLine line, Item item) {
        StockScrapLineVO vo = new StockScrapLineVO();
        vo.setId(String.valueOf(line.getId()));
        vo.setScrapId(id(line.getScrapId()));
        vo.setLineNo(line.getLineNo());
        vo.setItemId(id(line.getItemId()));
        if (item != null) {
            vo.setItemCode(item.getItemCode());
            vo.setItemName(item.getItemName());
        }
        vo.setLocationId(id(line.getLocationId()));
        vo.setLotNo(line.getLotNo());
        vo.setUnitCode(line.getUnitCode());
        vo.setScrapQty(decimal(line.getScrapQty()));
        vo.setUnitCost(decimal(line.getUnitCost()));
        vo.setScrapAmount(decimal(line.getScrapAmount()));
        vo.setReasonDetail(line.getReasonDetail());
        return vo;
    }

    private StockScrap require(Long companyId, Long id) {
        if (id == null) {
            throw new ServiceException("缺少报废单ID");
        }
        StockScrap current = txService.selectInCompany(companyId, id);
        if (current == null) {
            throw new ServiceException("报废单不存在或无权访问");
        }
        return current;
    }

    private String fingerprint(String action, Long companyId, Long id, StockScrapUpsertRequest request) {
        List<String> parts = new ArrayList<>(Arrays.asList(BIZ, action, str(companyId), str(id)));
        if (request != null) {
            parts.addAll(Arrays.asList(str(request.getScrapDate()), str(request.getApplicantId()),
                    trim(request.getScrapReason()), trim(request.getDisposalMethod()), trim(request.getRemark())));
            if (request.getLines() != null) {
                for (StockScrapLineInput line : request.getLines()) {
                    parts.addAll(Arrays.asList(line == null ? "" : str(line.getItemId()),
                            line == null ? "" : str(line.getLocationId()),
                            line == null ? "" : trim(line.getLotNo()),
                            line == null ? "" : str(line.getScrapQty()),
                            line == null ? "" : trim(line.getReasonDetail())));
                }
            }
        }
        return RequestFingerprint.of(parts);
    }

    private static Long requireCompany(Long companyId) {
        if (companyId == null) {
            throw new ServiceException("缺少公司ID");
        }
        return companyId;
    }

    private static String normalizeLot(String lotNo) {
        if (lotNo == null || lotNo.trim().isEmpty()) {
            return "";
        }
        String trimmed = lotNo.trim();
        if (trimmed.length() > 64) {
            throw new ServiceException("批次号超长，最多 64 字符");
        }
        return trimmed;
    }

    private static String id(Long value) {
        return value == null ? null : String.valueOf(value);
    }

    private static String decimal(BigDecimal value) {
        return value == null ? null : value.toPlainString();
    }

    private static String dateTime(LocalDateTime value) {
        return value == null ? null : value.toString();
    }

    private static String str(Long value) {
        return value == null ? "" : String.valueOf(value);
    }

    private static String str(Object value) {
        return value == null ? "" : String.valueOf(value);
    }

    private static String trim(String value) {
        return value == null ? "" : value.trim();
    }

    private static String trimToNull(String value, int maxLength) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        if (trimmed.isEmpty()) {
            return null;
        }
        if (trimmed.length() > maxLength) {
            throw new ServiceException("内容超长，最多 " + maxLength + " 字符");
        }
        return trimmed;
    }

    private static String requireText(String value, String label, int maxLength) {
        if (!StringUtils.hasText(value)) {
            throw new ServiceException(label + "不能为空");
        }
        return trimToNull(value, maxLength);
    }
}
