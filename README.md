# 招标采购平台（Tender Site）

基于 **Spring Boot 3.5** 的电子招投标门户网站，覆盖「发布招标公告 → 供应商在线投标 → 截止开标 → 评标定标 → 中标公示」的完整业务闭环。

配套文档：

- **[项目说明与面试手册.md](项目说明与面试手册.md)** —— 项目总纲：功能简介、技术栈详解、环境配置、完整 SOP、测试验证、面试知识点与真实排错案例
- **[SOP.md](SOP.md)** —— 分角色的标准操作规程、备份恢复、故障处理

---

## 一、功能清单

| 模块 | 功能 |
| --- | --- |
| 公开门户 | 首页统计与最新公告、招标公告列表（关键词/类别/地区/状态筛选 + 分页）、公告详情、招标文件下载、中标公示 |
| 账号体系 | 供应商自助注册、登录/退出、个人资料维护、修改密码（BCrypt 加密） |
| 供应商投标 | 在线填报报价与工期、上传投标文件、我的投标列表、截止前撤回并重新投标、查看中标结果 |
| 管理后台 | 数据概览、招标项目增删改查、发布公告、截止投标、进入评标、评标打分与备注、定标并生成中标公示、取消项目、供应商账号启用/停用/重置密码 |
| 业务规则 | 一供应商一项目仅一条有效投标、截止时间后禁止投标与撤回、已定标项目禁止修改、有投标记录的项目禁止删除、截止时间到点自动关闭投标入口 |
| 安全 | 角色鉴权（ADMIN / BIDDER）、CSRF 防护、投标文件仅本人与管理员可下载、统一异常处理、文件类型与大小校验 |

## 二、技术栈

| 组件 | 版本 | 说明 |
| --- | --- | --- |
| Spring Boot | 3.5.16 | 基础框架 |
| Spring Framework | 6.2.19 | 由 Boot 管理 |
| Spring Security | 6.5.11 | 认证、授权、CSRF |
| Spring Data JPA / Hibernate | 6.6.53 | 持久化 |
| Thymeleaf | 3.1.5 | 服务端模板，纯手写 CSS，**无 CDN 依赖**，可完全离线运行 |
| H2 | 2.3.232 | 默认数据库（文件模式，免安装） |
| MySQL Connector/J | Boot 管理版本 | 生产数据库（可选） |
| Java | **17+**（编译目标 17） | 已在 JDK 26 上验证运行 |

> 页面不引用任何外部 CDN，内网/离线环境可直接使用。

## 三、环境要求

- **JDK 17 或更高版本**（必须）
- 无需预装 Maven —— 项目自带 Maven Wrapper（`mvnw` / `mvnw.cmd`），首次执行会自动下载 Maven 3.9.16
- 首次构建需要能访问 Maven 中央仓库；若为内网环境，请提前配置镜像（见 FAQ 7.6）

## 四、目录结构

```
tender-site/
├── mvnw / mvnw.cmd                  # Maven Wrapper（无需预装 Maven）
├── pom.xml
├── README.md                        # 本文档
├── SOP.md                           # 标准操作规程
├── scripts/
│   ├── start.bat / start.ps1        # 一键启动（含 JDK/端口自检，Windows）
│   ├── start.sh                     # 一键启动（Linux / macOS）
│   ├── reset-data.bat / .ps1        # 清空数据库与上传文件
│   └── smoke-test.ps1               # 端到端冒烟测试（79 条用例）
├── src/main/java/com/example/tender/
│   ├── TenderApplication.java        # 启动类
│   ├── config/                       # 配置与演示数据初始化
│   ├── domain/                       # 实体与枚举（User / Tender / Bid）
│   ├── repository/                   # Spring Data JPA 仓储
│   ├── service/                      # 业务服务（招标、投标、用户、文件存储）
│   ├── security/                     # 安全配置、当前用户解析器
│   └── web/                          # 控制器（前台 / 供应商 / 后台）
├── src/main/resources/
│   ├── application.yml               # 主配置（默认 H2）
│   ├── application-mysql.yml         # 生产 MySQL 配置
│   ├── static/css/style.css          # 样式
│   └── templates/                    # Thymeleaf 页面
├── src/test/java/                    # 单元 / 集成测试（24 条用例）
└── data/                             # 运行期生成：数据库文件、上传文件（可随时删除重置）
```

## 五、快速开始（推荐路径）

### 第 1 步：确认 JDK

```powershell
java -version          # 需 17 或更高
```

### 第 2 步：启动应用

**Windows（推荐，一键启动）**

```powershell
scripts\start.bat
```

双击 `scripts\start.bat` 也可以。脚本会依次自动完成：检查 JDK 版本 → 缺少构建产物则自动编译 → **检查端口是否被占用** → 启动服务；退出前会暂停窗口，不会"一闪而过"。

