# =============================================================================
#  招标采购平台 - 启动脚本（Windows）
#
#  由 start.bat 调用。中文输出放在 .ps1 中并保存为「UTF-8 带 BOM」，
#  因为 cmd.exe 用 ANSI 代码页解析 .bat，在 .bat 里写中文会导致乱码
#  甚至 CRLF 被吞、if/exit 控制流错乱。
#
#  用法：
#      scripts\start.bat                 使用默认端口 8080
#      scripts\start.bat -Port 9090      指定端口
#
#  注意：本脚本刻意使用 $ErrorActionPreference = 'Continue'。
#        PowerShell 5.1 在 'Stop' 模式下会把原生命令（java / mvn）写到 stderr
#        的正常输出当成终止性错误抛出，导致脚本在 java -version 处直接中断。
#        因此这里统一改用显式检查 $LASTEXITCODE。
# =============================================================================

#Requires -Version 5.1
param(
    [int]$Port = 8080
)

$ErrorActionPreference = 'Continue'
try { [Console]::OutputEncoding = [System.Text.Encoding]::UTF8 } catch { }
try { chcp.com 65001 | Out-Null } catch { }

function Write-Banner {
    Write-Host ""
    Write-Host "============================================" -ForegroundColor Cyan
    Write-Host "   招标采购平台 - 启动脚本" -ForegroundColor Cyan
    Write-Host "============================================" -ForegroundColor Cyan
    Write-Host ""
}

function Write-Step([string]$Text) { Write-Host ("[步骤] " + $Text) -ForegroundColor Yellow }
function Write-Ok([string]$Text)   { Write-Host ("  √ " + $Text) -ForegroundColor Green }

function Fail([string]$Title, [string[]]$Hints) {
    # 提示块一次性整体输出：分多次 Write-Host 在输出被重定向（管道 / 日志采集）时
    # 换行可能丢失，导致多行提示被并成一行。
    $nl = [Environment]::NewLine
    $block = (($Hints | ForEach-Object { "       " + $_ }) -join $nl)
    Write-Host ""
    Write-Host ("[错误] " + $Title) -ForegroundColor Red
    Write-Host $block -ForegroundColor Gray
    Write-Host ""
    exit 1
}

Write-Banner

# ---------------------------------------------------------------- 1. 项目根目录
$ProjectRoot = Split-Path -Parent $PSScriptRoot
Set-Location $ProjectRoot
Write-Ok ("项目目录：" + $ProjectRoot)

# ---------------------------------------------------------------- 2. 检查 JDK
Write-Step "检查 Java 运行环境 ..."
if (-not (Get-Command java -ErrorAction SilentlyContinue)) {
    Fail "未检测到 java 命令。" @(
        "请安装 JDK 17 或更高版本（推荐 Eclipse Temurin / Oracle JDK）。",
        "安装后需将 %JAVA_HOME%\bin 加入系统 PATH，然后【重新打开】命令行窗口。",
        "验证方式：执行 java -version"
    )
}

# 用 cmd /c 包一层，避免 PowerShell 把 java 写到 stderr 的版本信息当成错误
$versionLine = (cmd /c "java -version 2>&1" | Select-Object -First 1)
Write-Ok ("Java 版本：" + ([string]$versionLine).Trim())

$major = 0
$m = [regex]::Match([string]$versionLine, '"(\d+)')
if ($m.Success) { $major = [int]$m.Groups[1].Value }
if ($major -gt 0 -and $major -lt 17) {
    Fail ("Java 版本过低：当前 " + $major + "，本项目要求 17 及以上。") @(
        "请升级 JDK 后重试。",
        "注意：修改 PATH 后需要重新打开命令行窗口才会生效。"
    )
}

# ---------------------------------------------------------------- 3. 构建产物
$jar = Join-Path $ProjectRoot "target\tender-site.jar"
if (-not (Test-Path $jar)) {
    Write-Step "未发现构建产物，正在编译打包（首次执行需下载依赖，请耐心等待）..."
    & (Join-Path $ProjectRoot "mvnw.cmd") -B -DskipTests package
    if ($LASTEXITCODE -ne 0 -or -not (Test-Path $jar)) {
        Fail "项目构建失败。" @(
            "请向上翻看构建日志中的 [ERROR] 行定位原因。",
            "常见原因：无法访问 Maven 中央仓库（内网需配置 ~/.m2/settings.xml 镜像）。",
            "参考：README.md 第 10 节 FAQ 7.6"
        )
    }
    Write-Ok "构建完成：target\tender-site.jar"
} else {
    Write-Ok "已存在构建产物：target\tender-site.jar"
    Write-Host "       如需重新编译，请先删除 target 目录后重试。" -ForegroundColor Gray
}

