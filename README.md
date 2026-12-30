# 班级学生成绩管理系统（grade-management）

> 课程：Java EE 及高级开发课程设计
> 作者：王强旭　学号：24110741065　班级：软件工程 24 级
> 抽题编号：以《选题确认单》为准（确认后请在此处补填）
> 版本：v1.3（2026-12-30 第三轮评审意见修订：新增分数区间校验、学号/记录存在性校验与 TC-30~TC-37 边界及 XSS 回归，并逐条回应评审意见核实结果）

基于 Servlet + JSP + JDBC 的班级成绩管理 Web 应用。教师端负责成绩录入、查询、修改、删除、统计分析与 Excel 批量导入导出；学生端只能查看本人成绩。

## 技术栈

| 层次 | 技术 |
| --- | --- |
| Web 层 | Java EE Servlet 4.0（`javax.servlet.*`）、JSP、JSTL 1.2（`http://java.sun.com/jsp/jstl/*`） |
| 容器 | Apache Tomcat 9.0.98（Java EE 8 基线；**不能用 Tomcat 10+**，`jakarta.*` 与 `javax.*` 不兼容） |
| 持久层 | 原生 JDBC + `PreparedStatement`（DAO 手写映射） |
| 数据库 | MySQL 8.0（库名 `grade_management`，utf8mb4） |
| 构建 | Maven 3.9（war 打包，`finalName=grade-management`，编译目标 Java 11） |
| 前端 | Bootstrap 5.3.3 + ECharts 5.5.0（已本地化到 `static/vendor/`，不依赖外网 CDN） |
| Excel | Apache POI 5.2.5 |

## 核心功能

- **登录与角色分流**：`t_user.role` 区分 teacher / student，登录后写入 Session 并换发 Session ID；教师进 `teacherIndex.jsp`，学生进 `studentIndex.jsp`
- **统一过滤器链**：`EncodingFilter → LoginFilter → AuthFilter`（`web.xml` 按声明顺序执行），未登录 302 到登录页，角色不符提示“您无权访问该页面”
- **成绩查询**：教师支持学号、姓名、班级、科目、学期、分数区间多条件筛选，分数区间须在 0~100 且下限不大于上限，非法时提示原因且不执行查询/导出（FR-39）；学生只能查本人（学号取自 Session，忽略前端传参，防越权）
- **成绩录入**：分数 0~100（含 0 与 100）、学号/科目/学期非空、学号必须在 `t_user` 中存在、同一学生同科同学期不可重复录入（应用层校验 + 联合唯一键双保险）
- **修改 / 删除**：修改回显并校验；删除只接受 POST（GET 返回 405，配合页面 confirm），操作均写 `t_operation_log` 留痕
- **统计分析**：平均分、及格率（≥60）、优秀率（≥85）、四段分数分布柱状图
- **Excel 导入导出**：按“学号、科目名称、学期、分数”模板批量导入；逐行校验（含库内重复与文件内重复），通过校验的行在同一连接、同一事务内写入，数据库异常整体回滚；导出当前筛选结果（学生仅导出本人）
- **操作日志**：系统自动记录 `LOGIN`、`ADD`、`MODIFY`、`DELETE`、`IMPORT`、`EXPORT` 六类操作，教师可按操作人、操作类型筛选查看（对应需求 FR-25~FR-27），记录位置如下表：

  | 操作类型 | 含义 | 记录位置 | 日志内容示例 | 对应需求 |
  | --- | --- | --- | --- | --- |
  | `LOGIN` | 登录 | `LoginServlet` | `登录系统` | FR-01、FR-25 |
  | `ADD` | 录入成绩 | `GradeService.addGrade` | `录入成绩：学号 2021001，科目ID 1，分数 88.0，学期 2025-2026-1` | FR-12、FR-25 |
  | `MODIFY` | 修改成绩 | `GradeService.updateGrade` | `修改成绩：ID 8，分数改为 90.0` | FR-13、FR-25 |
  | `DELETE` | 删除成绩 | `GradeService.deleteGrade` | `删除成绩：ID 46` | FR-15、FR-25 |
  | `IMPORT` | 批量导入 | `GradeService.importGrades` | `批量导入成绩：成功 12 条，失败 2 条` | FR-24、FR-25 |
  | `EXPORT` | 导出成绩（教师） | `ScoreExportServlet` | `导出成绩 Excel（45 条）` | FR-24、FR-25 |

  > 其中 LOGIN 由 `LoginServlet` 记录，EXPORT 由教师导出成功时的 `ScoreExportServlet` 记录（学生导出本人成绩不记该日志），其余四类在 `GradeService` 的对应业务方法中统一记录。`sql/init.sql` 内置 6 条覆盖上述六类操作的日志示例数据，便于直接演示日志列表与筛选。
