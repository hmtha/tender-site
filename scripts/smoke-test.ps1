# =============================================================================
#  招标采购平台 - 端到端冒烟测试脚本
#
#  兼容 Windows PowerShell 5.1（无需 PowerShell 7 / 无需安装任何模块）
#
#  用法（需先启动应用）：
#      powershell -ExecutionPolicy Bypass -File scripts\smoke-test.ps1
#      powershell -ExecutionPolicy Bypass -File scripts\smoke-test.ps1 -BaseUrl http://localhost:8080
#
#  覆盖范围：公开页面、鉴权与越权、CSRF、供应商注册/登录/投标/上传/撤回、
#            管理员发布/评标/定标、文件下载权限、错误页、数据落盘
# =============================================================================

param(
    [string]$BaseUrl = "http://localhost:8080"
)

$ErrorActionPreference = "Stop"
$script:Pass = 0
$script:Fail = 0
$script:Skip = 0
$script:Failures = @()

# ------------------------------------------------------------------ 断言工具

function Check {
    param([string]$Name, [bool]$Condition, [string]$Detail = "")
    if ($Condition) {
        $script:Pass++
        Write-Host ("  [PASS] " + $Name) -ForegroundColor Green
    } else {
        $script:Fail++
        $script:Failures += $Name
        $msg = "  [FAIL] " + $Name
        if ($Detail) { $msg += "  -> " + $Detail }
        Write-Host $msg -ForegroundColor Red
    }
}

function Skip([string]$Name) {
    $script:Skip++
    Write-Host ("  [SKIP] " + $Name) -ForegroundColor Yellow
}

function Section([string]$Title) {
    Write-Host ""
    Write-Host ("== " + $Title + " " + ("=" * [Math]::Max(0, 62 - $Title.Length))) -ForegroundColor Cyan
}

# ------------------------------------------------------------------ HTTP 工具

function To-FormBytes {
    param([hashtable]$Fields)
    $pairs = @()
    foreach ($k in $Fields.Keys) {
        $pairs += ([System.Uri]::EscapeDataString([string]$k) + "=" +
                   [System.Uri]::EscapeDataString([string]$Fields[$k]))
    }
    $bytes = [System.Text.Encoding]::UTF8.GetBytes(($pairs -join "&"))
    # 必须用 -NoEnumerate：否则 byte[] 会被 PowerShell 展开成 Object[]，导致请求体损坏
    Write-Output -NoEnumerate $bytes
}

function Write-Utf8 {
    param([System.IO.MemoryStream]$Ms, [string]$Text)
    $bytes = [System.Text.Encoding]::UTF8.GetBytes($Text)
    $Ms.Write($bytes, 0, $bytes.Length)
}

function Build-Multipart {
    param([hashtable]$Fields, [string]$FilePath, [string]$FileField, [string]$FileName)
    $boundary = [System.Guid]::NewGuid().ToString("N")
    $ms = New-Object System.IO.MemoryStream
    foreach ($k in $Fields.Keys) {
        Write-Utf8 $ms ("--" + $boundary + "`r`n")
        Write-Utf8 $ms ("Content-Disposition: form-data; name=`"" + $k + "`"`r`n`r`n")
        Write-Utf8 $ms ([string]$Fields[$k])
        Write-Utf8 $ms "`r`n"
    }
    if ($FilePath) {
        Write-Utf8 $ms ("--" + $boundary + "`r`n")
        Write-Utf8 $ms ("Content-Disposition: form-data; name=`"" + $FileField + "`"; filename=`"" + $FileName + "`"`r`n")
        Write-Utf8 $ms "Content-Type: application/octet-stream`r`n`r`n"
        $fb = [System.IO.File]::ReadAllBytes($FilePath)
        $ms.Write($fb, 0, $fb.Length)
        Write-Utf8 $ms "`r`n"
    }
    Write-Utf8 $ms ("--" + $boundary + "--`r`n")
    return @{ Bytes = $ms.ToArray(); ContentType = "multipart/form-data; boundary=" + $boundary }
}

