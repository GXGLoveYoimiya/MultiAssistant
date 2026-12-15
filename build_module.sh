#!/usr/bin/env bash
# 打包 Multi Assistant 的配套 KernelSU/Magisk 模块（只负责“小爱同学与其他唤醒词同时监听”）
# 产物：上两级目录下的 MultiAssistant_module_<version>.zip
set -e
K="$(cd "$(dirname "$0")" && pwd)"
OUT="$K/../.."
sed -i 's/\r$//' "$K"/module/*
VER=$(grep '^version=' "$K/module/module.prop" | cut -d= -f2)
python -I - "$K/module" "$OUT/MultiAssistant_module_$VER.zip" <<'PY'
import sys, os, zipfile
src, out = sys.argv[1], sys.argv[2]
with zipfile.ZipFile(out, "w", zipfile.ZIP_DEFLATED) as z:
    for root, _, files in os.walk(src):
        for f in files:
            p = os.path.join(root, f)
            z.write(p, os.path.relpath(p, src).replace(os.sep, "/"))
print(out)
PY
