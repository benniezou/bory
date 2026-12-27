#!/usr/bin/env bash
set -euo pipefail

usage() {
  cat <<'EOF'
用法：check-code-rule-collisions.sh --sql <dump.sql[.gz]> [--verbose]

离线解析数据库转储中的 `sys_code_rule` 数据行，检查启用规则（status='0'）是否
存在相同的编码签名 (prefix, date_format, sequence_length, reset_type)。
相同签名的启用规则会生成同一码空间的编号，导致单据号跨规则静默混淆。

本检查不连接数据库、不读取 deploy/ 下文件；转储路径由 --sql 显式传入。
支持 mysqldump 生成的 plain SQL 与 .gz 文件。

退出码：
  0  未发现重复签名
  1  发现重复签名（每组输出一行 VIOLATION）
  2  参数/环境/解析错误（无法确认结果）
EOF
}

SQL_FILE=""
VERBOSE=0

while [ "$#" -gt 0 ]; do
  case "$1" in
    --sql)
      if [ "$#" -lt 2 ]; then
        echo "环境错误：--sql 缺少文件路径" >&2
        usage >&2
        exit 2
      fi
      SQL_FILE="$2"
      shift 2
      ;;
    --sql=*)
      SQL_FILE="${1#--sql=}"
      shift
      ;;
    --verbose)
      VERBOSE=1
      shift
      ;;
    -h|--help)
      usage
      exit 0
      ;;
    *)
      echo "环境错误：未知参数 $1" >&2
      usage >&2
      exit 2
      ;;
  esac
done

if [ -z "$SQL_FILE" ]; then
  echo "环境错误：必须通过 --sql 指定转储文件" >&2
  usage >&2
  exit 2
fi

if [ ! -r "$SQL_FILE" ]; then
  echo "环境错误：转储文件不存在或不可读：$SQL_FILE" >&2
  exit 2
fi

if ! command -v python3 >/dev/null 2>&1; then
  echo "环境错误：缺少 python3" >&2
  exit 2
fi

python3 - "$SQL_FILE" "$VERBOSE" <<'PY'
# -*- coding: utf-8 -*-
import gzip
import re
import sys

CHUNK = 1 << 20
DEFAULT_COLUMNS = [
    "id", "rule_code", "rule_name", "prefix", "date_format",
    "sequence_length", "reset_type", "status", "create_time", "update_time",
]
REQUIRED_COLUMNS = (
    "rule_code", "prefix", "date_format", "sequence_length", "reset_type", "status",
)
CONSTRAINT_HEADS = {
    "PRIMARY", "UNIQUE", "KEY", "CONSTRAINT", "FOREIGN",
    "INDEX", "FULLTEXT", "SPATIAL", "CHECK",
}
INSERT_MODIFIERS = {"LOW_PRIORITY", "DELAYED", "HIGH_PRIORITY", "IGNORE"}

WS_RE = re.compile(r"\s+")
WORD_RE = re.compile(r"[A-Za-z0-9_$]+")
QUOTE_PATTERNS = {
    "'": re.compile(r"'(?:[^'\\]|\\.|'')*'", re.S),
    '"': re.compile(r'"(?:[^"\\]|\\.|"")*"', re.S),
    "`": re.compile(r"`(?:[^`]|``)*`", re.S),
}
NORMAL_MARK_RE = re.compile(r"['\"`;#]|--|/\*|;")
QUOTED_STOP = {
    "'": re.compile(r"['\\]"),
    '"': re.compile(r'["\\]'),
    "`": re.compile(r"[`\\]"),
}
ESCAPES = {"0": "\0", "b": "\b", "n": "\n", "r": "\r", "t": "\t", "Z": "\x1a"}


class ParseError(Exception):
    pass


def trim(value):
    return "" if value is None else str(value).strip()


