#!/usr/bin/env bash
# =====================================================================
# G4 — HRM 审计列写入守卫（BE-03.2.1.3.3 D③）
#
# 依据：T0-3 / T0-4 实测，12 张 hr_* 主档表的 create_by/update_by 是 BIGINT，
# 平台 BoryMetaObjectHandler 在无登录态时兜底写字符串 'system' → MySQL ERROR 1366。
# 因此 Ruling L 规定「HRM 写路径必须显式传数字串操作人」。这条约定此前只靠人审，
# 本门禁把它机械化：bory-hrm 生产码里任何 Mapper 写调用，所在方法必须出现
# 审计维护动作（requireOperator / operatorId / applyCreateAudit / applyUpdateAudit /
# setCreateBy / setUpdateBy），否则判定违规。
#
# 用法：
#   bash scripts/quality-gates/check-hrm-audit-writes.sh          # 扫 bory-hrm 生产码
#   bash scripts/quality-gates/check-hrm-audit-writes.sh <源根>    # 指定源根（负例自测用）
#
# 退出码：0 通过 / 1 违规 / 2 环境或参数错误
#
# 口径边界（实现即口径，不外挂基线文件）：
#   - 方法体靠花括号配对推边界；// 与 * 开头的行不参与写调用识别，
#     所以 javadoc/行注释里的 {@code xxxMapper.insert(...)} 不会被误计。
#   - 5 张无 create_by 的表（hr_employee_attachment / hr_employee_no_sequence /
#     hr_org_change_log / hr_org_closure / hr_org_structure_lock）按 mapper 类型名放行：
#     先扫字段/构造参数声明建立「变量名 → 无审计列 mapper」映射，再据此豁免，只计数不静默。
#   - 确属无需审计列的新场景，在该行加 // hrm-audit-ok <原因> 显式豁免（review 可追到）。
# =====================================================================
set -u

REPO_ROOT=$(cd "$(dirname "$0")/../.." && pwd)
SRC_ROOT="${1:-$REPO_ROOT/bory-hrm/src/main/java}"
[ -d "$SRC_ROOT" ] || { echo "G4: 源根不存在: $SRC_ROOT" >&2; exit 2; }
command -v awk >/dev/null 2>&1 || { echo "G4: 本机缺少 awk" >&2; exit 2; }

# 对应表无 create_by/update_by 的 mapper（2026-12-14 对 aerps information_schema 实测口径）
NO_AUDIT_MAPPER='HrEmployeeAttachmentMapper|HrEmployeeNoSequenceMapper|HrOrgChangeLogMapper|HrOrgClosureMapper|HrOrgStructureLockMapper'

TMP=$(mktemp) || { echo "G4: 临时文件创建失败" >&2; exit 2; }
trap 'rm -f "$TMP"' EXIT

FILES=$(find "$SRC_ROOT" -name '*.java' ! -path '*/src/test/*' | sort)
[ -n "$FILES" ] || { echo "G4: $SRC_ROOT 下没有 Java 源文件" >&2; exit 2; }
SCANNED=$(printf '%s\n' "$FILES" | grep -c .)

: > "$TMP"
for file in $FILES; do
    awk -v rel="${file#"$REPO_ROOT"/}" -v no_audit="$NO_AUDIT_MAPPER" '
        BEGIN {
            write_re  = "[A-Za-z0-9_]*[Mm]apper\\.(insert|update|delete)[A-Za-z0-9_]*\\("
            audit_re  = "requireOperator\\(|applyCreateAudit\\(|applyUpdateAudit\\(|setCreateBy\\(|setUpdateBy\\(|operatorId|OperatorId"
            exempt_re = "hrm-audit-ok"
            decl_re   = "(" no_audit ")[ \t]+[a-zA-Z_][A-Za-z0-9_]*"
            inmethod = 0; body = 0; depth = 0
            has_write = 0; has_audit = 0; is_allowed = 0; write_no = 0; write_text = ""
        }
        function strip(s) { sub(/\/\/.*$/, "", s); return s }
        function is_comment(s) { return s ~ /^[ \t]*(\/\/|\*|\/\*)/ }
        function snippet(s) { gsub(/^[ \t]+/, "", s); if (length(s) > 88) s = substr(s, 1, 88) "..."; return s }
        function close_method() {
            if (!has_write) { reset(); return }
            if (has_audit) { passed++ }
            else if (is_allowed) { allowed++ }
            else { printf "%s:%d  %s\n", rel, write_no, snippet(write_text); bad++ }
            reset()
        }
        function reset() {
            inmethod = 0; body = 0; depth = 0
            has_write = 0; has_audit = 0; is_allowed = 0
        }
        # 第一遍：登记无审计列 mapper 的变量名
        FNR == NR {
            if (match($0, decl_re)) {
                t = substr($0, RSTART, RLENGTH)
                n = split(t, parts, /[ \t]+/)
                if (n >= 2) allowed_var[parts[n]] = 1
            }
            next
        }
        # 第二遍：逐方法判定
        {
            raw = $0
            if (inmethod == 0) {
                if (raw ~ /^[ \t]*(public|private|protected)[ \t]/ && raw ~ /\(/ && raw !~ /=/ && !is_comment(raw)) {
                    inmethod = 1
                } else {
                    next
                }
            }
            if (!is_comment(raw)) {
                code = strip(raw)
                if (code ~ write_re) {
                    has_write = 1; write_no = FNR; write_text = raw
                    if (match(code, "[A-Za-z0-9_]*[Mm]apper\\.")) {
                        receiver = substr(code, RSTART, RLENGTH - 1)
                        if (receiver in allowed_var) { is_allowed = 1 }
                    }
                }
                if (code ~ audit_re) { has_audit = 1 }
            }
            if (raw ~ exempt_re) { has_audit = 1 }

            if (is_comment(raw)) { opens = 0; closes = 0 }
            else {
                line = strip(raw)
                opens = gsub(/\{/, "{", line)
                closes = gsub(/\}/, "}", line)
            }
            if (opens > 0) { body = 1 }
            depth += opens - closes
            if (body == 1 && depth <= 0) { close_method() }
            else if (body == 0 && raw ~ /;[ \t]*$/) { reset() }   # 字段声明 / 接口抽象方法，不是方法体
        }
        END { printf "__STATS__ %d %d %d\n", bad + 0, passed + 0, allowed + 0 }
    ' "$file" "$file" >> "$TMP"
done

eval "$(awk '/^__STATS__/ { b += $2; p += $3; a += $4 }
    END { printf "VIOLATIONS=%d CHECKED=%d ALLOWED=%d\n", b + 0, p + 0, a + 0 }' "$TMP")"
grep -v '^__STATS__' "$TMP" || true

echo "G4 扫描 $SCANNED 个 Java 文件：审计维护达标的 Mapper 写方法 ${CHECKED:-0} 个，无审计列表白名单 ${ALLOWED:-0} 处，违规 ${VIOLATIONS:-0} 处。"
if [ "${VIOLATIONS:-0}" -gt 0 ]; then
    echo "结论：存在未显式维护操作人的 HRM 写调用（BIGINT 审计列会撞 MySQL 1366）。"
    echo "处置：调用前 requireOperator(...)，或经 applyCreateAudit/applyUpdateAudit 覆写；"
    echo "      确属无需审计列的场景在该行加 // hrm-audit-ok <原因> 并注明表名。"
    exit 1
fi
exit 0
