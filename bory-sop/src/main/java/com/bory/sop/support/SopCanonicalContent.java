package com.bory.sop.support;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.bory.common.exception.ServiceException;
import com.bory.sop.domain.SopMaster;
import com.bory.sop.domain.SopMedia;
import com.bory.sop.domain.SopStep;
import com.bory.sop.domain.SopVersion;

/**
 * canonical 内容快照构造器（规格 §3.1.10 / §6.1 T1 步骤 4）。
 * <p>序列化纪律：步骤按 step_no、媒体按 sort_no 升序，字段按声明的字典序写入 LinkedHashMap；
 * 雪花 ID 一律存字符串（PM-68B 三.3）；哈希为 sha256 hex 大写，CHAR(64) 落库。</p>
 */
public final class SopCanonicalContent
{
    private SopCanonicalContent()
    {
    }

    /** 四段式：基础 + 内容（步骤/参数/安全说明）+ 资料（文件 ID/名/哈希/版本/顺序）。 */
    public static Map<String, Object> build(SopMaster master, SopVersion version, List<SopStep> steps,
            List<SopMedia> media)
    {
        Map<String, Object> root = new LinkedHashMap<>();
        root.put("schema", SopConstants.SNAPSHOT_SCHEMA_VERSION);
        Map<String, Object> base = new LinkedHashMap<>();
        base.put("sopId", str(master.getId()));
        base.put("sopCode", master.getSopCode());
        base.put("sopName", master.getSopName());
        base.put("versionId", str(version.getId()));
        base.put("versionNo", version.getVersionNo());
        base.put("versionSeq", version.getVersionSeq());
        base.put("riskLevel", master.getRiskLevel());
        base.put("safetyFlag", master.getSafetyFlag());
        root.put("base", base);
        List<Map<String, Object>> stepNodes = new ArrayList<>();
        steps.stream()
                .sorted((a, b) -> Integer.compare(a.getStepNo(), b.getStepNo()))
                .forEach(s -> stepNodes.add(stepNode(s)));
        root.put("steps", stepNodes);
        List<Map<String, Object>> mediaNodes = new ArrayList<>();
        media.stream()
                .sorted((a, b) -> Integer.compare(a.getSortNo(), b.getSortNo()))
                .forEach(m -> mediaNodes.add(mediaNode(m)));
        root.put("media", mediaNodes);
        return root;
    }

    private static Map<String, Object> stepNode(SopStep s)
    {
        Map<String, Object> n = new LinkedHashMap<>();
        n.put("contentText", s.getContentText());
        n.put("confirmRequired", s.getConfirmRequired());
        n.put("evidenceRequired", s.getEvidenceRequired());
        n.put("lowerLimit", dec(s.getLowerLimit()));
        n.put("mustRead", s.getMustRead());
        n.put("paramCode", s.getParamCode());
        n.put("paramName", s.getParamName());
        n.put("precisionScale", s.getPrecisionScale());
        n.put("qmsPlanId", str(s.getQmsPlanId()));
        n.put("qmsPlanVersion", s.getQmsPlanVersion());
        n.put("safetyCriticalFlag", s.getSafetyCriticalFlag());
        n.put("stepGroup", s.getStepGroup());
        n.put("stepNo", s.getStepNo());
        n.put("stepTitle", s.getStepTitle());
        n.put("stepType", s.getStepType());
        n.put("tolerance", s.getTolerance());
        n.put("unit", s.getUnit());
        n.put("upperLimit", dec(s.getUpperLimit()));
        n.put("warningText", s.getWarningText());
        return n;
    }

    private static Map<String, Object> mediaNode(SopMedia m)
    {
        Map<String, Object> n = new LinkedHashMap<>();
        n.put("fileHash", m.getFileHash());
        n.put("fileId", str(m.getFileId()));
        n.put("fileVersionId", str(m.getFileVersionId()));
        n.put("mediaKind", m.getMediaKind());
        n.put("mediaRole", m.getMediaRole());
        n.put("relatedStepId", str(m.getRelatedStepId()));
        n.put("sortNo", m.getSortNo());
        n.put("title", m.getTitle());
        return n;
    }

    /** sha256 hex（大写），canonical JSON 的字节序列进哈希。 */
    public static String sha256Hex(String canonicalJson)
    {
        try
        {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(canonicalJson.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder(64);
            for (byte b : hash)
            {
                sb.append(Character.toUpperCase(Character.forDigit((b >> 4) & 0xF, 16)));
                sb.append(Character.toUpperCase(Character.forDigit(b & 0xF, 16)));
            }
            return sb.toString();
        }
        catch (NoSuchAlgorithmException e)
        {
            throw new ServiceException("SHA-256 摘要不可用，无法计算内容哈希");
        }
    }

    private static String str(Long v)
    {
        return v == null ? null : String.valueOf(v);
    }

    private static String dec(BigDecimal v)
    {
        return v == null ? null : v.stripTrailingZeros().toPlainString();
    }

    /** 时间字段的确定性字符串（快照里只放 epoch millis，避免时区/格式漂移）。 */
    public static String epoch(Date v)
    {
        return v == null ? null : String.valueOf(v.getTime());
    }
}