def decode_quoted(raw, quote):
    inner = raw[1:-1]
    out = []
    i = 0
    while i < len(inner):
        ch = inner[i]
        if ch == "\\" and i + 1 < len(inner):
            nxt = inner[i + 1]
            out.append(ESCAPES.get(nxt, nxt))
            i += 2
            continue
        if ch == quote and i + 1 < len(inner) and inner[i + 1] == quote:
            out.append(quote)
            i += 2
            continue
        out.append(ch)
        i += 1
    return "".join(out)


def normalize_sequence_length(value):
    text = trim(value)
    try:
        return str(int(text, 10))
    except ValueError:
        raise ParseError("sequence_length 非整数")


class SqlSource:
    def __init__(self, path):
        self.path = path
        with open(path, "rb") as probe:
            magic = probe.read(2)
        self.is_gz = magic == b"\x1f\x8b"
        if self.is_gz:
            self.fh = gzip.open(path, "rt", encoding="utf-8", errors="replace", newline="")
        else:
            self.fh = open(path, "rt", encoding="utf-8", errors="replace", newline="")
        self.buf = ""
        self.pos = 0
        self.eof = False

    def close(self):
        self.fh.close()

    def _read_more(self):
        if self.eof:
            return False
        if self.pos > (4 << 20) and self.pos > len(self.buf) // 2:
            self.buf = self.buf[self.pos:]
            self.pos = 0
        chunk = self.fh.read(CHUNK)
        if not chunk:
            self.eof = True
            return False
        self.buf += chunk
        return True

    def _ensure(self, count=1):
        while len(self.buf) - self.pos < count:
            if not self._read_more():
                return False
        return True

    def _starts(self, prefix):
        self._ensure(len(prefix))
        return self.buf.startswith(prefix, self.pos)

    def _match_full(self, pattern):
        while True:
            match = pattern.match(self.buf, self.pos)
            if match:
                self.pos = match.end()
                return match.group(0)
            if not self._read_more():
                raise ParseError("SQL 字符串或注释未闭合")

    def _skip_line_comment(self):
        while True:
            idx = self.buf.find("\n", self.pos)
            if idx != -1:
                self.pos = idx + 1
                return
            self.pos = len(self.buf)
            if not self._read_more():
                return

    def _skip_block_comment(self):
        self.pos += 2
        while True:
            idx = self.buf.find("*/", self.pos)
            if idx != -1:
                self.pos = idx + 2
                return
            if self.buf.endswith("*"):
                self.pos = len(self.buf) - 1
            else:
                self.pos = len(self.buf)
            if not self._read_more():
                raise ParseError("SQL 块注释未闭合")

    def next_token(self):
        while True:
            if not self._ensure(1):
                return None
            ch = self.buf[self.pos]
            if ch.isspace():
                match = WS_RE.match(self.buf, self.pos)
                if match:
                    self.pos = match.end()
                else:
                    self.pos += 1
                continue
            if ch == "-" and self._starts("--"):
                if self._ensure(3):
                    third = self.buf[self.pos + 2]
                    if third.isspace() or ord(third) < 32:
                        self.pos += 2
                        self._skip_line_comment()
                        continue
                elif self.eof:
                    pass
            if ch == "/" and self._starts("/*"):
                self._skip_block_comment()
                continue
            if ch == "#":
                self.pos += 1
                self._skip_line_comment()
                continue
            if ch in QUOTE_PATTERNS:
                raw = self._match_full(QUOTE_PATTERNS[ch])
                kind = "IDENT" if ch == "`" else "STR"
                return (kind, decode_quoted(raw, ch))
            if ch in "(),;.":
                self.pos += 1
                return ("PUNCT", ch)
            match = WORD_RE.match(self.buf, self.pos)
            if match:
                self.pos = match.end()
                return ("WORD", match.group(0))
            self.pos += 1
            return ("PUNCT", ch)

    def skip_to_semicolon(self):
        state = "NORMAL"
        quote = None
        pending_escape = False
        while True:
            if state == "NORMAL":
                match = NORMAL_MARK_RE.search(self.buf, self.pos)
                if not match:
                    keep = 1 if self.buf.endswith(("-", "/")) else 0
                    end = len(self.buf) - keep
                    if end < self.pos:
                        end = self.pos
                    self.pos = end
                    if not self._read_more():
                        return
                    continue
                token = match.group(0)
                if token == ";":
                    self.pos = match.end()
                    return
                if token in ("'", '"', "`"):
                    state = "QUOTE"
                    quote = token
                    pending_escape = False
                    self.pos = match.end()
                    continue
                if token == "--":
                    self.pos = match.end()
                    if self._ensure(1):
                        ch = self.buf[self.pos]
                        if ch.isspace() or ord(ch) < 32:
                            state = "LINE"
                            continue
                    elif self.eof:
                        return
                    continue
                if token == "/*":
                    state = "BLOCK"
                    self.pos = match.end()
                    continue
                if token == "#":
                    state = "LINE"
                    self.pos = match.end()
                    continue
            elif state == "QUOTE":
                if pending_escape:
                    if not self._ensure(1):
                        return
                    self.pos += 1
                    pending_escape = False
                    continue
                match = QUOTED_STOP[quote].search(self.buf, self.pos)
                if not match:
                    self.pos = len(self.buf)
                    if not self._read_more():
                        return
                    continue
                idx = match.start()
                ch = self.buf[idx]
                if ch == "\\":
                    self.pos = idx + 1
                    pending_escape = True
                    continue
                self.pos = idx + 1
                if not self._ensure(1):
                    state = "NORMAL"
                    continue
                if self.buf[self.pos] == quote:
                    self.pos += 1
                    continue
                state = "NORMAL"
            elif state == "BLOCK":
                idx = self.buf.find("*/", self.pos)
                if idx != -1:
                    self.pos = idx + 2
                    state = "NORMAL"
                    continue
                if self.buf.endswith("*"):
                    self.pos = len(self.buf) - 1
                else:
                    self.pos = len(self.buf)
                if not self._read_more():
                    return
            elif state == "LINE":
                idx = self.buf.find("\n", self.pos)
                if idx != -1:
                    self.pos = idx + 1
                    state = "NORMAL"
                    continue
                self.pos = len(self.buf)
                if not self._read_more():
                    return


