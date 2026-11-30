# SQL 脚本与数据库备份说明

本目录存放教材管理平台的数据备份与故障修复脚本；**数据库初始化脚本** `jeecg-boot.sql` 在仓库根目录。

---

## 一、文件清单

| 文件 | 大小 | 说明 |
|---|---|---|
| `../jeecg-boot.sql`（仓库根目录） | 4.6 MB | **数据库初始化脚本**：131 张表 + 7 个视图 + JeecgBoot 框架数据 + 管理员账号；11 张教材业务表仅结构 |
| `jeecg-boot_noLog_20261109_151835.sql` | 82 MB | 2026-11-09 现网数据导出：130 张表结构与数据，不含 `sys_log` |
| `sys_log_202609.sql` | 612 MB | `sys_log` 表结构 + 2026-09 日志数据（616 条 INSERT） |
| `sys_log_schema.sql` | 3.6 KB | 仅 `sys_log` 表结构，无数据 |
| `00_README.sql` | 1.8 KB | 2026-11 故障修复脚本包的说明与执行顺序 |
| `fix_20261109_01_backfill_missing_subscription.sql` | 5.6 KB | 补建缺失的征订记录 |
| `fix_20261109_02_delete_duplicate_textbook.sql` | 2.8 KB | 删除重复教材 |
| `fix_20261109_03_preview_duplicate_subscriptions.sql` | 5.2 KB | 只读：预览重复征订 |
| `fix_20261109_04_cleanup_duplicate_subscriptions.sql` | 7.4 KB | 清理重复征订 |

仓库根目录另有两个历史脚本：

- `incremental_sync.sql`：旧版初始化脚本的增量补充，新版 `jeecg-boot.sql` 已包含，不再需要；
- `数据库同步.sql`：历史数据清洗，仅在导入旧数据时使用。

---

## 二、全新部署（推荐）

使用根目录的 `jeecg-boot.sql`，一条命令完成建库：

```bash
# 在仓库根目录执行；脚本自带 CREATE DATABASE / USE
mysql -uroot -p --default-character-set=utf8mb4 < jeecg-boot.sql
```

导入后得到：

- 131 张表结构、7 个业务视图（视图已去除 `DEFINER` 与库名限定，换库名也能导入）；
- JeecgBoot 框架数据：菜单与按钮权限、角色、字典、部门、在线表单、报表、定时任务、示例数据；
- 管理员账号 `admin`，及其角色、部门、租户关联（`sys_user` 仅保留 admin，系统日志为空）；
- 11 张教材业务表只保留结构，可直接开始录入。

> 管理员初始密码沿用导出时的密码，见交接材料；首次登录后请立即修改。
> ⚠️ 脚本含 `DROP TABLE`，只用于空库初始化；已有数据的生产库请勿直接执行。

---

## 三、恢复现有数据（可选）

如果要把 2026-11-09 的现网数据完整恢复，使用本目录的备份，而不是初始化脚本。

> 主库导出为 `mysqldump` 单库格式，**不含 `CREATE DATABASE`**，导入前必须先建库。

```bash
# 1. 建库
mysql -uroot -p --default-character-set=utf8mb4 -e \
  "CREATE DATABASE \`jeecg-boot\` DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci;"

# 2. 导入主库（130 张表，不含 sys_log）
mysql -uroot -p --default-character-set=utf8mb4 jeecg-boot \
  < sql/jeecg-boot_noLog_20261109_151835.sql

# 3. 补日志表（二选一）
#    3A 只要空表
mysql -uroot -p --default-character-set=utf8mb4 jeecg-boot < sql/sys_log_schema.sql
#    3B 连同 2026-09 日志一起恢复
mysql -uroot -p --default-character-set=utf8mb4 jeecg-boot < sql/sys_log_202609.sql
```

导入大文件时可跳过 binlog 以提速：

```bash
mysql -uroot -p --default-character-set=utf8mb4 \
  --init-command="SET SESSION sql_log_bin=0" \
  jeecg-boot < sql/sys_log_202609.sql
```

> ⚠️ 11-09 的导出时间（15:18）**早于**当日 16:11 生成的修复脚本。恢复后如需修复「缺失征订 / 重复教材 / 重复征订」等历史数据，按 `00_README.sql` 的顺序执行 `fix_20261109_*`。

---

## 四、注意事项

1. **初始化脚本不含业务数据**：`t_college`、`t_student`、`t_subscription` 等 11 张业务表为空，适合全新部署；要恢复旧数据请走第三节。
2. **主库备份不含 `sys_log`**：`noLog` 导出时已排除该表，需要日志时按第三节第 3 步单独导入。
3. **`sys_log_202609.sql` 含 `DROP TABLE` + `CREATE TABLE`**：导入会重建该表并覆盖现有日志，生产环境慎用。
4. **字符集统一 `utf8mb4`**：导入命令必须带 `--default-character-set=utf8mb4`，否则中文乱码。
5. **大文件不入 Git**：82 MB 与 612 MB 两个 `.sql` 已写入 `.gitignore`，只保留在本地；换机器时从服务器或备份盘拷贝。
6. **不要用本地库覆盖生产库**：恢复前先确认目标库，生产数据每天在变。
7. **修复脚本执行前先备份**，并先跑 `fix_20261109_03` 只读预览。
