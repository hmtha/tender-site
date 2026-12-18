#!/usr/bin/env bash
# 招标采购平台 - 启动脚本（Linux / macOS）
set -e

cd "$(dirname "$0")/.."

echo "============================================"
echo "  招标采购平台 - 启动脚本"
echo "============================================"

if ! command -v java >/dev/null 2>&1; then
    echo "[错误] 未检测到 java，请先安装 JDK 17 或更高版本。"
    exit 1
fi

if [ ! -f target/tender-site.jar ]; then
    echo "[1/2] 未发现构建产物，正在编译打包（首次执行需下载依赖）..."
    ./mvnw -B -DskipTests package
else
    echo "[1/2] 已存在构建产物 target/tender-site.jar"
fi

echo "[2/2] 正在启动服务，访问地址：http://localhost:8080"
echo "      演示账号：admin/admin123（管理员）  huayu/bidder123（供应商）"
echo "      按 Ctrl+C 停止服务"
echo
exec java -jar target/tender-site.jar
