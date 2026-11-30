# 郑州商学院教材管理平台

面向高校的教材征订与发放管理系统，覆盖「教材选用 → 学生征订 → 教材领取 → 账单结算」完整业务链，按管理员、辅导员、学生三种角色划分功能与数据范围。

> 技术底座：JeecgBoot 3.9.0（Spring Boot 3 + MyBatis-Plus + Vue 3 + Ant Design Vue）
> 当前分支：`CAS`（已接入学校统一身份认证单点登录）

---

## 一、功能概览

### 业务主线

```
学院 → 专业 → 班级 → 学生
                │
          教材选用（某班级用哪本教材）
                │ 自动为该班学生生成
                ▼
             征订（学生确认订书）
                │ 同意征订后自动创建
                ▼
             领取（登记发放）
                │ 确认领取后自动写入
                ▼
          个人账单 → 总账单（按学院+专业汇总）
```

### 功能模块

| 模块 | 说明 |
|---|---|
| 基础数据 | 学院、专业、班级、辅导员、学生五级维护，支持 Excel 导入导出 |
| 教材管理 | 教材信息、ISBN、定价、折扣、适用学年学期 |
| 教材选用 | 按「班级 + 教材 + 学年 + 学期」选用，自动生成全班征订 |
| 征订管理 | 学生确认、批量标记、按条件全量标记，联动生成领取记录 |
| 领取管理 | 教材发放登记，领取状态变更自动创建/删除个人账单 |
| 个人账单 | 每个学生每本教材的定价、折后价、征订与领取状态 |
| 账单汇总 | 按学生汇总两学期费用与合计，支持导出 |
| 总账单 | 按「学院 + 专业 + 学年 + 学期」汇总人数、教材数、金额，每日 0 点自动重算 |
| 系统权限 | 菜单、按钮、接口三级权限，辅导员/学生数据范围隔离 |

### 三种角色

| 角色 | 数据范围 | 典型功能 |
|---|---|---|
| 管理员 | 全部数据 | 基础数据、教材、选用、征订、账单、导出报表 |
| 辅导员 | 本人所带班级学生 | 维护本班学生，查看本班征订、领取、账单 |
| 学生 | 仅本人 | 查看并确认本人征订，查看领取与账单 |

---

## 二、技术栈

| 层次 | 组件 | 版本 |
|---|---|---|
| 运行时 | JDK | 17 |
| 构建 | Maven | 3.9.x |
| 后端框架 | Spring Boot / JeecgBoot | 3.5.5 / 3.9.0 |
| 持久层 | MyBatis-Plus | 3.5.12 |
| 鉴权 | Shiro + JWT | Token 2 小时 |
| 数据库 | MySQL | 8.0.x |
| 缓存 | Redis | 6.x |
| 前端框架 | Vue | 3.5.x |
| 构建 | Vite | 6.3.x |
| UI | Ant Design Vue | 4.2.x |
| 语言 | TypeScript | 5.9.x |
| 包管理 | pnpm | 11.x |
| 反向代理 | Nginx | 生产环境 |

---

## 三、项目结构

```
Textbook-Management-main/
├── jeecg-boot/                    后端工程（Maven 多模块）
│   ├── jeecg-boot-base-core/      框架核心：工具类、Shiro、XSS 过滤
│   ├── jeecg-module-system/       系统模块：用户、角色、权限、字典、CAS 登录
│   │   └── jeecg-system-start/    启动类与配置文件
│   ├── jeecg-module-generate/     ★ 教材业务模块（日常开发只改这里）
│   │   └── .../zbu/
│   │       ├── controller/        11 个 Controller
│   │       ├── entity/            实体类
│   │       ├── mapper/            Mapper 与自定义 SQL
│   │       ├── service/           业务实现
│   │       └── vo/ util/          导入导出、查询 VO、工具类
│   └── jeecg-boot-module/         Demo 与 AIRag 示例（与业务无关）
│
├── jeecgboot-vue3/                前端工程（Vue3）
│   └── src/
│       ├── hooks/system/useListPage.ts   列表页统一封装
│       ├── hooks/web/useSso.ts           CAS 单点登录
│       └── views/zbu/                    ★ 12 个业务页面
│           ├── XxxList.vue               列表页
│           ├── Xxx.data.ts               列/查询/表单 Schema
│           ├── Xxx.api.ts                接口定义
│           └── components/               弹窗与表单
│
├── docs/ui-verification/          界面验收截图
├── sql/                           数据修复脚本
├── jeecg-boot.sql                 初始建库脚本
├── incremental_sync.sql           增量脚本（补字段、视图、索引）
├── 数据库同步.sql                  历史数据清洗
├── README-项目维护与部署.md         部署与运维手册
├── 项目代码文档.md                 代码结构与业务流程详解
├── 项目结构与功能说明.docx          项目结构与功能说明
└── CAS单点登录配置说明.docx         CAS 配置与地址说明
```