function Req {
    param(
        [string]$Path,
        [string]$Method = "GET",
        $Session = $null,
        $Body = $null,
        [string]$ContentType = $null
    )
    $url = $BaseUrl + $Path
    $params = @{ Uri = $url; Method = $Method; UseBasicParsing = $true; TimeoutSec = 60 }
    if ($Session) { $params["WebSession"] = $Session }
    if ($Body -ne $null) { $params["Body"] = $Body }
    if ($ContentType) { $params["ContentType"] = $ContentType }

    try {
        $r = Invoke-WebRequest @params
        $finalUri = ""
        try { $finalUri = $r.BaseResponse.ResponseUri.AbsolutePath } catch { }
        return [pscustomobject]@{
            StatusCode = [int]$r.StatusCode
            Content    = [string]$r.Content
            Headers    = $r.Headers
            FinalUri   = $finalUri
        }
    } catch {
        $resp = $_.Exception.Response
        if ($resp -eq $null) {
            return [pscustomobject]@{ StatusCode = 0; Content = $_.Exception.Message; Headers = @{}; FinalUri = "" }
        }
        $code = 0
        try { $code = [int]$resp.StatusCode } catch { }
        $content = ""
        try {
            $stream = $resp.GetResponseStream()
            $reader = New-Object System.IO.StreamReader($stream, [System.Text.Encoding]::UTF8)
            $content = $reader.ReadToEnd()
            $reader.Close()
        } catch { }
        $finalUri = ""
        try { $finalUri = $resp.ResponseUri.AbsolutePath } catch { }
        return [pscustomobject]@{ StatusCode = $code; Content = $content; Headers = @{}; FinalUri = $finalUri }
    }
}

function Get-Csrf([string]$Html) {
    $m = [regex]::Match($Html, 'name="_csrf"\s+value="([^"]+)"')
    if (-not $m.Success) { $m = [regex]::Match($Html, 'value="([^"]+)"\s+name="_csrf"') }
    if ($m.Success) { return $m.Groups[1].Value }
    return ""
}

function New-Session { return New-Object Microsoft.PowerShell.Commands.WebRequestSession }

function Login {
    param([string]$Username, [string]$Password)
    $s = New-Session
    $page = Req -Path "/login" -Session $s
    $token = Get-Csrf $page.Content
    if (-not $token) { throw "登录页未找到 CSRF token，请确认应用已启动：$BaseUrl" }
    $body = To-FormBytes @{ username = $Username; password = $Password; _csrf = $token }
    $resp = Req -Path "/login" -Method "POST" -Session $s -Body $body `
        -ContentType "application/x-www-form-urlencoded"
    return @{ Session = $s; Response = $resp; Token = $token }
}

function Get-Page { param($Session, [string]$Path) return Req -Path $Path -Session $Session }

function Post-Form {
    param($Session, [string]$Path, [hashtable]$Fields)
    $page = Req -Path $Path -Session $Session
    $token = Get-Csrf $page.Content
    $body = @{}
    foreach ($k in $Fields.Keys) { $body[$k] = $Fields[$k] }
    $body["_csrf"] = $token
    return Req -Path $Path -Method "POST" -Session $Session -Body (To-FormBytes $body) `
        -ContentType "application/x-www-form-urlencoded"
}

# 预检：应用是否已启动
Write-Host ""
Write-Host "招标采购平台 端到端冒烟测试" -ForegroundColor White
Write-Host ("目标地址：" + $BaseUrl)
$health = Req -Path "/"
if ($health.StatusCode -ne 200) {
    Write-Host ("无法访问 " + $BaseUrl + "（状态码 " + $health.StatusCode + "），请先启动应用。") -ForegroundColor Red
    exit 2
}

# =============================================================================
Section "1. 公开页面可访问性"
# =============================================================================

foreach ($path in @("/", "/tenders", "/awards", "/login", "/register", "/css/style.css")) {
    $r = Req -Path $path
    Check ("GET " + $path + " 返回 200") ($r.StatusCode -eq 200) ("实际 " + $r.StatusCode)
}

$homePage = Req -Path "/"
Check "首页包含站点名称" ($homePage.Content -match "公共资源招标采购平台")
Check "首页展示统计数据" ($homePage.Content -match "累计发布项目")

$list = Req -Path "/tenders"
Check "公告列表显示种子数据" ($list.Content -match "ZB-")
Check "公告列表不显示草稿项目" ($list.Content -notmatch "档案数字化加工服务采购项目")