- **健康检查**：`GET /grade-management/health`（免登录，只读）返回服务与数据库连通状态
- **外置配置**：数据库连接支持 JVM 属性 / 环境变量 / `${catalina.base}/conf/grade.properties` / classpath，仓库不含真实口令

## 需求与实现对应关系（评审整改 FR-34~FR-39）

| 需求编号 | 需求内容 | 实现位置 | 验证用例 |
| --- | --- | --- | --- |
| FR-34 | 请求编码统一为 UTF-8 | `filter/EncodingFilter.java`、`web.xml` | 过滤链回归（PR #1） |
| FR-35 | 统一过滤器链（编码 → 登录 → 权限） | `filter/LoginFilter.java`、`filter/AuthFilter.java`、`web.xml` | TC-02、TC-03、TC-10~TC-12、TC-16、TC-25~TC-29 |
| FR-36 | 密码加盐 SHA-256 存储，旧明文自动升级 | `util/PasswordUtil.java`、`service/UserService.java`、`dao/UserDaoImpl.java`、`sql/init.sql` | TC-05~TC-07、TC-20、TC-23 |
| FR-37 | 批量导入单连接事务，异常整体回滚，拦截文件内重复 | `service/GradeService.java`、`dao/GradeDaoImpl.java`（`insert(Connection, Grade)`） | TC-21、TC-22 |
| FR-38 | 数据库口令不入库（`.gitignore` 排除 `db.properties`） | `.gitignore`、`src/main/resources/db.properties.example` | 安全自查表 2.5 节、TC-20 补充检查 |
| FR-39 | 查询/导出分数区间校验（0~100 且下限 ≤ 上限，非法时提示并中止） | `service/GradeService.java`（`validateScoreRange`）、`servlet/ScoreQueryServlet.java`、`servlet/ScoreExportServlet.java` | TC-30~TC-32 |

## 安全特性

| 特性 | 实现 |
| --- | --- |
| 密码存储 | 加盐 SHA-256（`sha256$<16字节随机盐hex>$<hash>`），不存明文；旧明文库登录成功后自动升级（需 `password` 列宽 ≥ 120） |
| 会话安全 | 登录成功 `changeSessionId()` 防会话固定；退出 `invalidate()`；登录失败统一提示“账号或密码错误” |
| 访问控制 | 过滤器统一登录/角色拦截（白名单：`/`、`/login`、`/login.jsp`、`/health`、`/error.jsp`、`/favicon.ico`、`/static/*`），Servlet 内保留兜底校验；权限校验专项实测覆盖 14 条受保护路径（见测试报告 3.1 节、TC-25~TC-29） |
| 数据隔离 | 学生查询/导出的学号一律取自 Session |
| 注入防护 | 全部 SQL 使用 `PreparedStatement` 参数化 |
| 输出转义 | 回显用户输入的页面（错误页、登录提示、筛选回显、日志操作人）使用 `<c:out>` |
| 导入安全 | 单文件 5MB / 整请求 6MB 上限；不落盘；事务写入 |
| 敏感配置 | `src/main/resources/db.properties` 已被 `.gitignore` 排除，仓库只提交 `db.properties.example` |
| 安全自查 | 逐项结论与残余风险见 [docs/测试/安全自查表.md](docs/测试/安全自查表.md) |

## 目录结构

```
src/main/java/com/score
├── filter/      EncodingFilter、LoginFilter、AuthFilter
├── servlet/     LoginServlet、ScoreQueryServlet、ScoreAddServlet、ScoreUpdateServlet、
│                ScoreDeleteServlet、ScoreStatServlet、ScoreImportServlet、ScoreExportServlet、LogServlet、HealthServlet
├── service/     GradeService（业务校验与日志）、UserService、SubjectService、OperationLogService
├── dao/         GradeDao(Impl)、UserDao(Impl)、SubjectDao(Impl)、OperationLogDao(Impl)
├── entity/      User、Subject、Grade、GradeVO、OperationLog
└── util/        DBUtil、ExcelUtil、PasswordUtil、StringUtil
src/main/webapp  login.jsp、teacherIndex.jsp、studentIndex.jsp、scoreList.jsp、scoreStat.jsp、
                 myScore.jsp、logList.jsp、error.jsp、static/vendor
sql/init.sql     建库建表 + 种子数据（密码为加盐哈希，登录口令 123456）
deploy/          start.ps1 / stop.ps1（一键部署/停止脚本）
docs/
├── 需求/需求规格说明书.md
├── 设计/架构设计说明书.md、数据库设计说明书.md、接口清单.md
├── 测试/测试用例与测试报告.md、安全自查表.md
├── 过程/整改台账.md
└── reports/     8 份实验报告（原始留档，未改动）
AI_LOG.md        AI 工具使用记录
DEPLOY.md        部署手册（从零复现 + 旧库迁移说明）
```

