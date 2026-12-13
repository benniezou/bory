#!/usr/bin/env bash
# 安装辅助 Git Hooks（pre-commit / pre-push）到本仓库 .git/hooks/。
# 实现方式：**复制文件**（不写 git config、不使用 core.hooksPath，避免改动仓库/全局配置）。
# 已存在的同名非本仓库 hook 会备份为 <name>.bak-<时间戳> 后替换；重复执行幂等。
# 提醒：hook 是辅助门禁，可被 --no-verify 跳过，且不会自动安装到其他人机器；
#      强制门禁是 CI（.github/workflows/quality-gates.yml）。
set -euo pipefail

SRC_DIR="$(cd "$(dirname "$0")" && pwd)"
GIT_DIR="$(git rev-parse --git-dir 2>/dev/null)" || {
  echo "当前目录不在 git 仓库内：$PWD" >&2
  exit 2
}
HOOKS_DIR="$GIT_DIR/hooks"
[ -d "$HOOKS_DIR" ] || mkdir -p "$HOOKS_DIR"

marker="bory quality-gate hook (辅助门禁)"
installed=0
skipped=0
backed=0
for name in pre-commit pre-push; do
  src="$SRC_DIR/$name"
  dst="$HOOKS_DIR/$name"
  [ -f "$src" ] || { echo "缺少源 hook：$src" >&2; exit 2; }
  if [ -f "$dst" ] && ! grep -q "$marker" "$dst" 2>/dev/null; then
    ts="$(date +%Y%m%d-%H%M%S)"
    cp -p "$dst" "$dst.bak-$ts"
    echo "  备份已有 $name → $name.bak-$ts"
    backed=$((backed + 1))
  elif [ -f "$dst" ] && cmp -s "$src" "$dst"; then
    echo "  ${name}：已是最新版本，跳过"
    skipped=$((skipped + 1))
    continue
  fi
  cp "$src" "$dst"
  chmod +x "$dst"
  # 复制后校验可执行位与内容一致，避免半途失败留下不可执行 hook
  [ -x "$dst" ] || { echo "  ${name}：可执行位设置失败" >&2; exit 1; }
  cmp -s "$src" "$dst" || { echo "  ${name}：内容校验不一致" >&2; exit 1; }
  echo "  ${name}：已安装（${dst}）"
  installed=$((installed + 1))
done

echo "完成：新装/更新 $installed 个，跳过 $skipped 个，备份 $backed 个"
echo "卸载：rm \"$HOOKS_DIR/pre-commit\" \"$HOOKS_DIR/pre-push\"（备份文件按需恢复）"
echo "注意：--no-verify 可跳过本地 hook；合并前的 CI 才是强制门禁。"