class TokenStream:
    def __init__(self, source):
        self.source = source
        self.pending = []

    def next(self):
        if self.pending:
            return self.pending.pop()
        return self.source.next_token()

    def push(self, token):
        self.pending.append(token)

    def peek(self):
        token = self.next()
        if token is not None:
            self.push(token)
        return token

    def skip_to_semicolon(self):
        self.pending.clear()
        self.source.skip_to_semicolon()


def parse_ident_chain(stream, token):
    if token is None or token[0] not in ("WORD", "IDENT"):
        return None
    parts = [token[1]]
    while True:
        token = stream.next()
        if token is None:
            return parts[-1]
        if token == ("PUNCT", "."):
            nxt = stream.next()
            if nxt is None or nxt[0] not in ("WORD", "IDENT"):
                raise ParseError("表名限定格式错误")
            parts.append(nxt[1])
            continue
        stream.push(token)
        return parts[-1]


def parse_value(stream):
    token = stream.next()
    if token is None:
        raise ParseError("VALUES 值缺失")
    if token[0] == "STR":
        return token[1]
    if token[0] == "WORD":
        return None if token[1].upper() == "NULL" else token[1]
    if token in (("PUNCT", "-"), ("PUNCT", "+")):
        nxt = stream.next()
        if nxt is None or nxt[0] != "WORD":
            raise ParseError("VALUES 数值格式错误")
        return token[1] + nxt[1]
    raise ParseError("VALUES 值格式错误")