# ---------------------------------------------------------------- 4. 端口检查
Write-Step ("检查端口 " + $Port + " 是否可用 ...")
$occupiedPid = $null
try {
    $conn = Get-NetTCPConnection -LocalPort $Port -State Listen -ErrorAction SilentlyContinue |
            Select-Object -First 1
    if ($conn) { $occupiedPid = $conn.OwningProcess }
} catch { }

if (-not $occupiedPid) {
    # 老系统没有 Get-NetTCPConnection，回退到 netstat 解析
    $line = netstat -ano | Select-String (":" + $Port + "\s+.*LISTENING") | Select-Object -First 1
    if ($line) {
        $parts = ($line.ToString().Trim() -split '\s+')
        $occupiedPid = $parts[$parts.Length - 1]
    }
}

if ($occupiedPid) {
    $procName = "未知进程"
    $procPath = ""
    try {
        $p = Get-Process -Id $occupiedPid -ErrorAction Stop
        $procName = $p.ProcessName
        $procPath = [string]$p.Path
    } catch { }

    # 判断占用者是不是本平台自己
    $isOurs = $false
    try {
        $resp = Invoke-WebRequest -Uri ("http://127.0.0.1:" + $Port + "/") -UseBasicParsing -TimeoutSec 5
        if ($resp.StatusCode -eq 200 -and $resp.Content -match '公共资源招标采购平台') { $isOurs = $true }
    } catch { }

    if ($isOurs) {
        # 注意：数组字面量里不要用 + 拼接。PowerShell 中逗号优先级高于 +，
        # @("a" + $x, "b") 会被解析成 "a" + ($x, "b")，整个数组被塌缩成一个
        # 用空格连接的字符串（多行提示会并成一行）。统一改用字符串插值。
        Fail "端口 $Port 已被【本平台】占用，服务其实已经在运行了。" @(
            "直接打开浏览器访问：http://localhost:$Port",
            "",
            "如果你想重启服务，请先停止它：",
            "    Stop-Process -Id $occupiedPid -Force",
            "",
            "如果你想同时跑第二个实例，请换端口：",
            '    scripts\start.bat -Port 9090'
        )
    }

    Fail "端口 $Port 已被其他程序占用（PID $occupiedPid，$procName）。" @(
        "占用进程路径：$procPath",
        "",
        "处置方式一：结束该进程后重试",
        "    Stop-Process -Id $occupiedPid -Force",
        "",
        "处置方式二：换个端口启动本平台",
        '    scripts\start.bat -Port 9090',
        "",
        "处置方式三：先确认占用者身份，避免误杀其他程序",
        "    Get-Process -Id $occupiedPid | Select-Object Id,ProcessName,Path"
    )
}
Write-Ok ("端口 " + $Port + " 空闲")

# ---------------------------------------------------------------- 5. 启动服务
Write-Step "正在启动服务 ..."
Write-Host ""
Write-Host ("    访问地址：http://localhost:" + $Port) -ForegroundColor Green
Write-Host  "    管理员  ：admin / admin123"           -ForegroundColor Gray
Write-Host  "    供应商  ：huayu / bidder123"          -ForegroundColor Gray
Write-Host  "    停止服务：按 Ctrl+C"                  -ForegroundColor Gray
Write-Host ""

& java -jar $jar ("--server.port=" + $Port)
$exitCode = $LASTEXITCODE

Write-Host ""
if ($exitCode -ne 0) {
    Write-Host ("[提示] 服务异常退出，退出码 " + $exitCode + "。") -ForegroundColor Yellow
    Write-Host  "       请向上查看日志中的 [ERROR] 行；常见故障参见 SOP.md 的 SOP-15 故障处理手册。" -ForegroundColor Gray
} else {
    Write-Host "[提示] 服务已正常停止。" -ForegroundColor Yellow
}
exit $exitCode