```powershell
scripts\start.bat -Port 9090     # 换端口启动（8080 被占用时）
```

**Windows / Linux / macOS（手动方式）**

```bash
# 方式 A：开发模式直接运行
mvnw.cmd spring-boot:run          # Windows
./mvnw spring-boot:run            # Linux / macOS

# 方式 B：打包后运行（生产推荐）
mvnw.cmd -B -DskipTests package   # 生成 target/tender-site.jar
java -jar target/tender-site.jar
```

### 第 3 步：访问系统

浏览器打开 <http://localhost:8080>

| 入口 | 地址 |
| --- | --- |
| 前台首页 | <http://localhost:8080/> |
| 招标公告 | <http://localhost:8080/tenders> |
| 中标公示 | <http://localhost:8080/awards> |
| 登录 | <http://localhost:8080/login> |
| 供应商注册 | <http://localhost:8080/register> |
| 管理后台 | <http://localhost:8080/admin> |
| H2 数据库控制台 | <http://localhost:8080/h2-console> |

### 第 4 步：使用演示账号

首次启动会自动写入演示数据（4 个用户、6 个招标项目、5 条投标记录）。

| 角色 | 账号 | 密码 | 说明 |
| --- | --- | --- | --- |
| 管理员 | `admin` | `admin123` | 登录后自动进入管理后台 |
| 供应商 | `huayu` | `bidder123` | 华宇建设集团有限公司 |
| 供应商 | `zhongke` | `bidder123` | 中科智能系统有限公司 |
| 供应商 | `hengxin` | `bidder123` | 恒信机电设备有限公司 |

> ⚠️ **生产环境务必**：① 修改所有默认密码；② 在 `application.yml` 中设置 `app.seed-enabled: false` 关闭演示数据。

## 六、启动参数与配置

### 6.1 常用命令行参数

```bash
# 换端口
java -jar target/tender-site.jar --server.port=9090

# 使用 MySQL（见 6.2）
java -jar target/tender-site.jar --spring.profiles.active=mysql

# 关闭演示数据初始化（生产必须）
java -jar target/tender-site.jar --app.seed-enabled=false

# 关闭「投标截止自动关闭」定时任务
java -jar target/tender-site.jar --app.deadline-scan-enabled=false

# 指定上传目录（生产建议使用绝对路径或独立数据盘）
java -jar target/tender-site.jar --app.upload-dir=/data/tender/uploads
```

### 6.2 切换到 MySQL 生产库

**① 建库建账号（在 MySQL 中执行）**

```sql
CREATE DATABASE tenderdb DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci;
CREATE USER 'tender'@'%' IDENTIFIED BY 'tender123456';
GRANT ALL PRIVILEGES ON tenderdb.* TO 'tender'@'%';
FLUSH PRIVILEGES;
```

**② 启动时激活 mysql profile**（连接信息也可用环境变量覆盖）

```bash
java -jar target/tender-site.jar --spring.profiles.active=mysql \
  --DB_HOST=127.0.0.1 --DB_PORT=3306 --DB_NAME=tenderdb \
  --DB_USER=tender --DB_PASSWORD=tender123456
```

表结构由 JPA 自动创建（`ddl-auto=update`）。首次切换后请**务必**设置 `app.seed-enabled=false`，避免写入演示数据。

### 6.3 关键配置项（`src/main/resources/application.yml`）

| 配置项 | 默认值 | 说明 |
| --- | --- | --- |
| `server.port` | `8080` | 服务端口 |
| `spring.datasource.url` | H2 文件库 `./data/db/tenderdb` | 数据库连接 |
| `spring.servlet.multipart.max-file-size` | `20MB` | 单文件上传上限 |
| `app.upload-dir` | `./data/uploads` | 上传文件存储根目录 |
| `app.allowed-extensions` | pdf/doc/docx/xls/xlsx/ppt/pptx/zip/rar/7z/jpg/jpeg/png | 允许上传的扩展名 |
| `app.seed-enabled` | `true` | 是否写入演示数据（生产设 `false`） |
| `app.deadline-scan-enabled` | `true` | 是否启用截止时间扫描任务 |
| `app.deadline-scan-interval-ms` | `60000` | 扫描间隔（毫秒） |

## 七、测试

### 7.1 单元 / 集成测试（24 条，不依赖外部服务）

```bash
mvnw.cmd -B test        # Windows
./mvnw -B test          # Linux / macOS
```

覆盖内容：

| 测试类 | 用例数 | 覆盖点 |
| --- | --- | --- |
| `BidRepositoryTest` | 6 | 按供应商查询投标、越权查询、唯一约束、最低有效报价 |
| `TenderWorkflowTest` | 7 | 发布→投标→撤回→截止→评标→定标全流程、业务规则边界 |
| `SecurityAccessTest` | 11 | 页面渲染、匿名/越权访问、CSRF、表单校验、批量赋值防护 |

