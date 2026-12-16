package com.bory.gad.vendor.service;

import com.bory.gad.vendor.dto.VendorActionRequest;
import com.bory.gad.vendor.vo.VendorActionResultVO;

/**
 * 服务商状态动作服务（启用 / 暂停 / 恢复 / 关闭）。
 *
 * <p>两个入口的语义必须分清：
 * <ul>
 *   <li>{@link #preview}：只判断，不写库。给前端弹窗展示「为什么不能关闭」；</li>
 *   <li>{@link #execute}：重新读库、重新检查、再写库。
 *       <b>绝不把 preview 的结论当作执行许可</b>——两次调用之间状态可能已经变了。</li>
 * </ul>
 */
public interface IVendorActionService {

    VendorActionResultVO preview(VendorActionRequest request);

    VendorActionResultVO execute(VendorActionRequest request, String idempotencyKey);
}
