#!/usr/bin/env bash
# 门禁 G5（BORY-12-0323 裁定）：库存批次口径双向守卫
#
# 背景裁定（用户 2026-12-13 01:05）：委外域两套批次口径**刻意双轨并存，不得统一**——
#   · ERP 结存侧（inv_balance，六元组 material_id + warehouse_site_id + zone_site_id
#     + location_site_id + lot_no + stock_status，见 uk_inv_balance）：入库与出库批次
#     一律以物料主档 material.is_batch 为准。判定写法固定为
#     "1".equals(material.getIsBatch())，非批次物料或主档查不到一律落空串 ''。
#     否则出库侧清空批次后按 '' 定位不到结存行，该余额永久不可领用（0118/0323 缺陷本体）。
#   · 外协仓台账侧（inv_outside_stock）：维持按**单据批次**分维，**不接 is_batch**。
#     该台账记供应商处委外在制料，不属本厂可领用库存，不会形成死库存。
#
# 本脚本两面都拦，防止后续「库存批次统一 / 余额清洗 / 委外收发料重构」把裁定抹平：
#   A) ERP 过账命令构造方必须持有 is_batch 判定；缺判定且无豁免注释 → 违规
#   B) 外协台账侧不得出现 is_batch / resolveLotNo 判定（被"统一"掉即回归）
#   C) 双口径裁定的注释锚点不得被整体删除
# 依赖：bash 3.2+ / grep / find（无 JVM、无凭据、可在干净检出执行）
# 豁免：确属有意例外的过账点，在该文件内写一行 `// lot-batch-ok <原因>`（G4 同族约定）
# 用法：
#   ./scripts/quality-gates/check-lot-batch-scope.sh              # 校验当前仓库
#   ./scripts/quality-gates/check-lot-batch-scope.sh --root DIR   # 干净克隆/隔离树演练
#   ./scripts/quality-gates/check-lot-batch-scope.sh --verbose    # 打印逐文件判定明细
# 退出码：0 通过 / 1 违规 / 2 环境或参数错误
set -euo pipefail

ROOT=""
VERBOSE=0
while [ $# -gt 0 ]; do
  case "$1" in
    --root)
      [ $# -ge 2 ] || { echo "参数错误：--root 需要一个目录" >&2; exit 2; }
      ROOT="$2"; shift 2 ;;
    --verbose) VERBOSE=1; shift ;;
    -h|--help) sed -n '1,26p' "$0"; exit 0 ;;
    *) echo "参数错误：未知选项 $1" >&2; exit 2 ;;
  esac
done

if [ -z "$ROOT" ]; then
  ROOT="$(pwd)"
fi
if [ ! -d "$ROOT" ]; then
  echo "环境错误：目录不存在 $ROOT" >&2
  exit 2
fi
if [ ! -d "$ROOT/bory-pmc/src/main/java" ]; then
  echo "环境错误：$ROOT 不是 BORY 仓库根（缺 bory-pmc/src/main/java）" >&2
  exit 2
fi

ERP_MARKER="lot-batch-ok"
RULING_ANCHOR="BORY-12-0323"
LEDGER_FILES="bory-pmc/src/main/java/com/bory/outsource/service/impl/OutsideStockDomainServiceImpl.java
bory-pmc/src/main/java/com/bory/outsource/domain/dto/OutsideStockCommand.java"

violations=0
erp_checked=0
erp_clean=0
erp_exempt=0
ledger_checked=0

say() { [ "$VERBOSE" -eq 1 ] && printf '  %s\n' "$*" || true; }
fail() { printf 'VIOLATION: %s\n' "$*" >&2; violations=$((violations + 1)); }

printf 'G5 库存批次口径守卫（root=%s）\n' "$ROOT"

# ---------- A) ERP 过账命令构造方必须按 is_batch 清洗 ----------
while IFS= read -r f; do
  rel="${f#"$ROOT"/}"
  erp_checked=$((erp_checked + 1))
  if grep -q 'getIsBatch' "$f"; then
    erp_clean=$((erp_clean + 1))
    say "A OK   ${rel}（is_batch 判定在位）"
  elif grep -q "$ERP_MARKER" "$f"; then
    erp_exempt=$((erp_exempt + 1))
    say "A 豁免 ${rel}（$(grep -m1 "$ERP_MARKER" "$f" | sed 's/^[[:space:]]*//')）"
  else
    fail "A) $rel 构造 ERP 过账命令但未引用物料主档 is_batch（会写出口侧无法核销的带批次余额）；确属有意例外请写一行 '// $ERP_MARKER <原因>'"
  fi
done < <(grep -rl --include='*.java' -e 'new InboundCommand(' -e 'new OutboundCommand(' \
  "$ROOT"/bory-*/src/main/java 2>/dev/null | sort)

if [ "$erp_checked" -eq 0 ]; then
  echo "环境错误：未找到任何构造 InboundCommand/OutboundCommand 的源文件（仓库结构已变，请同步本门禁）" >&2
  exit 2
fi

# ---------- B) 外协台账侧维持单据批次双轨 ----------
while IFS= read -r rel; do
  [ -n "$rel" ] || continue
  f="$ROOT/$rel"
  if [ ! -f "$f" ]; then
    fail "B) 预期存在的外协台账文件缺失：${rel}（台账分维已重构？请同步本门禁与 BORY-12-0323 裁定）"
    continue
  fi
  ledger_checked=$((ledger_checked + 1))
  if grep -q -e 'getIsBatch' -e 'resolveLotNo' "$f"; then
    fail "B) $rel 出现了 is_batch/resolveLotNo 判定——外协仓台账按裁定维持单据批次，不得套用普通仓清洗（见 BORY-12-0323）"
  else
    say "B OK   ${rel}（台账侧未被 is_batch 污染）"
  fi
done <<< "$LEDGER_FILES"

# ---------- C) 裁定注释锚点不得被整体抹除 ----------
anchor_hits=$(grep -rc --include='*.java' "$RULING_ANCHOR" "$ROOT"/bory-pmc/src/main/java 2>/dev/null \
  | awk -F: '{s+=$2} END {printf "%d", s+0}' || true)
if [ "${anchor_hits:-0}" -lt 3 ]; then
  fail "C) bory-pmc 主源码内 '$RULING_ANCHOR' 锚点注释只剩 ${anchor_hits} 处（应为 4 处双口径注释）——裁定说明不得随重构消失"
else
  say "C OK   双口径裁定注释 ${anchor_hits} 处在位"
fi

printf '明细：ERP 过账构造方 %d 个（清洗 %d / 豁免 %d）· 台账守卫 %d 个文件 · 裁定锚点 %s 处\n' \
  "$erp_checked" "$erp_clean" "$erp_exempt" "$ledger_checked" "$anchor_hits"

if [ "$violations" -gt 0 ]; then
  printf 'G5 结果：FAIL（%d 项违规）\n' "$violations"
  exit 1
fi
printf 'G5 结果：PASS\n'
exit 0