## 快速开始

```bash
# 1. 建库（脚本内已含测试数据）
mysql -uroot -p < sql/init.sql

# 2. 配置数据库连接（二选一）
#    a) 本地开发：cp src/main/resources/db.properties.example src/main/resources/db.properties  并修改密码
#    b) Tomcat 外置：在 %CATALINA_HOME%\conf\grade.properties 写入 db.url / db.user / db.password

# 3. 打包
mvn clean package -DskipTests

# 4. 部署到 Tomcat 9 并启动（Windows 一键脚本，默认 D:\apache-tomcat-9.0.98\apache-tomcat-9.0.98）
pwsh -NoProfile -File deploy\start.ps1
```

访问 <http://localhost:8080/grade-management/>。

**测试账号（登录密码均为 `123456`，库中存的是哈希）**

| 角色 | 账号 |
| --- | --- |
| 教师 | `T001`、`T002` |
| 学生 | `2021001` ~ `2021005` |

> 若沿用旧库（`password` 列为 `VARCHAR(50)` 且为明文），请先执行迁移，否则自动升级为哈希会因列宽不足失败（不影响登录）：
> `ALTER TABLE t_user MODIFY password VARCHAR(120) NOT NULL COMMENT '加盐哈希：sha256$盐$哈希';`
> 或直接重跑 `sql/init.sql` 重建测试库。

完整的部署步骤、验证清单与常见问题见 [DEPLOY.md](DEPLOY.md)。

## 文档索引

| 文档 | 内容 |
| --- | --- |
| [docs/需求/需求规格说明书.md](docs/需求/需求规格说明书.md) | 背景目标、范围、权限矩阵（含 FR 编号映射）、角色权限说明（含教师数据范围）、用例图与 11 个用例描述、FR-01~FR-39、非功能需求、验收标准 |
| [docs/设计/架构设计说明书.md](docs/设计/架构设计说明书.md) | 分层架构、10 个 Servlet 职责表、请求调用链、部署图、权限双层防护、ADR-01~08、与实验报告的演进关系、已知限制 |
| [docs/设计/数据库设计说明书.md](docs/设计/数据库设计说明书.md) | E-R 图、四张表字段与约束、索引说明、3NF 分析、种子数据（含 6 条覆盖六类操作的日志示例）、变更记录 |
| [docs/设计/接口清单.md](docs/设计/接口清单.md) | 10 个 Servlet 的参数表/响应/错误提示（含分数区间校验与存在性校验提示）、页面权限、过滤器链 |
| [docs/测试/测试用例与测试报告.md](docs/测试/测试用例与测试报告.md) | 测试环境、37 条真实回归用例与结果（含 TC-25~TC-29 权限校验专项、TC-30~TC-37 边界值与 XSS 回归、3.1 节路径覆盖矩阵）、未覆盖项与建议 |
| [docs/测试/安全自查表.md](docs/测试/安全自查表.md) | 按 OWASP Top 10 逐项自查、残余风险与改进建议 |
| [docs/过程/整改台账.md](docs/过程/整改台账.md) | 对照评分要点的问题、整改措施、PR/提交证据、验证结果与提交历史说明 |
| [AI_LOG.md](AI_LOG.md) | AI 工具使用记录（日期、工具、目的、人工复核） |

## AI 工具使用声明

本项目在开发与评审整改过程中使用了 AI 编程助手（豆包、DeepSeek），用于代码审查、过滤器/密码哈希/导入事务的实现建议、文档整理与测试脚本编写；所有 AI 生成内容均经本人阅读、理解、修改并实测验证后提交，详细记录见 [AI_LOG.md](AI_LOG.md)。课程设计报告与答辩陈述为本人独立完成。

## 说明

- `src/main/resources/db.properties` 含本机数据库密码，已被 `.gitignore` 排除，仓库中只保留 `db.properties.example`。
- 本项目按课程基线 Java EE 8（`javax.*` + Tomcat 9）实现。
- 仓库地址：<https://github.com/3425011/javaee-cd-2026-24110741065-wangqiangxu>