---

## 四、快速开始

### 4.1 环境要求

| 软件 | 版本 |
|---|---|
| JDK | 17 |
| Maven | 3.9.x |
| MySQL | 8.0.x |
| Redis | 6.x 及以上 |
| Node.js | 20 及以上 |
| pnpm | 11.x |

### 4.2 初始化数据库

仓库根目录的 `jeecg-boot.sql` 是**数据库初始化脚本**，已包含：

- 全部 131 张表结构与 7 个业务视图；
- **JeecgBoot 框架数据**：角色、菜单与按钮权限、数据字典、部门、租户、在线表单、报表、定时任务与示例数据；
- 管理员账号 `admin` 及其角色、部门关联（`sys_user` 只保留 admin，系统日志为空）；
- 11 张教材业务表**只保留结构，不含数据**。

脚本自带 `CREATE DATABASE` / `USE`，直接导入即可：

```bash
mysql -uroot -p --default-character-set=utf8mb4 < jeecg-boot.sql
```

> - 导入后管理员账号为 `admin`，初始密码见交接材料，首次登录后请立即修改。
> - `incremental_sync.sql` 是旧版初始化脚本的补充，新的 `jeecg-boot.sql` 已包含字段、视图与索引，**不需要再执行**。
> - 如需恢复现有业务数据，不要用初始化脚本，改为导入 `sql/jeecg-boot_noLog_20261109_151835.sql`（见 [`sql/README.md`](./sql/README.md)）。
> - ⚠️ 脚本含 `DROP TABLE`，只用于**空库初始化**；生产库已有数据时不要执行。

### 4.3 启动后端

```bash
cd jeecg-boot
mvn -DskipTests clean package
java -jar jeecg-module-system/jeecg-system-start/target/jeecg-system-start-3.9.0.jar \
     --spring.profiles.active=dev
```

- 端口：`8080`
- 上下文路径：`/jeecg-boot`
- 启动成功标志：日志出现 `Started JeecgSystemApplication in xx s`

也可以直接在 IDEA 中运行 `org.jeecg.JeecgSystemApplication`，便于断点调试。

### 4.4 启动前端

```bash
cd jeecgboot-vue3
pnpm install
pnpm dev
```

访问 `http://localhost:3100`，接口请求由 Vite 代理到 `http://localhost:8080/jeecg-boot`。

### 4.5 账号说明

- 管理员账号 `admin` 已内置在初始化脚本中，初始密码见交接材料，首次登录后请修改；
- 新增学生自动创建登录账号：用户名 = 学号，初始密码 = 学号 + `Zbu1`；
- 新增辅导员自动创建登录账号：用户名 = 工号；
- 生产环境通过 CAS 单点登录，用户名须与 `sys_user.username` 一致。

---

## 五、配置说明

### 5.1 后端配置

配置文件目录：

```
jeecg-boot/jeecg-module-system/jeecg-system-start/src/main/resources/
├── application.yml            选择 profile
├── application-dev.yml        本地开发
└── application-prod.yml       生产环境
```

需要关注的配置项：

| 配置项 | 说明 |
|---|---|
| `spring.datasource.dynamic.datasource.master.*` | MySQL 连接 |
| `spring.data.redis.*` | Redis 连接 |
| `jeecg.redisson.*` | Redisson 分布式锁（容易漏改） |
| `jeecg.path.upload` | 上传目录，默认 `/data/project/upload` |
| `cas.prefixUrl` | CAS 服务基址 |