测试使用独立的内存数据库与独立上传目录（`src/test/resources/application-test.yml`），**不会**影响 `data/` 下的运行数据。

### 7.2 端到端冒烟测试（应用需已启动）

```powershell
powershell -ExecutionPolicy Bypass -File scripts\smoke-test.ps1
# 指定地址：powershell -ExecutionPolicy Bypass -File scripts\smoke-test.ps1 -BaseUrl http://localhost:8080
```

共 **79 条用例**，覆盖公开页面、鉴权与越权、CSRF、注册登录、投标/上传/撤回/重新投标、管理员发布/评标/定标、账号管理、运行期产物落盘。全部通过时输出「全部用例通过」。

> 该脚本为真实 HTTP 调用，会**写入测试数据**（新建项目、注册测试账号、产生投标记录）。需要干净环境时先停止服务并执行 `scripts\reset-data.bat`。

## 八、打包与部署

```bash
mvnw.cmd -B clean package            # 含测试，产物：target/tender-site.jar（可执行 fat jar）
mvnw.cmd -B -DskipTests package      # 跳过测试
java -jar target/tender-site.jar     # 运行
```

**Linux 生产部署（systemd 示例）**

```ini
# /etc/systemd/system/tender-site.service
[Unit]
Description=Tender Site
After=network.target mysql.service

[Service]
User=tender
WorkingDirectory=/opt/tender-site
ExecStart=/usr/bin/java -Xms512m -Xmx1024m -jar /opt/tender-site/tender-site.jar \
  --spring.profiles.active=mysql --app.seed-enabled=false
Restart=on-failure
RestartSec=10

[Install]
WantedBy=multi-user.target
```

```bash
sudo systemctl daemon-reload && sudo systemctl enable --now tender-site
sudo systemctl status tender-site
sudo journalctl -u tender-site -f      # 查看日志
```

**Nginx 反向代理（可选，用于 80/443 端口与 HTTPS）**

```nginx
server {
    listen 80;
    server_name tender.example.com;
    client_max_body_size 25m;          # 必须 ≥ 上传上限
    location / {
        proxy_pass http://127.0.0.1:8080;
        proxy_set_header Host $host;
        proxy_set_header X-Real-IP $remote_addr;
        proxy_set_header X-Forwarded-For $proxy_add_x_forwarded_for;
        proxy_set_header X-Forwarded-Proto $scheme;
    }
}
```

## 九、数据与备份

| 内容 | 位置 | 说明 |
| --- | --- | --- |
| 数据库（H2） | `data/db/tenderdb.mv.db` | 停服后直接复制该文件即为完整备份 |
| 数据库（MySQL） | MySQL 实例 | 使用 `mysqldump` 备份 |
| 上传文件 | `data/uploads/**` | 招标文件在 `tender/年/月/`，投标文件在 `bid/年/月/` |

**H2 环境完整备份**：停止服务 → 打包 `data/` 目录 → 恢复时解压回原位并重启。

**MySQL 环境备份**：

```bash
mysqldump -utender -p tenderdb > tenderdb_$(date +%F).sql
tar czf uploads_$(date +%F).tar.gz data/uploads
```

## 十、常见问题（FAQ）

**7.1 启动报端口被占用 `Port 8080 was already in use`**
换端口启动：`java -jar target/tender-site.jar --server.port=9090`；或结束占用进程：
`netstat -ano | findstr :8080` 找到 PID 后 `taskkill /PID <PID> /F`。

**7.2 想让系统恢复初始演示数据**
停止服务 → 运行 `scripts\reset-data.bat`（或手动删除 `data` 目录）→ 重新启动。

**7.3 上传文件失败，提示「不支持的文件类型」或「文件超过大小上限」**
修改 `application.yml` 中的 `app.allowed-extensions` 与 `spring.servlet.multipart.max-file-size`；若使用 Nginx，同步调整 `client_max_body_size`。

**7.4 登录后提示用户名或密码错误**
① 确认账号是否被管理员停用（后台 → 供应商账号管理）；② 检查是否区分大小写；③ 管理员可在后台「重置」按钮重置密码。

**7.5 投标按钮不可点击 / 提示不在投标期内**
说明项目状态不是「招标中」或已过投标截止时间。管理员可在后台确认状态，必要时修改截止时间后重新发布。

**7.6 内网无法下载 Maven 依赖**
在 `~/.m2/settings.xml` 配置公司镜像（如 Nexus）：

```xml
<mirror>
  <id>nexus</id>
  <mirrorOf>central</mirrorOf>
  <url>http://nexus.your-company.com/repository/maven-public/</url>
</mirror>
```

