# 教材管理云平台 —— 项目维护与部署手册

> **本手册面向**：接手本项目后期维护与部署的同学（学弟学妹）
> **项目名称**：郑州商学院教材管理平台
> **技术底座**：JeecgBoot 3.9.0（Spring Boot 3 + MyBatis-Plus + Vue3）
> **手册最后更新**：2026-10-07
> **维护者**：___________（接手后请在这里写上你的名字）

---

## 目录

- [0. 三分钟速览](#0-三分钟速览)
- [1. 项目是做什么的](#1-项目是做什么的)
- [2. 技术栈](#2-技术栈)
- [3. 三个运行环境](#3-三个运行环境)
- [4. 【请手工填写】密码与凭据占位区](#4-请手工填写密码与凭据占位区)
- [5. 整体架构](#5-整体架构)
- [6. 后端逻辑：位置与内容](#6-后端逻辑位置与内容)
- [7. 前端逻辑：位置与内容](#7-前端逻辑位置与内容)
- [8. 数据库](#8-数据库)
- [9. 本地开发环境搭建](#9-本地开发环境搭建)
- [10. 构建与部署](#10-构建与部署)
- [11. CAS 单点登录：怎么开、怎么关](#11-cas-单点登录怎么开怎么关)
- [12. 常见问题与踩坑记录](#12-常见问题与踩坑记录)
- [13. 已知待办与优化建议](#13-已知待办与优化建议)
- [附录 A：仓库内其他文档索引](#附录-a仓库内其他文档索引)

---

## 0. 三分钟速览

| 我想做… | 去哪里 |
|---|---|
| 改一个页面的显示/交互 | `jeecgboot-vue3/src/views/zbu/XxxList.vue`（见 [§7](#7-前端逻辑位置与内容)） |
| 改一个接口的业务逻辑 | `jeecg-boot/jeecg-module-generate/.../zbu/controller/`（见 [§6](#6-后端逻辑位置与内容)） |
| 本地跑起来 | 见 [§9](#9-本地开发环境搭建) |
| 打包上服务器 | 见 [§10](#10-构建与部署) |
| 切换 CAS 单点登录开关 | 见 [§11](#11-cas-单点登录怎么开怎么关) |
| 服务器起不来 / 页面 404 / 500 | 见 [§12](#12-常见问题与踩坑记录) |

**三条铁律**（务必先记住）：

1. **改数据库前必须备份**，尤其是生产库。任何时候都不要用本地库覆盖服务器库。
2. **密码只写在配置文件里，不要提交到 Git**。仓库里 `application-*.yml` 的密码字段在提交前要还原成占位值。
3. **改完前端 `.env.production` 必须重新 `pnpm build`**（CAS 开关例外，见 §11）。

---

## 1. 项目是做什么的

学校的教材征订与发放管理系统，覆盖完整业务链路：

```
学院 t_college
  └─ 专业 t_major
       ├─ 班级 t_class ── 辅导员 t_counselor ── 学生 t_student
       └─ 教材选用 t_textbook_selection（某个专业/班级用哪本教材）
                └─ 征订 t_subscription（每个学生订了哪些书）
                     └─ 领取 t_receive（学生实际领了哪些书）
                          └─ 个人账单 student_bill（每个学生每本书的金额/状态）
                               └─ 总账单 student_all_bill_summary（按学院/专业汇总，每天 0 点定时生成）
```

数据链路（谁生成谁）：

| 触发动作 | 产生的结果 |
|---|---|
| 新增「教材选用」 | 为该专业/班级下所有学生生成 `t_subscription` 记录 |
| 调用「个人账单-从征订同步」接口 | `t_subscription` → `student_bill` |
| 每天 00:00 定时任务（兜底，也可手动触发） | `student_bill` → `student_all_bill_summary` |
| 学生领取教材 | 更新 `t_receive`，并回写 `student_bill` 的领取状态与时间 |

> 定时任务位置：`StudentAllBillSummaryController.java:198` 的 `@Scheduled(cron = "0 0 0 * * ?")`。
> 注意它**不是** `sys_quartz_job` 里的 Quartz 任务（那里只有 JeecgBoot 自带的示例任务）。

**真实数据规模**（2026-09 生产库实测，改代码时请以这个量级思考性能）：

| 表 | 行数 | 说明 |
|---|---|---|
| `t_subscription` | 195,865 | 征订表，最大的业务表 |
| `t_receive` | 102,766 | 领取表，第二大 |
| `sys_user` | 30,440 | 用户表（学生/辅导员都有账号） |
| `t_student` | 30,277 | 学生 |
| `student_bill` | 7,174 | 个人账单 |
| `t_textbook_selection` | 4,397 | 教材选用 |
| `t_textbook` | 461 | 教材 |
| `t_class` / `t_major` / `t_college` | 711 / 252 / 12 | 班级 / 专业 / 学院 |
| `student_all_bill_summary` | 32 | 总账单 |
| `sys_log` | 3,450,185（约 1.4 GB） | 系统日志，占数据库体积绝大部分。**用系统里的「日志管理 → 清空日志」清理，不要手动 DELETE** |

---

## 2. 技术栈

| 层 | 组件 | 版本 / 说明 |
|---|---|---|
| 运行时 | **JDK** | **17**（必须，Spring Boot 3 不支持 8） |
| 构建 | Maven | 3.9.x |
| 后端框架 | JeecgBoot | 3.9.0 |
| 后端框架 | Spring Boot | 3.5.5 |
| ORM | MyBatis-Plus | 3.5.12 |
| 权限 | Apache Shiro + JWT | JeecgBoot 内置 |
| 数据库 | **MySQL** | **8.0.x**（本地实测 8.0.46），库名 `jeecg-boot`（带连字符，SQL 里要加反引号） |
| 缓存/会话 | **Redis** | 6.x，本地无密码，服务器有密码 |
| 前端框架 | Vue | 3.5.x |
| 前端构建 | **Vite** | 6.3.x |
| UI 库 | Ant Design Vue | 4.2.x |
| 语言 | TypeScript | 5.9.x |
| 包管理器 | **pnpm** | 推荐 11.x（`packageManager: pnpm@11.23.0`，`engines.node: ^18 \|\| >=20`） |
| 反向代理 | **Nginx** | 服务器端，同时承担静态资源缓存 |
| 部署形态 | jar + Nginx | 后端 `java -jar` 单进程，前端静态文件 |

---

## 3. 三个运行环境

|  | 本地开发 | 阿里云服务器 | 学校云服务器 |
|---|---|---|---|
| **用途** | 开发调试 | 部署测试 | **生产环境（真实师生在用）** |
| **操作系统** | Windows | Ubuntu 24.04 | Ubuntu 24.04 |
| **运维面板** | 无 | **宝塔面板** | **堡垒机** |
| **登录方式** | 项目原生账号密码登录 | 项目原生账号密码登录 | **CAS 单点登录**（`authserver.zbu.edu.cn`） |
| **访问地址** | `http://localhost:3100` | 服务器 IP（宝塔站点） | 学校统一域名 |
| **前端产物位置** | 不适用（Vite dev） | `/data/project/front/dist` | 以服务器实际为准 |
| **后端位置** | `java -jar` | `/www/wwwroot/backend/` | 以服务器实际为准 |
| **后端监听** | `localhost:8080` | `127.0.0.1:8080` | `127.0.0.1:8080` |
| **Spring Profile** | `dev` | `prod` | `prod` |
| **上传目录** | `/data/project/upload` | `/data/project/upload` | `/data/project/upload` |

**关于登录方式的切换**：

- 学校堡垒机（生产）：走 CAS 单点登录，用户由学校统一身份认证系统签发。
- 阿里云（测试）、本地：**关闭 CAS**，用项目自己的登录页（学生账号 = 学号，辅导员账号 = 辅导员编号，密码见 §4）。
- 两种方式在代码层通过一个开关切换，具体操作见 [§11](#11-cas-单点登录怎么开怎么关)。

> ⚠️ 阿里云和学校服务器上部署的是同一份代码，**只有配置不同**。不要为了让某一台能跑而改业务代码。

---

## 4. 【请手工填写】密码与凭据占位区

> 📌 **本节所有空白由交接人手写填写，填写完毕后本文件不要提交到公开仓库。**

### 4.1 凭据填写表

| # | 用途 | 值 |
|---|---|---|
| 1 | 学校服务器 MySQL `root` 密码 | `________________________________` |
| 2 | 学校服务器 Redis 密码 | `________________________________` |
| 3 | 阿里云服务器 MySQL `root` 密码 | `________________________________` |
| 4 | 阿里云服务器 Redis 密码 | `________________________________` |
| 5 | 宝塔面板登录地址 / 账号 / 密码 | `________________________________` |
| 6 | 堡垒机登录方式（跳板机 / VPN / 其他） | `________________________________` |
| 7 | 学校生产环境访问域名 | `________________________________` |
| 8 | 阿里云测试环境访问地址（IP 或域名） | `________________________________` |
| 9 | 默认管理员账号 | 用户名 `admin`，密码 `_____________` |
| 10 | 本地开发 MySQL `root` 密码 | `123456`（本地默认，一般不用改） |
| 11 | 本地开发 Redis 密码 | 无密码（空） |

### 4.2 这些密码分别要填到代码的哪个位置

密码**不在代码里硬编码**，全部在 yml 配置文件中。共 **3 个位置**需要填写，每个环境各填一份：

| 位置 | 配置文件 | 配置项（YAML 路径） | 说明 |
|---|---|---|---|
| ① MySQL | `jeecg-boot/jeecg-module-system/jeecg-system-start/src/main/resources/application-prod.yml` | `spring.datasource.dynamic.datasource.master.password` | 约第 154 行，默认值 `123456` |
| ② Redis | 同上 | `spring.data.redis.password` | 约第 168 行，默认值空 |
| ③ Redis（分布式锁） | 同上 | `jeecg.redisson.password` | 约第 307 行，默认值空 |

**阿里云环境和学校环境要各改一份**（两台服务器上的配置文件分别改各自的密码）。
本地开发环境对应的是 `application-dev.yml` 里的同样 3 个位置，本地用 `123456` / 空即可。

> ⚠️ **Redis 有两处配置**（②和③），很容易只改一处导致启动失败或分布式锁报错，务必都改。
> ⚠️ 生产环境 `application-prod.yml` 提交到 Git 前，请把这三个字段还原成占位值，避免密码泄漏。

---

## 5. 整体架构

### 5.1 请求链路

```
                    ┌──────────────────────── 浏览器 ────────────────────────┐
                    │  Vue3 SPA（dist 静态文件）                              │
                    └───────────────┬────────────────────────────────────────┘
                                    │
              ┌─────────────────────┴─────────────────────┐
              │                                           │
   ① 页面/JS/CSS 静态资源                        ② 接口请求 /jeecgboot/xxx
              │                                           │
              ▼                                           ▼
   ┌───────────────────────┐                   ┌───────────────────────────┐
   │ Nginx                 │                   │ Nginx 反向代理            │
   │ root: .../dist        │                   │ location /jeecgboot/      │
   │ try_files → index.html│                   │  → 127.0.0.1:8080/jeecg-boot/ │
   │ gzip_static / 静态缓存 │                   └───────────┬───────────────┘
   └───────────────────────┘                               │
                                                           ▼
                                        ┌──────────────────────────────────────┐
                                        │ Spring Boot（端口 8080）             │
                                        │ context-path = /jeecg-boot           │
                                        │  Shiro 鉴权 → Controller → Service    │
                                        └───────┬──────────────────┬───────────┘
                                                │                  │
                                                ▼                  ▼
                                         ┌───────────┐      ┌───────────┐
                                         │  MySQL    │      │  Redis    │
                                         │ jeecg-boot│      │ 会话/缓存/锁│
                                         └───────────┘      └───────────┘
```

**关键约定**（改动前必须知道）：

| 项 | 值 | 配置位置 |
|---|---|---|
| 后端端口 | `8080` | `application-prod.yml` → `server.port` |
| 后端上下文路径 | `/jeecg-boot` | `application-prod.yml` → `server.servlet.context-path` |
| 前端生产环境接口前缀 | `/jeecgboot` | `jeecgboot-vue3/.env.production` → `VITE_GLOB_API_URL` |
| 本地开发接口前缀 | `/jeecgboot` → 代理到 `http://localhost:8080/jeecg-boot` | `jeecgboot-vue3/.env.development` → `VITE_PROXY` |
| 文件上传根目录 | `/data/project/upload` | `application-*.yml` → `jeecg.path.upload` |
| 上传文件的访问地址 | `/jeecgboot/sys/common/static/**` | 由 `ImportErrorExportUtil` 等拼接 |

> 注意 `/jeecgboot`（前端接口前缀，Nginx 反代路径）和 `/jeecg-boot`（后端真实 context-path，带连字符）**不是同一个字符串**，写 Nginx 配置时容易搞错。

### 5.2 后端工程结构

```
jeecg-boot/                                  ← Maven 多模块父工程
├── pom.xml                                  ← 父 POM：JDK17、Spring Boot 3.5.5、profile 定义
├── jeecg-boot-base-core/                    ← 框架核心（工具类、WebMvc 配置、基础 Controller）★基本不动
├── jeecg-module-system/                     ← 系统模块（用户/角色/权限/字典/文件/CAS 登录）
│   ├── jeecg-system-api/                    ← API 定义
│   ├── jeecg-system-biz/                    ← 业务实现（CAS 实现在这里）★偶尔要改
│   └── jeecg-system-start/                  ← ★启动入口 + 全部配置文件
│       └── src/main/
│           ├── java/org/jeecg/JeecgSystemApplication.java   ← main 方法
│           └── resources/
│               ├── application.yml          ← 只负责选 profile
│               ├── application-dev.yml      ← 本地开发配置 ★密码在这里
│               └── application-prod.yml     ← 服务器配置 ★密码在这里
├── jeecg-boot-module/                       ← Demo + AI 模块（与本业务无关）
├── jeecg-module-generate/                   ← ★★★ 教材管理业务逻辑全在这里 ★★★
│   └── src/main/java/org/jeecg/modules/demo/zbu/
└── jeecg-server-cloud/                      ← 微服务版（本项目未使用，忽略）
```

**关于 Spring Profile**：`application.yml` 里写的是 `spring.profiles.active: '@profile.name@'`，这是 Maven 占位符，**打包时**由 Maven profile 替换（默认 `dev`）。所以：

- 打包时用 `mvn -DskipTests clean package` → jar 内是 `dev`
- 启动时**必须显式指定** `--spring.profiles.active=prod` 来加载服务器配置

### 5.3 前端工程结构

```
jeecgboot-vue3/
├── package.json                  ← 依赖与脚本（dev / build）
├── .env                          ← 通用环境变量（端口、标题、CAS 开关等）
├── .env.development              ← 本地开发：接口代理 VITE_PROXY
├── .env.production               ← ★生产构建：接口前缀、CAS 开关
├── vite.config.ts                ← Vite 配置（含 gzip 压缩、PWA）
├── build/                        ← 构建脚本（生成 _app.config.js 等）
├── dist/                         ← ★构建产物，上传到服务器 Nginx 站点目录
└── src/
    ├── main.ts                   ← 应用入口（含 CAS 登录调用）
    ├── api/                      ← 系统级接口（登录、用户、菜单等）
    ├── hooks/
    │   ├── system/useListPage.ts ← ★所有列表页的统一封装（分页/搜索/排序）
    │   └── web/useSso.ts         ← ★CAS 单点登录逻辑
    ├── router/                   ← 路由框架（路由由后端菜单动态生成）
    ├── store/                    ← Pinia 状态（用户、权限、菜单）
    ├── views/
    │   ├── sys/                  ← 系统页面（登录页在 views/sys/login/）
    │   └── zbu/                  ← ★★★ 教材管理业务页面全在这里 ★★★
    └── utils/                    ← 工具（HTTP 封装、env 读取等）
```

---

## 6. 后端逻辑：位置与内容

### 6.1 业务包总览

所有教材管理业务代码集中在**一个包**下：

```
jeecg-boot/jeecg-module-generate/src/main/java/org/jeecg/modules/demo/zbu/
├── controller/     11 个 Controller        ← 接口入口，业务逻辑主要写在这里
├── entity/         11 个实体类             ← 表字段映射（MyBatis-Plus）
├── service/            接口 + impl/ 实现类  ← 复杂业务/SQL 编排
├── mapper/             Mapper 接口
│   └── xml/            11 个 Mapper.xml     ← ★自定义 SQL 写在这里
├── vo/                 导入导出与查询 VO    ← 导出格式、导入错误处理
│   ├── ImportErrorExportUtil.java          ← 导入失败时生成错误 Excel
│   ├── StudentBillQuery.java / StudentBillRowVO.java
│   ├── TReceiveQuery.java / TReceiveRowVO.java
│   └── *Export.java                        ← 各业务导出用 VO
└── util/
    └── SemesterUtil.java                   ← 学期统一工具（"1"/"2" ↔ "第一学期"/"第二学期"）
```

### 6.2 11 个 Controller 对照表

| Controller | 接口前缀 | 业务表 | 说明 |
|---|---|---|---|
| `TCollegeController` | `/zbu/tCollege` | `t_college` | 学院 |
| `TMajorController` | `/zbu/tMajor` | `t_major` | 专业 |
| `TClassController` | `/zbu/tClass` | `t_class` | 班级 |
| `TCounselorController` | `/zbu/tCounselor` | `t_counselor` | 辅导员（新增时自动建 `sys_user` 账号并分配 `counselor` 角色） |
| `TStudentController` | `/zbu/tStudent` | `t_student` | 学生（新增/导入时自动建 `sys_user` 账号并分配 `student` 角色） |
| `TTextbookController` | `/zbu/tTextbook` | `t_textbook` | 教材 |
| `TTextbookSelectionController` | `/zbu/tTextbookSelection` | `t_textbook_selection` | 教材选用（新增会级联生成征订记录） |
| `TSubscriptionController` | `/zbu/tSubscription` | `t_subscription` | 征订（含学生端 `getMySubscription`） |
| `TReceiveController` | `/zbu/tReceive` | `t_receive` | 领取（含学生端 `getMyReceive`、批量领取 `batchUpdateReceiveStatus`） |
| `StudentBillController` | `/zbu/studentBill` | `student_bill` | 个人账单 + 账单汇总（`summary`/`exportSummary`）+ 从征订同步 |
| `StudentAllBillSummaryController` | `/zbu/studentAllBillSummary` | `student_all_bill_summary` | 总账单 + **每日 0 点定时汇总** |

**每个 Controller 的标准接口**（继承 `JeecgController`，所以大部分自动具备）：

| 接口 | 方法 | 权限注解示例（领取表） |
|---|---|---|
| `/list` | GET | 无（列表查询通常不设权限） |
| `/queryById` | GET | 无 |
| `/add` | POST | `@RequiresPermissions("zbu:t_receive:add")` |
| `/edit` | PUT | `@RequiresPermissions("zbu:t_receive:edit")` |
| `/delete` | DELETE | `@RequiresPermissions("zbu:t_receive:delete")` |
| `/deleteBatch` | DELETE | `@RequiresPermissions("zbu:t_receive:deleteBatch")` |
| `/exportXls` | GET | `@RequiresPermissions("zbu:t_receive:exportXls")` |
| `/importExcel` | POST | `@RequiresPermissions("zbu:t_receive:importExcel")` |

> 权限字符串的命名规则是 `zbu:<表名>:<操作>`，**表名是下划线形式**（`t_receive`、`student_bill`），
> 不是驼峰。写新的 `@RequiresPermissions` 时务必照抄已存在的字符串，并在 `sys_permission` 表里补对应按钮记录，否则按钮不显示。

### 6.3 Entity / Mapper / Service 的约定

- **Entity**（`entity/TXxx.java`）：`@TableName("t_xxx")` 映射表名；主键 `@TableId(type = IdType.ASSIGN_ID)` 使用雪花 ID；外键字段用 `@Excel(dictTable=..., dicCode=..., dicText=...)` 配置导出翻译，用 `@Dict(...)` 配置列表页字典翻译。
- **Mapper XML**（`mapper/xml/TXxxMapper.xml`）：所有自定义统计/关联查询写在这里。**必须使用 `#{}` 参数绑定**，禁止用 `${}` 拼接用户输入（会 SQL 注入）。
- **Service**（`service/ITXxxService.java` + `impl/`）：多表写入、事务、批量操作放在这里。
- **导出 VO**（`vo/*Export.java`）：`@Excel` 注解决定导出列。

### 6.4 三种角色的数据隔离

系统有三种业务角色（`sys_role.role_code`）：

| 角色码 | 名称 | 能看到的数据 | 典型菜单 |
|---|---|---|---|
| `admin` / `admin1` | 管理员 | 全部 | 全部 12 个菜单 |
| `counselor` | 辅导员 | **自己带的学生** | 班级表、学生表、征订表、领取表、账单汇总 |
| `student` | 学生 | **只有自己** | 个人账单、领取表、征订表 |

**隔离是在后端代码里做的**（不是靠前端隐藏），关键判断散落在各 Controller：

- 判断角色：读取当前登录用户的角色码。各 Controller 顶部以常量形式定义了角色码（如 `TReceiveController.java:97-98` 的 `COUNSELOR_ROLE_CODE = "counselor"`、`STUDENT_ROLE_CODE = "student"`），再用字符串比较判断。
- **辅导员**：通过视图 `v_student_with_counselor` 反查自己名下学生的 ID 列表，再 `in` 过滤。参考 `TStudentController.java:209`。
- **学生**：学生端接口（`getMyReceive`、`getMySubscription`、`getCurrentStudent`）内部根据当前登录人的 `sys_user.username`（= 学号）取到 `t_student`，再按学生过滤。参考 `TReceiveController.java:328` 的 `applyRoleFilter`。
- **管理员**：不加任何额外过滤条件。

> 新增涉及学生数据的接口时，**必须**同步加上对应的角色过滤，否则会出现越权（学生能看到别人的数据）。这是本项目最容易出安全问题的地方。

**账号与角色的联动**：

| 操作 | 自动行为 |
|---|---|
| 新增/导入学生 | 创建 `sys_user`（用户名 = 学号），默认密码 = **学号 + `Zbu1`**，并分配 `student` 角色 |
| 新增辅导员 | 创建 `sys_user`，分配 `counselor` 角色 |
| 删除辅导员 | 级联清理 `sys_user` / `sys_user_role` |

> 学生默认密码的生成规则在 `TStudentController.java:319` 附近（`plainPwd = studentNo + "Zbu1"`）。
> 密码哈希使用 JeecgBoot 的 `PasswordUtil`（`PBEWithMD5AndDES`）。**不要手工往 `sys_user` 表插密码**，一律通过接口创建，否则密码格式对不上无法登录。

### 6.5 关键工具类

| 类 | 位置 | 作用 |
|---|---|---|
| `SemesterUtil` | `zbu/util/SemesterUtil.java` | 学期字段统一：库里存字典码 `"1"`/`"2"`，页面与导出显示 `"第一学期"`/`"第二学期"`；导入时做归一化 |
| `ImportErrorExportUtil` | `zbu/vo/ImportErrorExportUtil.java` | 导入校验失败时，把错误行原因写成 Excel 放到 `${jeecg.path.upload}/import_error/日期/`，接口返回 `code=201` + `fileUrl`，前端自动弹窗并下载 |
| `ImportResultVO` | `zbu/vo/ImportResultVO.java` | 导入结果的返回结构 |

> ⚠️ **状态类字段是双格式的**：历史数据里既有字典码（`1`/`0`）又有中文（`已征订`/`未征订`、`已领取`/`未领取`）。
> 写过滤条件时必须兼容两种写法，例如 `batchUpdateReceiveStatus` 里用的是 `in("receive_status", Arrays.asList("0", "未领取"))`。

### 6.6 CAS 登录的后端实现

| 文件 | 作用 |
|---|---|
| `jeecg-module-system/jeecg-system-biz/.../modules/cas/controller/CasClientController.java` | CAS 回调接口 `GET /sys/cas/client/validateLogin?ticket=xxx&service=xxx`：拿 ticket 去 CAS 服务器校验 → 取回用户名 → 查 `sys_user` → 签发 JWT |
| `.../modules/cas/util/CasServiceUtil.java` | 调用 CAS 的 `p3/serviceValidate` 校验接口 |
| `application-prod.yml` → `cas.prefixUrl` | CAS 服务地址：`http://authserver.zbu.edu.cn/authserver` |

**登录成功的前提**：CAS 返回的用户名必须能在 `sys_user.username` 里找到（学生 = 学号，辅导员 = 辅导员编号）。
找不到会返回 `User not found: xxx`。新增师生时通过业务接口创建账号，会自动带上这个用户名。

---

## 7. 前端逻辑：位置与内容

### 7.1 业务页面目录（四件套约定）

所有教材管理页面在 `jeecgboot-vue3/src/views/zbu/`，**每个业务实体固定 4 类文件**：

```
jeecgboot-vue3/src/views/zbu/
├── TReceiveList.vue        ← ① 列表页（页面主体：查询表单 + 表格 + 按钮 + 弹窗调用）
├── TReceive.data.ts        ← ② 页面元数据（columns 表格列 / searchFormSchema 查询项 / formSchema 表单字段）
├── TReceive.api.ts         ← ③ 接口清单（枚举出所有后端 URL，并导出请求函数）
└── components/
    ├── TReceiveModal.vue   ← ④ 新增/编辑弹窗（挂载 Form）
    └── TReceiveForm.vue    ←    表单字段与校验规则
```

改一个页面的常见需求对应关系：

| 需求 | 改哪个文件 |
|---|---|
| 表格多显示一列 / 列可排序 | `Xxx.data.ts` → `columns` |
| 查询区多一个筛选条件 | `Xxx.data.ts` → `searchFormSchema`（同时确认后端接口支持该参数） |
| 表单多一个输入项 / 校验规则 | `Xxx.data.ts` → `formSchema` + `components/XxxForm.vue` |
| 新增按钮 / 批量操作 / 按钮显隐 | `XxxList.vue` |
| 新增或修改接口地址 | `Xxx.api.ts` |
| 导出/导入的 URL | `Xxx.api.ts` → `getExportUrl` / `getImportUrl` |

### 7.2 12 个页面全链路对照表 ★

这张表是「页面 ↔ 接口 ↔ 数据表」的索引，定位问题时从这行往里查最快。

| 菜单名 | 前端页面文件 | 前端路由 | 后端 Controller | 主表 |
|---|---|---|---|---|
| 学院表 | `TCollegeList.vue` | `/zbu/tCollegeList` | `TCollegeController` | `t_college` |
| 专业表 | `TMajorList.vue` | `/zbu/tMajorList` | `TMajorController` | `t_major` |
| 班级表 | `TClassList.vue` | `/zbu/tClassList` | `TClassController` | `t_class` |
| 辅导员表 | `TCounselorList.vue` | `/zbu/tCounselorList` | `TCounselorController` | `t_counselor` |
| 学生表 | `TStudentList.vue` | `/zbu/tStudentList` | `TStudentController` | `t_student` |
| 教材表 | `TTextbookList.vue` | `/zbu/tTextbookList` | `TTextbookController` | `t_textbook` |
| 教材选用表 | `TTextbookSelectionList.vue` | `/zbu/tTextbookSelectionList` | `TTextbookSelectionController` | `t_textbook_selection` |
| 征订表 | `TSubscriptionList.vue` | `/zbu/tSubscriptionList` | `TSubscriptionController` | `t_subscription` |
| 领取表 | `TReceiveList.vue` | `/zbu/tReceiveList` | `TReceiveController` | `t_receive` |
| 个人账单 | `StudentBillList.vue` | `/zbu/studentBillList` | `StudentBillController` | `student_bill` |
| 账单汇总 | `StudentBillSummary.vue` | `/zbu/studentBillSummary` | `StudentBillController`（`/summary`、`/exportSummary`） | `t_subscription` + `student_bill` |
| 总账单 | `StudentAllBillSummaryList.vue` | `/zbu/studentAllBillSummaryList` | `StudentAllBillSummaryController` | `student_all_bill_summary` |

> `StudentBillSummary.vue`（账单汇总）和 `StudentAllBillSummaryList.vue`（总账单）是**两个不同的页面**，名字很像，别改错。
> 路由 `/zbu/tReceiveList` 中的 `tReceiveList` 与组件路径 `zbu/TReceiveList` 也是两回事（见下节）。

### 7.3 菜单与路由是数据库驱动的 ★

**前端的业务路由不在代码里，而在数据库表 `sys_permission` 里**。启动流程：

```
浏览器 → main.ts
   → store/modules/permission.ts 调 /sys/permission/getUserPermissionByToken
        → 后端按「当前用户角色」查 sys_permission + sys_role_permission，返回菜单树
        → 前端用 router/helper/routeHelper.ts 把菜单树拼成动态路由
        → 侧边栏与页面同时生成
```

所以：

| 想改的东西 | 改哪里 |
|---|---|
| 菜单名称、排序、图标、显示/隐藏 | 数据库 `sys_permission`（**推荐用系统里的「菜单管理」界面改**） |
| 某个角色能不能看到某个菜单 | `sys_role_permission`（**推荐用「角色管理」界面配**） |
| 页面 URL（`/zbu/xxxList`） | `sys_permission.url` |
| 页面指向哪个 Vue 组件 | `sys_permission.component`（值是 `zbu/XxxList`，**不带 `.vue`**，对应 `src/views/` 下的相对路径） |
| 按钮级权限 | `sys_permission` 里 `menu_type=1` 的记录 + 前端 `v-permission` 指令 |

> ⚠️ 直接改数据库 `sys_permission` 要清 Redis 缓存（或重新登录）才会生效，因为菜单解析结果会被缓存。
> 系统内的「菜单管理」界面会自动刷新缓存，所以优先用它。

### 7.4 列表页的统一封装（`useListPage`）

所有列表页都用 `src/hooks/system/useListPage.ts` 封装，理解它就能理解所有页面：

```ts
useListPage({
  tableProps: {
    api: getMyReceive,          // 表格数据接口
    columns,                    // 来自 Xxx.data.ts
    searchInfo: {...},          // 查询表单默认值
    ...
  },
  exportConfig: {...},          // 导出配置
  importConfig: {...},          // 导入配置
})
```

**两个必须知道的坑**：

1. **全局默认排序是 `createTime`（降序）**。`useListPage.ts` 里对所有列表页硬编码了默认排序参数
   `{ column: 'createTime', order: 'desc' }`。也就是说，即使用户没点任何列排序，前端也会发 `column=createTime&order=desc` 给后端。
   → 后果：**任何列表页所在的表如果 `create_time` 字段没索引，默认查询都会全表扫描 + filesort**。
   本项目已经为 `t_receive`、`student_bill` 补了 `create_time` 索引（见 §8.4）。
   **新增列表页时，务必确认该表 `create_time` 有索引。**

2. **查询表单的默认值会一起发出去**。例如领取表的学年/学期查询项在 `TReceive.data.ts` 里有默认值（当前学年），
   意味着页面一打开就会带上 `subscriptionYear=2026-2027&subscriptionSemester=1` 这样的条件。
   → 后果：后端 SQL 的优化器会因这个条件选择不同的执行计划；**评估性能时不能只测「不带条件」的查询**。
   （这一点在 `t_receive` 优化中踩过坑，详见 §12。）

### 7.5 登录与单点登录（`useSso`）

前端入口 `main.ts` 在挂载路由前调用 `await useSso().ssoLogin()`，逻辑在 `src/hooks/web/useSso.ts`：

```
                ┌─ 已有 token？ ──→ 直接进系统
                │
ssoLogin() ─────┼─ URL 里有 ticket（CAS 回跳）？
                │      └─ 调 /sys/cas/client/validateLogin 换 token → 写入并跳首页
                │
                └─ 开关 VITE_GLOB_APP_OPEN_SSO == 'true'？
                       ├─ 是 → 整页跳转到 CAS 登录页（casBaseUrl + /login?service=当前站点根）
                       └─ 否 → 什么都不做，正常显示项目自身的登录页（views/sys/login/）
```

- 开关变量：`VITE_GLOB_APP_OPEN_SSO`
- CAS 地址变量：`VITE_GLOB_APP_CAS_BASE_URL`
- 退出登录时，若开关为 `true`，会跳到 CAS 的 `/logout`（`store/modules/user.ts:308`）。

**重要**：生产环境（`pnpm build` 之后）这两个变量**不是编译进 JS 的**，而是写在构建产物 `dist/_app.config.js` 里，由 `index.html` 在运行时加载。所以：

> ✅ 生产环境切换 CAS 开关 **不需要重新构建前端**，直接改服务器上的 `dist/_app.config.js` 即可（详见 §11）。

---

## 8. 数据库

### 8.1 基本情况

| 项 | 值 |
|---|---|
| 版本 | MySQL 8.0.x |
| 库名 | `jeecg-boot`（**带连字符，SQL 里必须写成 `` `jeecg-boot` ``**） |
| 字符集 | `utf8mb4` |
| 表数量 | 131 张（其中 11 张是本项目自建业务表，其余为 JeecgBoot 框架表） |
| 视图 | 7 个（见 §8.3） |
| 时区 | `Asia/Shanghai` |

### 8.2 11 张业务表与数据链路

| 表 | 说明 | 关键外键 |
|---|---|---|
| `t_college` | 学院 | — |
| `t_major` | 专业 | `college_id` → `t_college.id` |
| `t_class` | 班级 | `major_id` → `t_major.id`，`counselor_id` → `t_counselor.id` |
| `t_counselor` | 辅导员 | `college_id` → `t_college.id`，`user_id` → `sys_user.id` |
| `t_student` | 学生 | `major_id` / `class_id` → 对应表，`user_id` → `sys_user.id` |
| `t_textbook` | 教材 | — |
| `t_textbook_selection` | 教材选用 | `major_id` / `class_id` / `textbook_id` |
| `t_subscription` | 征订 | `student_id` → `t_student`，`textbook_id` → `t_textbook` |
| `t_receive` | 领取 | `receive_operator` → `t_student.id`，`subscription_id` → `t_subscription.id` |
| `student_bill` | 个人账单 | `student_id` 存的是**学号**（不是主键 ID，注意与其它表不同） |
| `student_all_bill_summary` | 总账单 | `college_id` / `major_id` |

> 详细到字段级别的表结构说明见 `opencode-memory/database.md`（前序维护者整理）。

**字段级注意事项**：

- 主键统一是雪花算法生成的 `varchar(36)` 字符串，**不是自增数字**。手工写 SQL 时不要假设它是数字。
- `student_bill.student_id` 存学号，`t_receive.receive_operator` 存学生主键 ID，两者语义不同。
- 学期/学年的值：学年形如 `2026-2027`，学期存 `"1"`/`"2"`（展示时才转成「第一学期」）。
- 状态类字段存在**双格式历史数据**（字典码 + 中文），过滤要兼容（见 §6.5）。

### 8.3 7 个视图

| 视图 | 用途 |
|---|---|
| `v_student_with_counselor` | 学生 ↔ 辅导员关联，**辅导员数据隔离靠它** |
| `v_class_with_counselor` | 班级 ↔ 辅导员关联 |
| `v_receive_with_details` | 领取记录 + 学生/教材/专业/班级信息 |
| `v_subscription_with_details` | 征订记录 + 相关明细 |
| `v_student_bill_with_isbn` | 个人账单 + ISBN |
| `v_student_bill_summary` | 账单汇总用 |
| `v_textbook_selection_with_isbn` | 教材选用 + ISBN |

> ⚠️ 视图部署时必须存在，否则辅导员登录后会查不到数据。**从旧的 `jeecg-boot.sql` 建库时，视图需要靠 `incremental_sync.sql` 补齐**（见 §8.5）。

### 8.4 索引现状（性能相关，改动前请先读）

下面这几张表是历史上出现过性能问题的地方，现有索引是**专门为前端实际查询模式**建的：

| 表 | 索引 | 为什么需要 |
|---|---|---|
| `t_receive` | `idx_receive_create_time` (`create_time`) | 前端列表默认按 `createTime` 降序排序（见 §7.4） |
| `t_receive` | `idx_receive_time` (`receive_time`) | 后端分页查询的**默认排序字段**（`TReceiveQuery` 里默认 `sortColumn = r.receive_time DESC`）；前端未指定排序时会走到这里 |
| `t_receive` | `idx_operator` (`receive_operator`) | 学生端 `getMyReceive` 按学生过滤 |
| `t_receive` | `idx_subscription` (`subscription_id`) | 关联征订表 JOIN |
| `t_subscription` | `idx_sub_year_semester` (`subscription_year`,`subscription_semester`) | 前端查询表单默认带学年+学期条件，**没有它优化器会全表扫描 19.6 万行再回连** |
| `t_subscription` | `personal_account` (`student_id`,`subscription_year`,`subscription_semester`) | 学生端查询 |
| `student_bill` | `idx_sb_create_time`、`idx_sb_student_year_sem`、`idx_sb_year_sem_time` | 账单页默认排序与筛选 |

**关于 ORDER BY 平局决胜列（tie-breaker）的坑**：

InnoDB 二级索引会隐式带上主键，所以 `idx_receive_create_time` 实际等价于 `(create_time, id)`。反向扫描它得到的是 `(create_time DESC, id DESC)`。
如果 SQL 写成 `ORDER BY create_time DESC, id ASC`，方向冲突会让优化器**放弃索引**，退化为全表扫描 + filesort（实测退化为扫描 101,253 行）。
因此项目里的分页 SQL 统一写成：

```sql
ORDER BY ${q.sortColumn} ${q.sortOrder}, r.id ${q.sortOrder}   -- 平局列方向与主排序列一致
```

新增/修改排序 SQL 时请沿用这个写法。`StudentBillMapper.xml` 与 `TReceiveMapper.xml` 都已按此修正。

**关于 COUNT 查询**：

MyBatis-Plus 对自定义 `IPage` 方法会自动生成 COUNT，且会把所有 JOIN 带上（实测 1.2 秒）。
项目里统一用 `page.setSearchCount(false)` 关掉自动 COUNT，再调用服务层显式的 `countXxx(q)`（COUNT 只 JOIN 必要的表）。
**新写分页查询时请照此模式**，否则会白白多花 1 秒以上。

### 8.5 数据库脚本清单

| 文件 | 用途 | 何时用 |
|---|---|---|
| `jeecg-boot.sql`（仓库根目录，4.6 MB） | **数据库初始化脚本**：131 张表 + 7 个视图 + JeecgBoot 框架数据（菜单/角色/字典/部门/在线表单/报表/示例）+ 管理员账号；11 张教材业务表仅结构 | **全新部署首选**：一条命令建库 |
| `sql/jeecg-boot_noLog_20261109_151835.sql`（82 MB） | 2026-11-09 现网数据导出：130 张表结构与数据，不含 `sys_log` | 可选：恢复现有业务数据 |
| `sql/sys_log_202609.sql`（612 MB） | `sys_log` 表结构 + 2026-09 日志数据（616 条 INSERT） | 需要日志数据时，在主库之后导入 |
| `sql/sys_log_schema.sql`（3.6 KB） | 仅 `sys_log` 表结构，无数据 | 只需要空日志表时 |
| `incremental_sync.sql`（仓库根目录） | 旧版初始化脚本的增量补充（补字段、视图、索引） | 新版 `jeecg-boot.sql` 已包含，**不再需要** |
| `数据库同步.sql`（仓库根目录） | 历史数据清洗：学期中文字段归一化为字典码、清脏数据、补字典项 | 仅当导入旧数据时需要 |
| `sql/fix_20261109_*.sql` | 2026-11 故障修复脚本（补征订、去重教材、去重征订） | 按需，执行前先跑只读预览脚本 |

**全新部署流程（推荐）**：

```bash
# 在仓库根目录执行；脚本自带 CREATE DATABASE / USE
mysql -uroot -p --default-character-set=utf8mb4 < jeecg-boot.sql
```

导入后得到：131 张表、7 个视图、JeecgBoot 框架数据（菜单/角色/字典/部门/在线表单/报表/示例）、管理员 `admin`；11 张教材业务表为空，可直接开始录入。

**恢复现有业务数据（可选）**：

```bash
# 1. 建库
mysql -uroot -p --default-character-set=utf8mb4 -e \
  "CREATE DATABASE \`jeecg-boot\` DEFAULT CHARACTER SET utf8mb4;"

# 2. 导入主库（130 张表，不含 sys_log）
mysql -uroot -p --default-character-set=utf8mb4 jeecg-boot \
  < sql/jeecg-boot_noLog_20261109_151835.sql

# 3. 二选一：补日志表
#    3A 只要空表
mysql -uroot -p --default-character-set=utf8mb4 jeecg-boot < sql/sys_log_schema.sql
#    3B 连同 2026-09 日志一起恢复
mysql -uroot -p --default-character-set=utf8mb4 jeecg-boot < sql/sys_log_202609.sql
```

> 大文件（82 MB / 612 MB）未纳入 Git，只保留在本地 `sql/` 目录，避免仓库膨胀；换机器时从服务器或备份盘另行拷贝。
> 11-09 的导出时间早于当日 16:11 的修复脚本，恢复后如需修复历史脏数据，按 `sql/00_README.sql` 的顺序执行 `fix_20261109_*`。

**导入大 SQL 备份的正确姿势**（命令行导入 1.4 GB 文件时）：

```bash
mysql -uroot -p --default-character-set=utf8mb4 \
      --init-command="SET SESSION sql_log_bin=0" \
      jeecg-boot < 备份文件.sql
```

- 必须加 `--default-character-set=utf8mb4`，否则中文会乱码。
- 加 `sql_log_bin=0` 可跳过 binlog 写入，导入快很多（本机 1.43 GB 实测约 390 秒）。
- 宝塔面板的「导入」功能有 50 MB 上限，大文件因此**只能走命令行**。

> ⚠️ 千万不要把本地数据库导出后覆盖到生产库——生产数据每天都在变，覆盖会造成真实数据丢失。

---

## 9. 本地开发环境搭建

### 9.1 需要安装的软件

| 软件 | 版本 | 备注 |
|---|---|---|
| JDK | 17 | 并配置 `JAVA_HOME` |
| Maven | 3.9.x | 配置本地仓库路径 |
| MySQL | 8.0.x | 建库 `jeecg-boot` |
| Redis | 任意 6.x+ | 本地可不设密码 |
| Node.js | ≥ 20（推荐 20/22/24） | — |
| pnpm | 11.x | `npm i -g pnpm` |
| IDE | IntelliJ IDEA + VS Code | 后端 / 前端 |

### 9.2 数据库准备

仓库根目录的 `jeecg-boot.sql` 是**数据库初始化脚本**：包含 131 张表结构、7 个业务视图、JeecgBoot 框架数据（菜单、角色、权限、字典、部门、在线表单、报表、示例）以及管理员账号 `admin`；11 张教材业务表只保留结构。

```bash
# 在仓库根目录执行；脚本自带 CREATE DATABASE / USE，无需提前建库
mysql -uroot -p123456 --default-character-set=utf8mb4 < jeecg-boot.sql
```

说明：

- 管理员账号为 `admin`，初始密码见交接材料，首次登录后立即修改；
- 新版初始化脚本已包含字段、视图与索引，**不需要再执行** `incremental_sync.sql`；
- `数据库同步.sql` 只用于清洗旧数据，新库不需要；
- 如需恢复现有业务数据，改用 `sql/jeecg-boot_noLog_20261109_151835.sql`（见 §8.5）；
- ⚠️ 脚本含 `DROP TABLE`，只用于**空库初始化**，已有数据的生产库请勿直接执行。

> ⚠️ **反引号的两种语境别搞混**：在 **SQL 语句里**库名必须写成 `` `jeecg-boot` ``；
> 在 **命令行参数里**直接写 `jeecg-boot`（Linux/macOS 的 shell 中反引号是「执行命令」的意思，加了会报错）。

### 9.3 启动后端

```bash
cd jeecg-boot

# 方式一：IDEA 里直接运行 jeecg-module-system/jeecg-system-start 下的
#          org.jeecg.JeecgSystemApplication（推荐，IDE 里可断点调试）

# 方式二：命令行打包后运行
mvn -DskipTests clean package
java -jar jeecg-module-system/jeecg-system-start/target/jeecg-system-start-3.9.0.jar \
     --spring.profiles.active=dev
```

启动成功标志：日志里出现 `Started JeecgSystemApplication in xx s`（本地约 40 秒）。
如果卡在 Druid/MySQL 或 Redis，基本就是 §4 里那 3 个密码位置没配对。

### 9.4 启动前端

```bash
cd jeecgboot-vue3
pnpm install          # 首次
pnpm dev              # 开发服务器，端口 3100
```

访问 `http://localhost:3100`，用系统的账号密码登录（本地默认关闭 CAS）。
前端 `/jeecgboot` 的请求会被 Vite 代理到 `http://localhost:8080/jeecg-boot`。

> 本地 `application-dev.yml` 里的 `jeecg.path.upload` 是 `/data/project/upload`（Linux 路径）。
> 在 Windows 上运行导入功能时，如果这个目录不存在会报错，可以临时改成 Windows 路径（如 `D:/upload`），**但改完不要提交**。

---

## 10. 构建与部署

### 10.1 构建命令

```bash
# ── 后端：产出可执行 jar ──
cd jeecg-boot
mvn -DskipTests clean package
# 产物：jeecg-module-system/jeecg-system-start/target/jeecg-system-start-3.9.0.jar （约 250 MB）

# ── 前端：产出 dist ──
cd jeecgboot-vue3
pnpm install            # 首次或依赖变更后
pnpm build              # 约 2~4 分钟
# 产物：jeecgboot-vue3/dist/ （约 33 MB）
```

**构建前检查清单**：

- [ ] `application-prod.yml` 里的 3 个密码位置已填好（MySQL / Redis / redisson）
- [ ] `.env.production` 的 `VITE_GLOB_API_URL=/jeecgboot` 正确
- [ ] `.env.production` 的 `VITE_GLOB_APP_OPEN_SSO` 与目标环境一致（学校=true，阿里云=false）
- [ ] 本地测试过一遍主要页面

### 10.2 阿里云服务器部署（宝塔面板）

**后端**：

```bash
# 1. 上传 jar 到服务器（建议放在 /www/wwwroot/backend/）
# 2. 停掉旧进程
ps -ef | grep jeecg-system-start | grep -v grep     # 找到 PID
kill <PID>

# 3. 启动（务必带 --spring.profiles.active=prod）
cd /www/wwwroot/backend
nohup java -jar jeecg-system-start-3.9.0.jar --spring.profiles.active=prod > nohup.out 2>&1 &

# 4. 验证
tail -50 nohup.out | grep "Started JeecgSystemApplication"
curl http://127.0.0.1:8080/jeecg-boot/sys/common/403   # 有 JSON 返回即正常
```

**前端**：

```bash
# 1. 备份旧的（用 cp 不用 mv：mv 会让站点在上传期间 404）
cp -r /data/project/front/dist /data/project/front/dist.bak-$(date +%Y%m%d)

# 2. 上传新的 dist 覆盖到 /data/project/front/dist
#    建议本地先打成 zip 再上传，服务器上 unzip 覆盖（比逐个文件传快得多）

# 3. 权限（宝塔的 nginx 以 www 用户运行，权限不对会 500）
chown -R www:www /data/project/front/dist
chmod -R 755 /data/project/front/dist

# 4. 重载 nginx
nginx -t && nginx -s reload
```

> 宝塔面板里操作站点根目录：网站 → 对应站点 → 设置 → 网站目录。

### 10.3 学校服务器部署（堡垒机 / 生产）

流程与阿里云完全一致（同样的 jar + dist），差异只有：

1. **访问路径 / 目录可能不同**（以服务器实际为准，建议参照阿里云的结构）；
2. **登录方式 = CAS**，所以构建前必须把 `.env.production` 的 `VITE_GLOB_APP_OPEN_SSO` 设为 `true`（详见 §11）；
3. **部署前先备份**：数据库 + 旧 jar + 旧 dist，并至少选择一个低峰时段（生产环境师生在用）。

**生产环境操作纪律**：

- 先备份，再动手；
- 改完立刻按 §10.5 自检；
- 出问题时优先回滚（把备份的 jar / dist 换回来重启），而不是在现场调试。

### 10.4 Nginx 参考配置（含缓存）

以下配置适用于「前端 dist + 后端 8080」的标准形态，可作为两套服务器的参考（路径按实际调整）：

```nginx
server {
    listen 80;
    server_name 你的域名;

    # ── 前端静态文件 ──
    root /data/project/front/dist;
    index index.html;

    # 前端是 history 模式路由，找不到文件一律回 index.html，否则刷新页面 404
    location / {
        try_files $uri $uri/ /index.html;
    }

    # ── 后端接口反代 ──
    # 浏览器请求 /jeecgboot/zbu/xxx  →  后端 /jeecg-boot/zbu/xxx
    location /jeecgboot/ {
        proxy_pass http://127.0.0.1:8080/jeecg-boot/;
        proxy_set_header Host              $host;
        proxy_set_header X-Real-IP         $remote_addr;
        proxy_set_header X-Forwarded-For   $proxy_add_x_forwarded_for;
        proxy_set_header X-Forwarded-Proto $scheme;
        proxy_connect_timeout 30s;
        proxy_read_timeout   300s;    # 导出大 Excel 比较慢，别设太短
        proxy_send_timeout   300s;
    }

    # ── 静态资源缓存（"服务器端配有 Nginx 缓存"就在这里） ──
    # 前端构建时已经生成了 .gz 预压缩文件，打开 gzip_static 直接发压缩包
    gzip_static on;

    # 带 hash 的静态资源可以长期缓存（文件名变了才会变）
    location ~* \.(js|css|png|jpg|jpeg|gif|ico|svg|woff2?|ttf|eot)$ {
        expires 30d;
        add_header Cache-Control "public, immutable";
        access_log off;
    }

    # ★ 这两个文件绝对不能缓存，否则发新版后用户还在用旧版本
    location = /index.html {
        add_header Cache-Control "no-cache, no-store, must-revalidate";
        expires -1;
    }
    location = /_app.config.js {
        add_header Cache-Control "no-cache, no-store, must-revalidate";
        expires -1;
    }
}
```

**为什么要有 `gzip_static on`**：前端构建配置 `VITE_BUILD_COMPRESS='gzip'` 且保留了原始文件，
`dist/` 里同时存在 `xxx.js` 和 `xxx.js.gz`。只写 `gzip on;` 是运行时压缩（浪费 CPU）；
`gzip_static on;` 才是直接发送预压缩文件。

**为什么 `index.html` 和 `_app.config.js` 不能缓存**：这两个文件决定了用户加载哪一批带 hash 的 JS。
如果它们被缓存，用户刷新后仍然加载旧 bundle，表现为「改了代码但页面上没变化」（这是最容易被误判成「没部署成功」的原因）。

### 10.5 部署后自检清单

- [ ] 后端日志出现 `Started JeecgSystemApplication`，无 Redis/MySQL 报错
- [ ] `curl http://127.0.0.1:8080/jeecg-boot/sys/common/403` 返回 JSON（后端活着）
- [ ] 浏览器打开首页，**强刷一次**（Ctrl+F5），确认加载的是新版本
- [ ] 能正常登录（阿里云用账号密码；学校走 CAS 跳转）
- [ ] 进入「领取表」页面：数据能出、能翻页、能排序（10 万行表，接口响应正常应在 1~2 秒内）
- [ ] 进入「征订表」「个人账单」页面各点一次翻页
- [ ] 导出 Excel 能正常下载
- [ ] 上传/导入一次 Excel，确认错误 Excel 能生成（验证 `/data/project/upload` 目录可写）

---

## 11. CAS 单点登录：怎么开、怎么关

### 11.1 结论先看：改哪两个地方

| 环境 | 前端 `VITE_GLOB_APP_OPEN_SSO` | 后端 `cas.prefixUrl` |
|---|---|---|
| 学校服务器（生产） | `true` | `http://authserver.zbu.edu.cn/authserver` |
| 阿里云服务器（测试） | `false` | 同上（后端配置留着不影响，因为开关在前端） |
| 本地开发 | `false` | 同上 |

> 后端**不需要**因为开关变化而重新打包：CAS 的入口是前端控制的，后端只是提供了一个 `/sys/cas/client/validateLogin` 回调接口，常驻即可。
> 只有 CAS 服务地址本身变了，才需要改后端 `cas.prefixUrl`。

### 11.2 生产环境切换（不用重新构建）

生产构建产物里的开关在 `dist/_app.config.js`（由 `index.html` 第一个 `<script>` 加载）：

```js
window.__PRODUCTION__教材管理平台__CONF__={
  ...
  "VITE_GLOB_APP_CAS_BASE_URL":"http://authserver.zbu.edu.cn/authserver",
  "VITE_GLOB_APP_OPEN_SSO":"true",     // ← 改这里：true = 启用 CAS，false = 用账号密码登录
  ...
};
```

**操作步骤**：

1. 服务器上编辑 `dist/_app.config.js`，改 `VITE_GLOB_APP_OPEN_SSO` 的值为 `"true"` 或 `"false"`；
2. 浏览器 **Ctrl+F5 强刷**（该文件被 nginx 配了不缓存，正常情况下普通刷新也生效）；
3. 确认行为：`true` 时打开站点会直接跳到学校统一认证页；`false` 时显示项目自己的登录页。

> 注意：`index.html` 里引用它时带了版本参数 `/_app.config.js?v=3.9.0-xxx`。
> 若强刷后仍未生效，把 `index.html` 里那个 `?v=` 后面的数字改一下（或等 nginx 缓存过期），即可绕过浏览器缓存。

### 11.3 源码环境切换（本地/重新构建时）

改 `jeecgboot-vue3/.env.production`（生产构建）或 `.env`（通用，本地开发也读它）：

```ini
# 单点登录服务端地址
VITE_GLOB_APP_CAS_BASE_URL=http://authserver.zbu.edu.cn/authserver

# 是否开启单点登录（学校环境 true / 其他环境 false）
VITE_GLOB_APP_OPEN_SSO = false
```

改完**必须重新 `pnpm build`** 才写进新的 `dist/`。

> 变量优先级：`.env.production`（构建模式）**高于** `.env`（通用）。
> 也就是说，`pnpm build` 时以 `.env.production` 为准。为避免混淆，建议两个文件保持一致。

### 11.4 完整登录流程

```
① 用户访问 http://站点/          浏览器没有 token
② main.ts → useSso().ssoLogin()  读到开关 = true
③ 整页跳转 http://authserver.zbu.edu.cn/authserver/login?service=<站点根地址>
④ 用户在统一认证页登录
⑤ CAS 回跳 <站点根地址>?ticket=ST-xxxx
⑥ 前端读到 URL 里的 ticket
   → GET /jeecgboot/sys/cas/client/validateLogin?ticket=ST-xxxx&service=<站点根地址>
⑦ 后端拿 ticket 向 CAS 的 /p3/serviceValidate 校验，取回用户名
   → 查 sys_user（用户名必须存在！）→ 签发 JWT 返回
⑧ 前端存入 token → 拉取用户信息与菜单 → 进入首页
```

**排障要点**：

| 现象 | 原因 |
|---|---|
| `User not found: 某用户名` | CAS 返回的用户名在 `sys_user.username` 里不存在 → 需要先通过「学生表/辅导员表」把账号建出来（用户名 = 学号/工号） |
| 一直循环跳转登录页 | `service` 参数（站点根地址）没在 CAS 服务端注册，或前后端协议/域名不一致 |
| CAS 页报 ticket 无效 | ticket 是一次性的且有效期很短，重复使用会失败，重新走一遍登录即可 |
| 关闭开关后仍跳 CAS | 浏览器缓存了 `_app.config.js` → 强刷或按 §11.2 第 3 步处理 |

---

## 12. 常见问题与踩坑记录

> 这一节记录的是**真实发生过**的问题，遇到类似现象先来这里找。

### 12.1 前端「页面很慢」，接口要好几秒

**已排查过两次，根因都在数据库索引，不在前端**。排查路径：

1. 打开浏览器 F12 → Network，找那个慢的接口，看 `column` / `order` / 查询参数到底是什么
   （**关键：要以浏览器实际发出的参数为准，不要凭猜测试 SQL**）；
2. 把参数拿去数据库里 `EXPLAIN ANALYZE` 跑一遍；
3. 看 `type` 是不是 `ALL`（全表扫描）、`rows` 是不是几十万。

**已经踩过的两个坑**：

- 前端所有列表默认按 `createTime` 排序（§7.4），但表上只建了 `receive_time` 的索引 → 白建了。
- 前端查询表单带了默认的学年/学期条件（匹配 99.9% 的行），导致优化器先全表扫 `t_subscription`（19.6 万行）再回连。

修完之后：领取表接口从 **9,666 ms → 1,195 ms**。

**新增列表页或新增排序字段时**，对照 §8.4 检查索引。

### 12.2 前端改了代码但页面没变化

按顺序排查：

1. **没有重新 `pnpm build`**（改了 `.env.production` 尤其如此）；
2. **`index.html` 被浏览器/nginx 缓存**（见 §10.4）；
3. **PWA Service Worker 缓存了旧资源**：F12 → Application → Service Workers → Unregister，然后强刷；
4. 上传 `dist` 时只传了部分文件（建议整目录覆盖，先删旧的）。

### 12.3 服务器上后端起不来

| 日志关键词 | 原因 | 处理 |
|---|---|---|
| `Access denied for user 'root'@...` | MySQL 密码不对 | 改 `application-prod.yml` 的 `master.password` |
| `Unable to connect to Redis` / `NOAUTH` | Redis 密码不对或 Redis 没启动 | 改 `spring.data.redis.password` 和 `jeecg.redisson.password`（**两处**），并确认 redis 服务在跑 |
| `Communications link failure` | MySQL 没启动 / 端口不通 | `systemctl status mysql` |
| 启动卡住无日志 | 通常是 Redis 连不上（重试等待） | 同上 |
| `Port 8080 was already in use` | 旧进程没杀干净 | `ps -ef \| grep java` 后 kill |

### 12.4 页面 404 / 500 / 白屏

| 现象 | 排查 |
|---|---|
| 首页 404 | Nginx 的 `root` 指向不对，或 `dist/index.html` 不存在 |
| 刷新子页面 404 | 缺 `try_files $uri $uri/ /index.html;` |
| 首页 500 | 多为**文件权限**问题：`chown -R www:www <dist目录>`、`chmod -R 755`；看 `/www/wwwlogs/<站点>.error.log` |
| 页面能开但接口 404 | 接口前缀写错（`/jeecgboot` vs `/jeecg-boot`），或 Nginx 的 `proxy_pass` 路径拼错 |
| 白屏且 console 报 JS 加载失败 | `dist` 没传全，或 `VITE_PUBLIC_PATH` 与站点子路径不匹配 |

### 12.5 其他已知坑

| 坑 | 说明与应对 |
|---|---|
| **行尾格式** | 仓库文件同时存在 CRLF / LF。用脚本批量改文件时注意，`git diff` 里出现整文件「修改」但内容没变，就是行尾差异（用 `git diff --ignore-all-space` 确认）。 |
| **`/data/project/upload` 在 Windows 上不存在** | 本地跑导入功能会失败，需临时改 `application-dev.yml` 的 `jeecg.path.upload`（改完别提交）。 |
| **状态字段双格式** | 见 §6.5，过滤条件必须同时兼容字典码与中文。 |
| **`sys_log` 极大** | 约 345 万行、1.4 GB，占整个数据库体积的绝大部分。不要对它 `SELECT *` 或统计全表，不要直接 `DELETE` 全表；用系统自带的日志清理功能。 |
| **`sys_permission` 改了不生效** | 菜单有 Redis 缓存，改完要清缓存或重新登录，优先用系统的「菜单管理」界面。 |
| **手工插 `sys_user` 后登录不了** | 密码加密方式必须与 `PasswordUtil` 一致，一律通过业务接口建账号。 |
| **导入错误 Excel 下载 404** | 文件生成在 `${jeecg.path.upload}/import_error/日期/`，通过 `/jeecgboot/sys/common/static/...` 访问；确认目录存在且可写。 |
| **`t_receive` 的 COUNT 偏慢** | 约 0.7 秒，是当前表结构下的下限；如需进一步优化，要把学年/学期冗余到领取表（见 §13）。 |
| **排序方向的两个细节** | ① 平局决胜列方向必须与主排序列一致（§8.4）；② 排序列支持白名单校验，只允许 `表别名.字段` 形式，不要在前端直接传任意列名。 |

---

## 13. 已知待办与优化建议

以下是当前已知但**尚未处理**的事项，按优先级排列：

| 优先级 | 事项 | 说明 |
|---|---|---|
| 高 | 验证生产环境部署结果 | 领取表优化（代码 + 索引 + 前端）已完成并验证，需确认生产环境已同步 |
| 中 | 领取表首次加载重复请求 | 首次进入领取表会触发两次相同的 `getMyReceive` 请求，疑似重复触发，需要排查前端调用链 |
| 中 | 领取表 COUNT 进一步优化 | 当前约 0.7 秒。方案是把 `subscription_year` / `subscription_semester` 冗余到 `t_receive`，需要数据迁移，收益是 COUNT 降到几十毫秒 |
| 中 | 征订表 SQL 注入风险 | `TSubscriptionController` 里用 `StringBuilder filterSql` 把用户输入直接拼进 SQL（3 处 `filterSql` 构造，26 次 `append`，其中 14 处是 `LIKE '%...%'` 模糊查询），存在注入风险。与已修复的领取表属同类问题，建议按领取表方案改造（改为 Mapper + `#{}` 绑定） |
| 低 | 征订表初始加载慢 | 缺少 `create_time` 索引（同类问题，前端默认按 createTime 排序） |
| 低 | 清理无效代码 | `src/views/zbu` 之外仍有少量代码生成器产生的残留目录（uniapp/、vue3/ 等），确认无引用后可删 |
| 低 | 密码脱敏 | 提交 `application-*.yml` 前把密码字段还原成占位值；另外用 `git log -p -- '*application-*.yml'` 检查历史提交里是否残留过服务器密码，若有应更换服务器密码 |

---

## 附录 A：仓库内其他文档索引

仓库里除了本手册，还有若干历史文档，**可信度不同**，按下面的顺序采信：

| 文档 | 位置 | 可信度 | 说明 |
|---|---|---|---|
| **本手册** | `README-项目维护与部署.md` | ★★★★★ | 部署与架构的权威说明 |
| `CLAUDE.md` | 仓库根目录 | ★★★★ | 项目结构速查（AI 助手用），内容基本准确；注意其「上传路径 `/opt/upFiles`」已过时，实际是 `/data/project/upload` |
| `opencode-memory/` | 仓库根目录 | ★★★★ | 前序维护者整理的开发记忆（数据库表结构、Controller 清单、权限体系），细节丰富；其中权限字符串示例写成了驼峰（`zbu:tStudent:add`），实际是下划线（`zbu:t_student:add`） |
| `.trae/documents/` | 仓库根目录 | ★★★ | 历次问题诊断与优化方案（Nginx 500 / 域名切换 / 领取表优化等），是问题排查过程记录，结论仍适用 |
| `README.md` / `README-AI.md` / `README.en-US.md` | 仓库根目录 | ★ | JeecgBoot 官方自带说明，与本业务无关，可忽略 |

**接手后建议**：如果发现文档与代码不一致，**以代码和数据库实际状态为准**，并顺手把文档改对。

---

## 附录 B：快速命令备忘

```bash
# ===== 本地开发 =====
# 后端编译（只编译业务模块，快）
cd jeecg-boot && mvn -q -DskipTests -pl jeecg-module-generate -am compile

# 后端启动
java -jar jeecg-module-system/jeecg-system-start/target/jeecg-system-start-3.9.0.jar --spring.profiles.active=dev

# 前端
cd jeecgboot-vue3 && pnpm dev      # 开发 3100
cd jeecgboot-vue3 && pnpm build    # 生产构建 → dist/

# ===== 数据库 =====
# 连接（命令行里库名不加反引号）
mysql -uroot -p --default-character-set=utf8mb4 jeecg-boot

# 查看某张表的索引
SHOW INDEX FROM t_receive;

# 分析真实执行计划（比 EXPLAIN 准）
EXPLAIN ANALYZE SELECT ...;

# 大文件导入
mysql -uroot -p --default-character-set=utf8mb4 --init-command="SET SESSION sql_log_bin=0" jeecg-boot < xxx.sql

# ===== 服务器（阿里云 / 学校）=====
# 看后端日志
tail -100 /www/wwwroot/backend/nohup.out

# 重启后端
ps -ef | grep jeecg-system-start | grep -v grep    # 找 PID
kill <PID>
nohup java -jar jeecg-system-start-3.9.0.jar --spring.profiles.active=prod > nohup.out 2>&1 &

# 后端健康检查
curl http://127.0.0.1:8080/jeecg-boot/sys/common/403

# Nginx
nginx -t && nginx -s reload
tail -50 /www/wwwlogs/<站点>.error.log
```

---

*本手册由上一任维护者编写，如你在维护过程中发现内容有误或补充了新知识，请直接更新本文档并注明日期。*