> 数据库与 Redis 密码只写在配置文件中，提交前请还原为占位值，不要推送到仓库。

### 5.2 前端配置

| 文件 | 用途 |
|---|---|
| `.env` | 通用变量：端口、标题、CAS 地址与开关 |
| `.env.development` | 本地接口代理 |
| `.env.production` | 生产接口前缀、CAS 配置 |

生产构建后，`VITE_GLOB_*` 变量会写入 `dist/_app.config.js`，可在服务器直接修改，无需重新构建。

### 5.3 单点登录

CAS 的地址、配置文件修改位置与开关切换方式，见 [`CAS单点登录配置说明.docx`](./CAS单点登录配置说明.docx)。

---

## 六、数据库

- 库名：`jeecg-boot`
- 共 131 张表，其中 11 张为教材业务自建表，另有 7 个视图
- 核心业务表：

| 表 | 说明 |
|---|---|
| `t_college` / `t_major` / `t_class` | 学院 / 专业 / 班级 |
| `t_counselor` / `t_student` | 辅导员 / 学生 |
| `t_textbook` | 教材 |
| `t_textbook_selection` | 教材选用 |
| `t_subscription` | 征订 |
| `t_receive` | 领取 |
| `student_bill` | 个人账单 |
| `student_all_bill_summary` | 总账单 |

字段级说明与表间关系见 [`项目代码文档.md`](./项目代码文档.md) 第四章。

### 数据库备份与恢复

**全新部署**用根目录的 `jeecg-boot.sql`（见 4.2）；**恢复现有数据**用 `sql/` 下的 2026-11-09 备份：

| 文件 | 大小 | 说明 |
|---|---|---|
| `sql/jeecg-boot_noLog_20261109_151835.sql` | 82 MB | 主库：130 张表结构与数据，不含 `sys_log` |
| `sql/sys_log_202609.sql` | 612 MB | `sys_log` 表结构 + 2026-09 日志数据 |
| `sql/sys_log_schema.sql` | 3.6 KB | 仅 `sys_log` 表结构 |

恢复顺序：建库 → 导入主库 → 按需导入 `sys_log`。完整命令与注意事项见 [`sql/README.md`](./sql/README.md)。

> 82 MB 与 612 MB 两个大文件已加入 `.gitignore`，只在本地保留。

---

## 七、文档索引

| 文档 | 内容 |
|---|---|
| [`README-项目维护与部署.md`](./README-项目维护与部署.md) | 部署流程、服务器操作、常见故障排查 |
| [`项目代码文档.md`](./项目代码文档.md) | 代码结构、接口清单、业务流程、数据模型、技术债 |
| [`项目结构与功能说明.docx`](./项目结构与功能说明.docx) | 面向交接的项目结构与功能概览 |
| [`CAS单点登录配置说明.docx`](./CAS单点登录配置说明.docx) | CAS 地址、配置修改、开关与生效方式 |
| [`sql/README.md`](./sql/README.md) | 数据库备份清单、恢复顺序与修复脚本说明 |
| [`docs/ui-verification/`](./docs/ui-verification) | 主要页面的验收截图 |

---

## 八、开发约定

1. **业务代码只改 `jeecg-module-generate`**，框架模块保持原样，便于后续升级。
2. **新增页面按四件套组织**：`XxxList.vue` + `Xxx.data.ts` + `Xxx.api.ts` + `components/`。
3. **接口权限统一使用** `@RequiresPermissions("zbu:表名:操作")`，表名用下划线形式。
4. **涉及学生数据的接口必须加角色过滤**：管理员全部、辅导员本班、学生本人。
5. **修改数据库前先备份**，不要用本地库覆盖生产库。
6. **密码不提交仓库**，提交前检查 `application-*.yml`。

---

## 九、许可

本项目基于 JeecgBoot 开发，遵循仓库根目录 [`LICENSE`](./LICENSE) 中的开源许可协议。

---

*最后更新：2026-11-30*