**7.7 中文乱码**
应用已统一使用 UTF-8（`server.servlet.encoding.force=true`）。若数据库为 MySQL，请确保库/表字符集为 `utf8mb4`。

**7.8 双击 `scripts\start.bat` 后窗口一闪而过（闪退）**
先打开一个命令行窗口手动执行，就能看到完整报错：

```powershell
cd tender-site\scripts
start.bat
```

按输出对照下表处理：

| 报错 | 原因 | 处置 |
| --- | --- | --- |
| `端口 8080 已被【本平台】占用，服务其实已经在运行了` | 上一次启动的服务没关 | 直接访问 <http://localhost:8080>；要重启就先 `Stop-Process -Id <PID> -Force` |
| `端口 8080 已被其他程序占用（PID …）` | 端口被别的软件占用 | `scripts\start.bat -Port 9090` 换端口，或结束该进程 |
| `未检测到 java 命令` | 未装 JDK 或 PATH 未生效 | 安装 JDK 17+，把 `%JAVA_HOME%\bin` 加入 PATH，**重新打开**命令行窗口 |
| `Java 版本过低` | JDK 版本 < 17 | 升级 JDK |
| `项目构建失败` | 依赖下载失败（内网） | 配置 Maven 镜像，见 7.6 |

> 脚本本身已内置端口预检查，并且在结束前会 `pause` 暂停窗口，正常情况下不会再"闪退"。

**7.9 修改启动脚本时为什么 `.bat` 里没有中文？**
Windows 的 `cmd.exe` 用 **ANSI 代码页**解析 `.bat` 文件，而本项目的脚本是 UTF-8 编码，在 `.bat` 里直接写中文会乱码，**严重时还会吞掉 CRLF 导致两行合并、`if`/`exit` 控制流失效**。因此约定：

- `scripts\*.bat` —— **只允许 ASCII 字符**，仅作为启动器；
- `scripts\*.ps1` —— 存放中文提示与全部逻辑，必须保存为 **UTF-8 带 BOM**（PowerShell 5.1 依赖 BOM 识别 UTF-8）；
- `scripts\start.sh` —— UTF-8 且**不带 BOM**（BOM 会破坏 shebang）。

用编辑器改动这些文件后，请确认编码未被改回"UTF-8 无 BOM"或"ANSI"。

## 十一、安全设计说明

1. **密码**：BCrypt 加盐哈希存储，数据库中不保存明文。
2. **CSRF**：默认开启，所有 POST 表单由 Thymeleaf 自动注入 `_csrf` 令牌（`/h2-console` 例外，仅为开发调试）。
3. **越权防护**：投标文件下载同时校验「本人」或「管理员」身份；撤回/查看投标时以 `(投标ID, 当前用户ID)` 双条件查询。
4. **禁止批量赋值**：登录用户实体通过自定义注解 `@CurrentUser` 注入，**不**使用 `@ModelAttribute` 接收实体。
   > 原因：Spring MVC 的 `ExtendedServletRequestDataBinder` 会把 URL 路径变量也绑定到 `@ModelAttribute` 对象上。
   > 若直接暴露实体，`POST /me/bids/6/withdraw` 会把 `currentUser.id` 覆盖为 `6`，攻击者还可通过表单参数篡改
   > `role`、`enabled`、`password` 等字段。该问题已在 `SecurityAccessTest` 中固化为回归用例。
5. **文件上传**：白名单扩展名校验 + 大小限制 + UUID 重命名存储 + 路径穿越校验（`..`、越出根目录一律拒绝）。
6. **登录成功后的跳转**：优先回到登录前被拦截的页面（SavedRequest），否则管理员进后台、供应商进首页。
7. **生产加固建议**：启用 HTTPS、关闭 `/h2-console`、修改全部默认密码、设置 `app.seed-enabled=false`、限制管理后台来源 IP。

## 十二、状态流转说明

```
                发布公告                    截止投标                 进入评标              定标
  草稿 DRAFT ───────────▶ 招标中 PUBLISHED ──────────▶ 已截止 BIDDING_CLOSED ──────▶ 评标中 EVALUATING ──────▶ 已定标 AWARDED
    │                          │   ▲                        │                             │                     │
    │                          │   └── 到点自动关闭 ─────────┘                             │                     │
    └──────────────────────────┴──────────── 取消项目 CANCELLED ◀─────────────────────────┘                     │
                                                                                                           中标公示生成
```

- 「招标中」且未过截止时间，供应商才可投标/撤回；
- 到期未手动截止的项目，由定时任务（默认 60 秒扫描一次）自动置为「已截止」；
- 定标后自动生成中标公示，其余有效投标置为「未中标」；
- 取消项目后，该项目所有有效投标一并作废。
