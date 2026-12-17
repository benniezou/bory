package com.bory.web.controller.print.job;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.domain.entity.User;
import com.bory.common.enums.BusinessType;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.SecurityUtils;
import com.bory.common.utils.StringUtils;
import com.bory.print.domain.Job;
import com.bory.print.domain.Template;
import com.bory.print.service.IJobService;
import com.bory.print.service.IRenderService;
import com.bory.print.service.ITemplateService;
import com.bory.purchase.domain.PurchaseOrder;
import com.bory.purchase.domain.PurchaseOrderItem;
import com.bory.purchase.service.IPurchaseOrderService;
import com.bory.system.service.IUserService;
import tools.jackson.databind.json.JsonMapper;

/**
 * 业务单据打印入口 控制器
 *
 * <p>业务模块提供单据数据，打印中心负责模板解析、参数快照与任务创建：
 * 服务端按当前已批准模板冻结参数 JSON（header 标量 + items 明细数组），
 * 渲染与代理分发沿用 /print/job 既有链路。首个接入业务为采购订单。</p>
 *
 * @author bory
 */
@RestController
@RequestMapping("/print/biz")
public class BizController extends BaseController
{
    private static final Logger log = LoggerFactory.getLogger(BizController.class);

    /** 采购订单业务类型（与 print_template.biz_type 一致） */
    private static final String BIZ_PURCHASE_ORDER = "PURCHASE_ORDER";

    private static final JsonMapper JSON = JsonMapper.builder().build();

    @Autowired
    private IPurchaseOrderService purchaseOrderService;

    @Autowired
    private IJobService printJobService;

    @Autowired
    private ITemplateService printTemplateService;

    @Autowired
    private IRenderService printRenderService;

    @Autowired
    private IUserService userService;

    /**
     * 采购订单打印：按已批准模板创建任务并立即渲染归档
     *
     * <p>返回 { job, renderError? }：任务创建成功但 PDF 渲染失败时 renderError 非空，
     * 任务仍留在待打印队列，可在打印任务页重试渲染或直接由代理取走。</p>
     */
    @PreAuthorize("@ss.hasPermi('print:job:add')")
    @Log(title = "采购订单打印", businessType = BusinessType.OTHER)
    @RepeatSubmit(interval = 3000, message = "打印任务正在创建，请勿重复提交")
    @PostMapping("/purchase-order/{poId}")
    public AjaxResult printPurchaseOrder(@PathVariable Long poId,
            @RequestParam(required = false) Integer copies,
            @RequestParam(required = false) String printerCode)
    {
        Template template = printTemplateService.selectActiveTemplateByBizType(BIZ_PURCHASE_ORDER);
        if (template == null)
        {
            throw new ServiceException("未找到业务类型 PURCHASE_ORDER 的已批准打印模板，请先在打印中心完成模板设计与批准");
        }
        PurchaseOrder order = purchaseOrderService.selectOrderById(poId);
        Job job = new Job();
        job.setTemplateId(template.getId());
        job.setBizType(BIZ_PURCHASE_ORDER);
        job.setBizId(order.getId());
        job.setBizNo(order.getPoNo());
        job.setCopies(copies == null ? 1 : Math.max(1, Math.min(copies, 99)));
        job.setPrinterCode(StringUtils.trimToNull(printerCode));
        job.setParamsJson(buildPurchaseParams(order));
        job = printJobService.createJob(job);

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("job", job);
        try
        {
            data.put("job", printRenderService.renderJob(job.getId(), SecurityUtils.getUsername()));
        }
        catch (Exception e)
        {
            log.warn("打印任务渲染失败：jobId={}, bizType={}, bizNo={}",
                    job.getId(), job.getBizType(), job.getBizNo(), e);
            data.put("renderError", e.getMessage());
        }
        return success(data);
    }

    /**
     * 采购订单参数快照：header 标量 + items 数组（明细循环表的行数据源）
     */
    private String buildPurchaseParams(PurchaseOrder order)
    {
        Map<String, Object> params = new LinkedHashMap<>();
        params.put("poNo", text(order.getPoNo()));
        params.put("supplierCode", text(order.getSupplierCode()));
        params.put("supplierName", text(order.getSupplierName()));
        params.put("orderDate", text(order.getOrderDate()));
        params.put("deliveryDate", text(order.getDeliveryDate()));
        params.put("currency", text(order.getCurrency()));
        params.put("buyerName", buyerName(order.getBuyerUserId()));
        params.put("paymentDays", text(order.getPaymentDays()));
        params.put("untaxedAmount", amount(order.getUntaxedAmount()));
        params.put("taxAmount", amount(order.getTaxAmount()));
        params.put("totalAmount", amount(order.getTotalAmount()));
        params.put("remark", text(order.getRemark()));

        List<Map<String, Object>> items = new ArrayList<>();
        if (order.getItems() != null)
        {
            for (PurchaseOrderItem item : order.getItems())
            {
                Map<String, Object> row = new LinkedHashMap<>();
                row.put("lineNo", text(item.getLineNo()));
                row.put("materialCode", text(item.getMaterialCode()));
                row.put("materialName", text(item.getMaterialName()));
                row.put("specModel", text(item.getSpecModel()));
                row.put("unitName", text(item.getUnitName()));
                row.put("orderQty", amount(item.getOrderQty()));
                row.put("unitPrice", amount(item.getUnitPrice()));
                row.put("taxRate", amount(item.getTaxRate()));
                row.put("totalAmount", amount(item.getTotalAmount()));
                row.put("deliveryDate", text(item.getDeliveryDate()));
                row.put("receivedQty", amount(item.getReceivedQty()));
                items.add(row);
            }
        }
        params.put("items", items);

        try
        {
            return JSON.writeValueAsString(params);
        }
        catch (Exception e)
        {
            throw new ServiceException("打印参数序列化失败：" + e.getMessage());
        }
    }

    private String buyerName(Long userId)
    {
        if (userId == null)
        {
            return "";
        }
        User user = userService.selectUserById(userId);
        if (user == null)
        {
            return "";
        }
        String name = StringUtils.trimToNull(user.getCnName());
        return name != null ? name : StringUtils.trimToEmpty(user.getUserName());
    }

    private static String text(Object value)
    {
        return value == null ? "" : String.valueOf(value);
    }

    private static String amount(BigDecimal value)
    {
        return value == null ? "" : value.stripTrailingZeros().toPlainString();
    }
}