$kw = [System.Uri]::EscapeDataString("机房")
$search = Req -Path ("/tenders?keyword=" + $kw)
Check "关键词搜索命中目标项目" ($search.Content -match "机房改造工程")

$kw2 = [System.Uri]::EscapeDataString("不存在的项目XYZ")
$noHit = Req -Path ("/tenders?keyword=" + $kw2)
Check "搜索无结果时给出提示" ($noHit.Content -match "没有找到符合条件的招标公告")

$detail = Req -Path "/tenders/1"
Check "公告详情页可访问" ($detail.StatusCode -eq 200 -and $detail.Content -match "项目基本信息")
Check "公告详情页显示招标人" ($detail.Content -match "市政务服务管理局")

$awards = Req -Path "/awards"
Check "中标公示页显示已定标项目" ($awards.Content -match "市政道路照明节能改造工程")
Check "中标公示页显示中标金额" ($awards.Content -match "3,380,000.00")

# =============================================================================
Section "2. 匿名访问控制与安全防护"
# =============================================================================

foreach ($path in @("/admin", "/admin/tenders", "/admin/users", "/me/bids", "/me/profile", "/bid/new/1")) {
    $r = Req -Path $path
    Check ("匿名访问 " + $path + " 被重定向到登录页") ($r.FinalUri -eq "/login") ("最终地址 " + $r.FinalUri)
}

# 匿名会话下缺少 CSRF token：Spring Security 会要求先登录/拒绝，且请求不得生效
$csrfUser = "csrfprobe" + (Get-Random -Minimum 1000 -Maximum 9999)
$csrfMissing = Req -Path "/register" -Method "POST" -Body (To-FormBytes @{
        username = $csrfUser; password = "probe123456"; confirmPassword = "probe123456"
        realName = "x"; companyName = "y"
    }) -ContentType "application/x-www-form-urlencoded"
Check "缺少 CSRF token 的注册请求未生效" ($csrfMissing.Content -notmatch "注册成功")
$csrfProbe = Login -Username $csrfUser -Password "probe123456"
Check "缺少 CSRF token 时未创建账号" ($csrfProbe.Response.Content -match "账号或密码错误")

$notFound = Req -Path "/css/no-such-file.css"
Check "未知静态资源返回 404" ($notFound.StatusCode -eq 404) ("实际 " + $notFound.StatusCode)

$wrongLogin = Login -Username "admin" -Password "wrong-password"
Check "错误密码登录失败并提示" ($wrongLogin.Response.Content -match "账号或密码错误")

$bidderOnAdmin = Login -Username "huayu" -Password "bidder123"
$forbidden = Get-Page $bidderOnAdmin.Session "/admin"
Check "供应商访问后台返回 403" (($forbidden.StatusCode -eq 403) -or ($forbidden.Content -match "无权访问")) `
    ("实际 " + $forbidden.StatusCode)

# =============================================================================
Section "3. 供应商注册"
# =============================================================================

$newUser = "testfirm" + (Get-Random -Minimum 1000 -Maximum 9999)
$regSession = New-Session
$regPage = Req -Path "/register" -Session $regSession
$regToken = Get-Csrf $regPage.Content
Check "注册页包含 CSRF token" ($regToken -ne "")

$badReg = Req -Path "/register" -Method "POST" -Session $regSession -ContentType "application/x-www-form-urlencoded" `
    -Body (To-FormBytes @{
        username = $newUser; password = "abc123"; confirmPassword = "different"
        realName = "测试"; companyName = "测试公司"; _csrf = $regToken
    })
Check "两次密码不一致被校验拦截" ($badReg.Content -match "两次输入的密码不一致")

$badReg2 = Req -Path "/register" -Method "POST" -Session $regSession -ContentType "application/x-www-form-urlencoded" `
    -Body (To-FormBytes @{
        username = "admin"; password = "abc123456"; confirmPassword = "abc123456"
        realName = "测试"; companyName = "测试公司"; _csrf = $regToken
    })
Check "重复账号注册被拒绝" ($badReg2.Content -match "已被注册")

$goodReg = Req -Path "/register" -Method "POST" -Session $regSession -ContentType "application/x-www-form-urlencoded" `
    -Body (To-FormBytes @{
        username = $newUser; password = "test123456"; confirmPassword = "test123456"
        realName = "测试联系人"; companyName = "自动化测试有限公司"
        email = "test@example.com"; phone = "13900000000"; _csrf = $regToken
    })
