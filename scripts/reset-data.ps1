# =============================================================================
#  招标采购平台 - 重置运行数据（Windows）
#
#  由 reset-data.bat 调用。删除 data 目录（数据库 + 上传文件），
#  下次启动时会重新写入演示数据。
# =============================================================================

#Requires -Version 5.1
$ErrorActionPreference = 'Stop'
try { [Console]::OutputEncoding = [System.Text.Encoding]::UTF8 } catch { }
try { chcp.com 65001 | Out-Null } catch { }

$ProjectRoot = Split-Path -Parent $PSScriptRoot
Set-Location $ProjectRoot
$dataDir = Join-Path $ProjectRoot "data"

Write-Host ""
Write-Host "============================================" -ForegroundColor Cyan
Write-Host "   重置运行数据（数据库 + 上传文件）" -ForegroundColor Cyan
Write-Host "============================================" -ForegroundColor Cyan
Write-Host ""
Write-Host "警告：该操作不可恢复，将删除以下内容：" -ForegroundColor Red
Write-Host "  - 全部招标项目、投标记录、注册账号    (data\db)"
Write-Host "  - 全部已上传的招标文件与投标文件      (data\uploads)"
Write-Host ""

# 先检查服务是否仍在运行（数据文件被占用时删除会失败）
$running = $false
try {
    $conn = Get-NetTCPConnection -LocalPort 8080 -State Listen -ErrorAction SilentlyContinue |
            Select-Object -First 1
    if ($conn) { $running = $true }
} catch {
    if (netstat -ano | Select-String ":8080\s+.*LISTENING") { $running = $true }
}

if ($running) {
    Write-Host "[错误] 检测到服务仍在 8080 端口运行，请先停止服务再执行本脚本。" -ForegroundColor Red
    Write-Host "       停止方式：在启动服务的窗口按 Ctrl+C，或执行：" -ForegroundColor Gray
    Write-Host '       Get-NetTCPConnection -LocalPort 8080 -State Listen | ForEach-Object { Stop-Process -Id $_.OwningProcess -Force }' -ForegroundColor Gray
    Write-Host ""
    exit 1
}

$answer = Read-Host "确认继续请输入 YES 并回车"
if ($answer -cne 'YES') {
    Write-Host ""
    Write-Host "已取消，未做任何修改。" -ForegroundColor Yellow
    exit 0
}

if (Test-Path $dataDir) {
    try {
        Remove-Item -Recurse -Force $dataDir -ErrorAction Stop
        Write-Host ""
        Write-Host "  √ 已删除 data 目录。" -ForegroundColor Green
    } catch {
        Write-Host ""
        Write-Host ("[错误] 删除失败：" + $_.Exception.Message) -ForegroundColor Red
        Write-Host "       请确认没有其他程序（数据库客户端、编辑器）占用该目录后重试。" -ForegroundColor Gray
        exit 1
    }
} else {
    Write-Host ""
    Write-Host "  √ data 目录不存在，无需清理。" -ForegroundColor Green
}

Write-Host "    下次启动时将重新初始化演示数据（4 个账号 / 6 个招标项目 / 5 条投标）。" -ForegroundColor Gray
Write-Host ""
exit 0