class CollisionGate:
    def __init__(self, path, verbose):
        self.path = path
        self.verbose = verbose
        self.table_columns = None
        self.total_rows = 0
        self.enabled_rows = 0
        self.disabled_rows = 0
        self.groups = {}

    def add_rows(self, raw_rows, explicit_columns):
        columns = explicit_columns or self.table_columns or DEFAULT_COLUMNS
        for fields in raw_rows:
            if len(fields) != len(columns):
                raise ParseError(
                    "sys_code_rule 行字段数与列数不匹配：期望 %d，实际 %d"
                    % (len(columns), len(fields))
                )
            row = dict(zip(columns, fields))
            self.total_rows += 1
            for name in REQUIRED_COLUMNS:
                if name not in row:
                    raise ParseError("sys_code_rule 缺少必需列：%s" % name)
            if trim(row.get("status")) != "0":
                self.disabled_rows += 1
                continue
            self.enabled_rows += 1
            signature = (
                trim(row.get("prefix")),
                trim(row.get("date_format")),
                normalize_sequence_length(row.get("sequence_length")),
                trim(row.get("reset_type")).upper(),
            )
            self.groups.setdefault(signature, []).append(
                (trim(row.get("rule_code")), trim(row.get("id")))
            )

    def parse_insert(self, stream):
        while True:
            token = stream.next()
            if token is None:
                return
            if token == ("PUNCT", ";"):
                return
            if token[0] == "WORD" and token[1].upper() in INSERT_MODIFIERS:
                continue
            if token[0] == "WORD" and token[1].upper() == "INTO":
                break
            stream.skip_to_semicolon()
            return
        table = parse_ident_chain(stream, stream.next())
        if not table:
            raise ParseError("INSERT 表名解析失败")
        if table.lower() != "sys_code_rule":
            stream.skip_to_semicolon()
            return

        columns = None
        if stream.peek() == ("PUNCT", "("):
            stream.next()
            columns = []
            while True:
                token = stream.next()
                if token is None:
                    raise ParseError("INSERT 列清单未闭合")
                if token[0] not in ("WORD", "IDENT"):
                    raise ParseError("INSERT 列清单格式错误")
                columns.append(token[1].lower())
                sep = stream.next()
                if sep == ("PUNCT", ","):
                    continue
                if sep == ("PUNCT", ")"):
                    break
                raise ParseError("INSERT 列清单分隔错误")
            if not columns:
                raise ParseError("INSERT 列清单为空")

        token = stream.next()
        if not (token and token[0] == "WORD" and token[1].upper() in ("VALUES", "VALUE")):
            raise ParseError("INSERT INTO sys_code_rule 缺少 VALUES")

        raw_rows = []
        token = stream.next()
        while token is not None:
            if token == ("PUNCT", ";"):
                break
            if token != ("PUNCT", "("):
                raise ParseError("INSERT VALUES 行格式错误")
            fields = [parse_value(stream)]
            while True:
                sep = stream.next()
                if sep == ("PUNCT", ","):
                    fields.append(parse_value(stream))
                    continue
                if sep == ("PUNCT", ")"):
                    break
                raise ParseError("INSERT VALUES 字段分隔错误")
            raw_rows.append(fields)
            token = stream.next()
            if token == ("PUNCT", ","):
                token = stream.next()
                continue
            if token is None or token == ("PUNCT", ";"):
                break
            raise ParseError("INSERT VALUES 行分隔错误")
        if not raw_rows:
            raise ParseError("sys_code_rule INSERT 未包含数据行")
        self.add_rows(raw_rows, columns)

    def parse_create(self, stream):
        token = stream.next()
        if token and token[0] == "WORD" and token[1].upper() == "TEMPORARY":
            token = stream.next()
        if not (token and token[0] == "WORD" and token[1].upper() == "TABLE"):
            stream.skip_to_semicolon()
            return
        token = stream.next()
        if token and token[0] == "WORD" and token[1].upper() == "IF":
            not_tok = stream.next()
            exists_tok = stream.next()
            if not (
                not_tok and not_tok[0] == "WORD" and not_tok[1].upper() == "NOT"
                and exists_tok and exists_tok[0] == "WORD" and exists_tok[1].upper() == "EXISTS"
            ):
                stream.skip_to_semicolon()
                return
            token = stream.next()
        table = parse_ident_chain(stream, token)
        if not table:
            stream.skip_to_semicolon()
            return
        if table.lower() != "sys_code_rule":
            stream.skip_to_semicolon()
            return
        if stream.peek() != ("PUNCT", "("):
            stream.skip_to_semicolon()
            return
        stream.next()
        columns = []
        depth = 1
        first = None
        while True:
            token = stream.next()
            if token is None:
                raise ParseError("CREATE TABLE sys_code_rule 未闭合")
            if token == ("PUNCT", "("):
                depth += 1
                continue
            if token == ("PUNCT", ")"):
                depth -= 1
                if depth == 0:
                    break
                continue
            if depth == 1:
                if token == ("PUNCT", ","):
                    first = None
                    continue
                if first is None:
                    first = token
                    if token[0] in ("WORD", "IDENT") and token[1].upper() not in CONSTRAINT_HEADS:
                        columns.append(token[1].lower())
        if columns:
            self.table_columns = columns
        stream.skip_to_semicolon()

    def run(self):
        source = SqlSource(self.path)
        try:
            stream = TokenStream(source)
            while True:
                token = stream.next()
                if token is None:
                    break
                if token == ("PUNCT", ";"):
                    continue
                if token[0] == "WORD":
                    word = token[1].upper()
                    if word in ("INSERT", "REPLACE"):
                        self.parse_insert(stream)
                        continue
                    if word == "CREATE":
                        self.parse_create(stream)
                        continue
                stream.skip_to_semicolon()
            if self.total_rows == 0:
                raise ParseError("未找到 sys_code_rule 数据行（需提供含该表数据的转储）")
            return self.report(source.is_gz)
        finally:
            source.close()

    def report(self, is_gz):
        duplicate_signatures = sorted(
            signature for signature, items in self.groups.items() if len(items) >= 2
        )
        involved = sum(len(self.groups[signature]) for signature in duplicate_signatures)
        if self.verbose:
            print("来源：%s（%s）" % (self.path, "gzip" if is_gz else "plain"))
            print("解析列：%s" % ",".join(self.table_columns or DEFAULT_COLUMNS))
        for signature in duplicate_signatures:
            items = sorted(self.groups[signature], key=lambda item: (item[0], item[1]))
            labels = "、".join(
                ("%s(id=%s)" % (code or "?", rule_id)) if rule_id else (code or "?")
                for code, rule_id in items
            )
            print(
                "VIOLATION: 编码规则签名重复 "
                "[prefix=%s, date_format=%s, sequence_length=%s, reset_type=%s] "
                "被 %d 条启用规则共用：%s"
                % (signature[0], signature[1], signature[2], signature[3], len(items), labels)
            )
        print(
            "明细：sys_code_rule 行 %d（启用 %d / 非启用 %d）· 重复签名组 %d · 涉及规则 %d"
            % (self.total_rows, self.enabled_rows, self.disabled_rows,
               len(duplicate_signatures), involved)
        )
        if duplicate_signatures:
            print("G6 结果：FAIL（%d 组重复）" % len(duplicate_signatures))
            return 1
        print("G6 结果：PASS")
        return 0


def main():
    try:
        gate = CollisionGate(sys.argv[1], sys.argv[2] == "1")
        return gate.run()
    except ParseError as exc:
        print("环境错误：%s" % exc, file=sys.stderr)
        return 2
    except Exception as exc:
        print("环境错误：读取或解析转储失败（%s：%s）" % (type(exc).__name__, exc), file=sys.stderr)
        return 2


sys.exit(main())
PY