Check "注册成功后跳转到登录页" ($goodReg.FinalUri -eq "/login") ("最终地址 " + $goodReg.FinalUri)
Check "注册成功提示可见" ($goodReg.Content -match "注册成功")

$newLogin = Login -Username $newUser -Password "test123456"
Check "新注册账号可以登录" ($newLogin.Response.FinalUri -eq "/" -and $newLogin.Response.StatusCode -eq 200) `
    ("最终地址 " + $newLogin.Response.FinalUri)

# =============================================================================
Section "4. 供应商投标流程"
# =============================================================================

$bidder = Login -Username "huayu" -Password "bidder123"
Check "供应商登录成功" ($bidder.Response.StatusCode -eq 200)

$myBids = Get-Page $bidder.Session "/me/bids"
Check "我的投标页可访问" ($myBids.StatusCode -eq 200)

$profilePage = Get-Page $bidder.Session "/me/profile"
Check "个人中心可访问" ($profilePage.StatusCode -eq 200 -and $profilePage.Content -match "华宇建设集团有限公司")

$propToken = Get-Csrf $profilePage.Content
$profUpdate = Req -Path "/me/profile" -Method "POST" -Session $bidder.Session `
    -ContentType "application/x-www-form-urlencoded" -Body (To-FormBytes @{
        realName = "张伟"; companyName = "华宇建设集团有限公司"
        email = "zhangwei@huayu.example.com"; phone = "13800000001"; _csrf = $propToken
    })
Check "个人资料保存成功" ($profUpdate.Content -match "资料已更新")

$bidForm = Get-Page $bidder.Session "/bid/new/2"
Check "投标表单页可访问" ($bidForm.StatusCode -eq 200 -and $bidForm.Content -match "投标信息填报")
$bidToken = Get-Csrf $bidForm.Content

# 生成真实的投标文件用于上传
$tmpDir = Join-Path ([System.IO.Path]::GetTempPath()) ("tender-smoke-" + [guid]::NewGuid().ToString("N"))
New-Item -ItemType Directory -Path $tmpDir -Force | Out-Null
$tmpFile = Join-Path $tmpDir "bid-document.pdf"
[System.IO.File]::WriteAllText($tmpFile, "BID DOCUMENT SMOKE TEST", [System.Text.Encoding]::UTF8)

$mp = Build-Multipart -Fields @{
    amount = "5123456.78"; durationDays = "40"; contactPerson = "张伟"; contactPhone = "13800000001"
    techSpec = "采用一线品牌 86 英寸智慧黑板，提供三年原厂质保与上门服务。"; _csrf = $bidToken
} -FilePath $tmpFile -FileField "attachment" -FileName "bid-document.pdf"

$submit = Req -Path "/bid/2" -Method "POST" -Session $bidder.Session -Body $mp.Bytes -ContentType $mp.ContentType
Check "提交投标成功" ($submit.FinalUri -eq "/me/bids" -and $submit.Content -match "投标提交成功") `
    ("最终地址 " + $submit.FinalUri)

$myBids2 = Get-Page $bidder.Session "/me/bids"
Check "我的投标显示本次报价" ($myBids2.Content -match "5,123,456.78")

$duplicate = Req -Path "/bid/2" -Method "POST" -Session $bidder.Session -Body $mp.Bytes -ContentType $mp.ContentType
Check "重复投标被拒绝" ($duplicate.Content -match "不能重复提交")

$bidId = ""
$m = [regex]::Match($myBids2.Content, '/files/bid/(\d+)')
if ($m.Success) { $bidId = $m.Groups[1].Value }
Check "投标记录附带可下载文件" ($bidId -ne "")

if ($bidId) {
    $dl = Req -Path ("/files/bid/" + $bidId) -Session $bidder.Session
    $disposition = [string]$dl.Headers["Content-Disposition"]
    Check "投标人本人可下载投标文件" ($dl.StatusCode -eq 200 -and $disposition -match "attachment" -and $disposition -match "bid-document") `
        ("状态 " + $dl.StatusCode + " / " + $disposition)

    $other = Login -Username "zhongke" -Password "bidder123"
    $dlOther = Req -Path ("/files/bid/" + $bidId) -Session $other.Session
    Check "其他供应商不能下载他人投标文件" ($dlOther.Content -match "无权下载")

    $dlAnon = Req -Path ("/files/bid/" + $bidId)
    Check "未登录不能下载投标文件" ($dlAnon.FinalUri -eq "/login")
}

$badAmount = Req -Path "/bid/3" -Method "POST" -Session $bidder.Session -Body (To-FormBytes @{
        amount = "-100"; durationDays = "10"; contactPerson = "张伟"; _csrf = $bidToken
    }) -ContentType "application/x-www-form-urlencoded"
Check "非法报价被表单校验拦截" ($badAmount.Content -match "投标报价必须大于 0")

if ($bidId) {
    $withdraw = Req -Path ("/me/bids/" + $bidId + "/withdraw") -Method "POST" -Session $bidder.Session `
        -Body (To-FormBytes @{ _csrf = $bidToken }) -ContentType "application/x-www-form-urlencoded"
    $afterWithdraw = Get-Page $bidder.Session "/me/bids"
    Check "撤回投标成功" ($afterWithdraw.Content -match "已撤回")

    $reSubmit = Req -Path "/bid/2" -Method "POST" -Session $bidder.Session -Body $mp.Bytes -ContentType $mp.ContentType
    $afterReSubmit = Get-Page $bidder.Session "/me/bids"
    Check "撤回后可重新提交投标" ($afterReSubmit.Content -match "5,123,456.78")
}

Remove-Item -Recurse -Force $tmpDir -ErrorAction SilentlyContinue

# =============================================================================
Section "5. 管理员发布与评标定标"
# =============================================================================

$admin = Login -Username "admin" -Password "admin123"
Check "管理员登录后进入后台首页" ($admin.Response.FinalUri -eq "/admin") ("最终地址 " + $admin.Response.FinalUri)

$dash = Get-Page $admin.Session "/admin"
Check "后台首页包含数据概览" ($dash.StatusCode -eq 200 -and $dash.Content -match "数据概览")
Check "后台首页展示统计卡片" ($dash.Content -match "累计招标项目")

$adminList = Get-Page $admin.Session "/admin/tenders"
Check "后台项目列表可见草稿项目" ($adminList.Content -match "档案数字化加工服务采购项目")

$users = Get-Page $admin.Session "/admin/users"
Check "供应商管理页可访问" ($users.StatusCode -eq 200 -and $users.Content -match "自动化测试有限公司")

# --- 新建项目 ---
$newForm = Get-Page $admin.Session "/admin/tenders/new"
Check "新建项目表单可访问" ($newForm.StatusCode -eq 200)
$newToken = Get-Csrf $newForm.Content

$deadline = (Get-Date).AddDays(10).ToString("yyyy-MM-ddTHH:mm")
$openTime = (Get-Date).AddDays(10).AddHours(3).ToString("yyyy-MM-ddTHH:mm")

$create = Req -Path "/admin/tenders" -Method "POST" -Session $admin.Session `
    -ContentType "application/x-www-form-urlencoded" -Body (To-FormBytes @{
        title = "冒烟测试自动化项目"; category = "服务"; region = "测试地区"
        purchaser = "自动化测试招标人"; agency = "自动化测试代理机构"
        budget = "888000"; deposit = "10000"; bidDeadline = $deadline; openTime = $openTime
        summary = "由冒烟测试脚本创建的招标项目"; content = "本项目用于端到端自动化验证，覆盖发布与投标流程。"
        contactPerson = "测试员"; contactPhone = "010-00000000"; _csrf = $newToken
    })
Check "创建项目并保存为草稿" ($create.Content -match "已保存为草稿")

$newTenderId = ""
$m2 = [regex]::Match($create.Content, '/admin/tenders/(\d+)/publish')
if ($m2.Success) { $newTenderId = $m2.Groups[1].Value }
Check "创建后进入项目编辑页" ($newTenderId -ne "")

$editToken = Get-Csrf $create.Content
$publish = Req -Path ("/admin/tenders/" + $newTenderId + "/publish") -Method "POST" -Session $admin.Session `
    -Body (To-FormBytes @{ _csrf = $editToken }) -ContentType "application/x-www-form-urlencoded"
Check "发布公告成功" ($publish.Content -match "公告已发布")
Check "发布后状态为招标中" ($publish.Content -match "招标中")

$kw3 = [System.Uri]::EscapeDataString("冒烟测试")
$publicList = Req -Path ("/tenders?keyword=" + $kw3)
Check "已发布项目出现在前台公告列表" ($publicList.Content -match "冒烟测试自动化项目")

$invalid = Req -Path "/admin/tenders" -Method "POST" -Session $admin.Session `
    -ContentType "application/x-www-form-urlencoded" -Body (To-FormBytes @{
        title = ""; category = "服务"; purchaser = ""; bidDeadline = $deadline; _csrf = $newToken
    })
Check "必填项校验生效" (($invalid.Content -match "项目名称不能为空") -and ($invalid.Content -match "招标人不能为空"))

# 已登录会话缺少 CSRF token 时必须返回 403
$csrfAuthed = Req -Path "/admin/tenders" -Method "POST" -Session $admin.Session `
    -ContentType "application/x-www-form-urlencoded" -Body (To-FormBytes @{
        title = "csrf-should-fail"; category = "服务"; purchaser = "x"; bidDeadline = $deadline
    })
Check "已登录会话缺少 CSRF token 的 POST 返回 403" ($csrfAuthed.StatusCode -eq 403) ("实际 " + $csrfAuthed.StatusCode)

# --- 评标：项目 4 已截止，有 2 条投标 ---
$evaluate = Req -Path "/admin/tenders/4/evaluate" -Method "POST" -Session $admin.Session `
    -Body (To-FormBytes @{ _csrf = $editToken }) -ContentType "application/x-www-form-urlencoded"
Check "项目进入评标阶段" ($evaluate.Content -match "评标中")

$evalPage = Get-Page $admin.Session "/admin/tenders/4/bids"
Check "评标页列出全部投标供应商" (($evalPage.Content -match "华宇建设集团有限公司") -and `
        ($evalPage.Content -match "中科智能系统有限公司"))
Check "评标页显示最低有效报价" ($evalPage.Content -match "942,000.00")

$evalToken = Get-Csrf $evalPage.Content
$bidIds = @([regex]::Matches($evalPage.Content, '/admin/bids/(\d+)/remark') | ForEach-Object { $_.Groups[1].Value })
Check "评标页提供打分入口" ($bidIds.Count -ge 2) ("找到 " + $bidIds.Count + " 条")

$scored = Req -Path ("/admin/bids/" + $bidIds[0] + "/remark") -Method "POST" -Session $admin.Session `
    -ContentType "application/x-www-form-urlencoded" -Body (To-FormBytes @{
        tenderId = "4"; score = "96"; remark = "技术方案完整，报价合理"; _csrf = $evalToken
    })
Check "评标打分保存成功" ($scored.Content -match "评标信息已保存")

# --- 定标 ---
$awardPage = Get-Page $admin.Session "/admin/tenders/4/bids"
$awardToken = Get-Csrf $awardPage.Content
$award = Req -Path "/admin/tenders/4/award" -Method "POST" -Session $admin.Session `
    -ContentType "application/x-www-form-urlencoded" -Body (To-FormBytes @{
        bidId = $bidIds[0]; awardNotice = ""; _csrf = $awardToken
    })
Check "定标成功" ($award.Content -match "定标完成")

$awardedPage = Get-Page $admin.Session "/admin/tenders/4/bids"
Check "项目状态变为已定标" ($awardedPage.Content -match "已定标")
Check "自动生成中标公示正文" ($awardedPage.Content -match "中标金额")

$reAward = Req -Path "/admin/tenders/4/award" -Method "POST" -Session $admin.Session `
    -ContentType "application/x-www-form-urlencoded" -Body (To-FormBytes @{
        bidId = $bidIds[0]; awardNotice = ""; _csrf = $awardToken
    })
Check "重复定标被拒绝" ($reAward.Content -match "已完成定标")

$publicAwards = Req -Path "/awards"
Check "中标公示页同步展示新结果" ($publicAwards.Content -match "区人民医院医疗设备维保服务采购")

$detail4 = Req -Path "/tenders/4"
Check "公告详情页展示中标供应商" ($detail4.Content -match "本项目已完成定标")

# --- 已定标项目不可再修改 ---
$editAwarded = Req -Path "/admin/tenders/4" -Method "POST" -Session $admin.Session `
    -ContentType "application/x-www-form-urlencoded" -Body (To-FormBytes @{
        title = "试图修改已定标项目"; category = "服务"; purchaser = "测试"
        bidDeadline = $deadline; _csrf = $editToken
    })
Check "已定标项目禁止修改" ($editAwarded.Content -match "已定标项目不可再修改")

# =============================================================================
Section "6. 账号管理"
# =============================================================================

$userPage = Get-Page $admin.Session "/admin/users"
$userToken = Get-Csrf $userPage.Content

$selfDisable = Req -Path "/admin/users/1/toggle" -Method "POST" -Session $admin.Session `
    -ContentType "application/x-www-form-urlencoded" -Body (To-FormBytes @{
        enabled = "false"; _csrf = $userToken
    })
Check "管理员不能停用自己" ($selfDisable.Content -match "不能停用当前登录的账号")

# 停用 / 启用一个供应商账号（取 huayu）
$huayuId = ""
$m3 = [regex]::Match($userPage.Content, 'class="username"[^>]*>([^<]*)<')
$rows = [regex]::Matches($userPage.Content, '(?s)<tr>(?:(?!</tr>).)*?huayu(?:(?!</tr>).)*?</tr>')
if ($rows.Count -gt 0) {
    $idm = [regex]::Match($rows[0].Value, '/admin/users/(\d+)/toggle')
    if ($idm.Success) { $huayuId = $idm.Groups[1].Value }
}
if ($huayuId -eq "") {
    # 退化方案：从数据库页面上直接找非 admin 的行
    $allIds = @([regex]::Matches($userPage.Content, '/admin/users/(\d+)/toggle') | ForEach-Object { $_.Groups[1].Value })
    $candidates = $allIds | Where-Object { $_ -ne "1" } | Select-Object -Unique
    if ($candidates.Count -gt 0) { $huayuId = $candidates[0] }
}

if ($huayuId -ne "") {
    $disable = Req -Path ("/admin/users/" + $huayuId + "/toggle") -Method "POST" -Session $admin.Session `
        -ContentType "application/x-www-form-urlencoded" -Body (To-FormBytes @{
            enabled = "false"; _csrf = $userToken
        })
    Check "停用供应商账号成功" ($disable.Content -match "账号已停用")

    $enabledAfter = Req -Path ("/admin/users/" + $huayuId + "/toggle") -Method "POST" -Session $admin.Session `
        -ContentType "application/x-www-form-urlencoded" -Body (To-FormBytes @{
            enabled = "true"; _csrf = $userToken
        })
    Check "启用供应商账号成功" ($enabledAfter.Content -match "账号已启用")
} else {
    Skip "停用/启用供应商账号（未定位到目标账号）"
}

# =============================================================================
Section "7. 运行期产物"
# =============================================================================

$root = Split-Path -Parent $PSScriptRoot
Check "H2 数据库文件已生成" (Test-Path (Join-Path $root "data/db/tenderdb.mv.db"))
Check "上传目录已生成" (Test-Path (Join-Path $root "data/uploads"))

$uploaded = @(Get-ChildItem -Path (Join-Path $root "data/uploads") -Recurse -File -ErrorAction SilentlyContinue)
Check "投标文件已落盘" ($uploaded.Count -ge 1) ("文件数 " + $uploaded.Count)

# =============================================================================
Section "测试结果"
# =============================================================================
$total = $script:Pass + $script:Fail
Write-Host ""
Write-Host ("  通过 " + $script:Pass + " / " + $total + "，跳过 " + $script:Skip) `
    -ForegroundColor $(if ($script:Fail -eq 0) { "Green" } else { "Yellow" })
if ($script:Fail -gt 0) {
    Write-Host ("  失败 " + $script:Fail + " 项：") -ForegroundColor Red
    $script:Failures | ForEach-Object { Write-Host ("    - " + $_) -ForegroundColor Red }
    exit 1
}
Write-Host "  全部用例通过" -ForegroundColor Green
exit 0
