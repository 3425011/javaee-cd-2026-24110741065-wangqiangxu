# AI 使用日志（AI_LOG）

> 项目：班级学生成绩管理系统（grade-management）
> 课程：JavaEE 程序设计课程设计
> 作者：王强旭（学号 24110741065）
> 记录时间范围：2026-10 ~ 2026-12（课程设计全程）
> 代码仓库：https://github.com/3425011/javaee-cd-2026-24110741065-wangqiangxu

## 使用说明

- 本人在课程设计中使用的 AI 工具：**豆包（Doubao）、DeepSeek**（用于提问答疑、方案对比、代码初稿与排查报错）。
- 使用原则：
  1. AI 只作为“辅助工具”，所有功能需求、表结构取舍、最终采用哪版代码均由本人判断决定；
  2. AI 生成的代码必须逐段读懂、按本项目规范修改，并在本机 Tomcat 9 + MySQL 8 上实际运行验证通过后才提交；
  3. AI 不参与编造实验结果，实验报告中的运行截图均来自本人本机实际运行；
  4. 不把数据库密码等敏感信息贴给 AI。

---

## 一、分阶段使用记录

### 记录 1｜选题与功能范围确定（实验四：AI 辅助编程入门与个人项目选题）

- **我的提问（摘要）**：作为 JavaEE 课程设计，只用 Servlet + JSP + JDBC、不引框架，想做“班级学生成绩管理系统”，应该包含哪些功能模块？教师和学生两类角色各有什么权限？请帮列一份功能清单和 MVC 分层方案。
- **AI 输出要点**：给出“登录 → 角色分流 → 教师端成绩 CRUD + 统计分析 + Excel 导入导出 + 操作日志 / 学生端查本人成绩”的功能清单，以及 Servlet–Service–DAO–Entity 的分层建议。
- **我的判断与修改**：采纳双角色与四大功能模块的划分；删掉 AI 建议引入 Spring/MyBatis 的方案，坚持课程基线的纯 Servlet + JSP 手写 MVC；把“多学期成绩趋势”保留为可选加分项。
- **对应产出**：`docs/设计文档.md`（项目概述、角色权限、业务流程）。

### 记录 2｜数据库表结构设计

- **我的提问（摘要）**：请为成绩管理系统设计 MySQL 表结构：用户（教师/学生共用）、科目、成绩、操作日志，要求 utf8mb4，同一学生同一科目同一学期不能重复录入，并给出测试数据。
- **AI 输出要点**：`t_user / t_subject / t_grade / t_operation_log` 四张表的建表 SQL，建议给 `t_grade` 加 `(student_id, subject_id, semester)` 联合唯一键和索引，并给出种子数据。
- **我的判断与修改**：
  - 成绩表改用 `student_no` 关联 `t_user.username`（与“学号即登录账号”的约定一致），外键加 `ON UPDATE CASCADE`；
  - 日志表 `t_operation_log` 只存操作人账号快照、**不加外键**，避免删除用户时把审计记录级联删掉；
  - 分数类型定为 `DECIMAL(5,1)`；密码按本次作业要求暂存明文 `123456`，并在文档中注明真实环境应加盐哈希；
  - 种子数据改为 2 名教师、5 名学生、3 门科目、3 个学期共 45 条成绩，故意包含 <60 和 ≥85 的样本用于演示统计。
- **对应产出**：`sql/init.sql`、`docs/设计文档.md`（数据库表结构章节）。

### 记录 3｜环境搭建与 Tomcat 版本踩坑排查（实验一 / 实验三）

- **我的提问（摘要）**：项目一开始按 Tomcat 11 引入 `jakarta.servlet.*` 能跑，但课程要求 Tomcat 9，换环境后报类找不到 / 404，怎么排查？
- **AI 输出要点**：`javax.servlet.*` 与 `jakarta.*` 是两套不兼容的命名空间，Tomcat 9 只认 Servlet 4.0（`javax`）+ JSTL 1.2（旧 URI `http://java.sun.com/jsp/jstl/*`），需要同步改 pom 依赖、代码 import、JSP taglib URI、`web.xml` 命名空间。
- **我的判断与修改**：按清单逐项核对并回退到 Java EE 8 基线，重新打包部署验证通过；在 README 里写明“不能用 Tomcat 10+”。
- **对应提交**：`refactor(baseline): 回退到 Java EE 8（javax.servlet 4.0 + JSTL 1.2 + Tomcat 9）并验证通过`。

### 记录 4｜工具类与 DAO 层编写

- **我的提问（摘要）**：用原生 JDBC 写 `DBUtil` 连接管理，以及联表查询成绩（返回含学号、姓名、班级、科目名的 GradeVO）的 DAO 写法，要求防止资源泄露和 SQL 注入。
- **AI 输出要点**：`DBUtil` 读取 `db.properties` 获取连接；DAO 全部使用 `PreparedStatement` 参数化，查询成绩用 `t_grade` 关联 `t_user`、`t_subject` 的联表 SQL 并逐行映射成 `GradeVO`。
- **我的判断与修改**：
  - 把数据库连接信息外置到 `db.properties`，`.gitignore` 排除它，仓库只保留 `db.properties.example`；
  - 检查每个 DAO 方法的连接/语句/结果集关闭，补上异常分支的资源释放；
  - 参考 `StringUtil` 做参数判空，避免拼接空条件导致 SQL 语义错误。
- **对应文件**：`src/main/java/com/score/util/DBUtil.java`、`dao/GradeDaoImpl.java`、`dao/UserDaoImpl.java` 等。

### 记录 5｜Servlet 业务校验（录入 / 修改 / 删除）

- **我的提问（摘要）**：录入成绩时后端需要做哪些校验？重复录入怎么拦截才可靠？删除为什么建议用 POST？
- **AI 输出要点**：非空校验、分数 0~100 区间校验、学生存在性校验、同学生同科目同学期重复校验；重复拦截“应用层查询 + 数据库唯一键”双保险；GET 可被链接直接触发，删除应只接受 POST。
- **我的判断与修改**：采纳全部校验点，在 `ScoreAddServlet / ScoreUpdateServlet / ScoreDeleteServlet` 中落地；删除按钮放进表单以 POST 提交并加 confirm 二次确认；校验失败回到原页面带中文错误提示。
- **对应提交**：`fix(web): 静态资源本地化，删除成绩改为 POST 提交`。

### 记录 6｜会话安全与越权防护

- **我的提问（摘要）**：登录成功后怎样防止会话固定攻击？学生端查成绩如何保证看不到别人数据？
- **AI 输出要点**：登录成功后在原 Session 上调用 `request.changeSessionId()` 换发 Session ID；用户身份放 Session，退出调用 `invalidate()`；学生查询成绩的后端 SQL 必须用 Session 中的学号拼接 WHERE，绝不读取前端传来的学号参数。
- **我的判断与修改**：在 `LoginServlet` 登录成功分支加入 `request.changeSessionId()`；`ScoreQueryServlet` 中学生端查询一律取 Session 里的 `loginUser` 学号，并测试手动改请求参数无效。
- **对应提交**：`fix(security): 登录成功后换发 Session ID，防会话固定攻击`。

### 记录 7｜页面与前端资源本地化（JSTL + Bootstrap）

- **我的提问（摘要）**：JSP 页面用 JSTL 渲染成绩表、低分标红怎么写比较简洁？Bootstrap 用 CDN 教室断网打不开怎么办？
- **AI 输出要点**：用 `<c:forEach>` 遍历列表、`<c:if test="${g.score < 60}">` 加标红样式、`<c:out>` 转义输出防 XSS；Bootstrap/ECharts 下载后放 `static/vendor/` 本地引用。
- **我的判断与修改**：采纳并统一样式；把 bootstrap、echarts 静态文件本地化到 `src/main/webapp/static/vendor/`，页面不再依赖外网 CDN。
- **对应文件**：`src/main/webapp/scoreList.jsp`、`scoreStat.jsp`、`myScore.jsp`、`logList.jsp` 等。

### 记录 8｜统计分析模块与 ECharts 图表

- **我的提问（摘要）**：统计分析页要展示平均分、及格率、优秀率、最高最低分和分数段分布柱状图，统计口径和写法给个参考。
- **AI 输出要点**：及格线 ≥60、优秀线 ≥85；用 SQL 聚合或 Java 遍历计算平均分/及格率/优秀率；分数段分四段统计后通过 JSP 输出数据给 ECharts 初始化柱状图。
- **我的判断与修改**：统计逻辑放在 `ScoreStatServlet` 服务端统一计算后再转发 `scoreStat.jsp` 渲染，避免前端重复计算；用 `sql/init.sql` 的 45 条样本数据手工核对统计结果一致。
- **对应文件**：`src/main/java/com/score/servlet/ScoreStatServlet.java`、`src/main/webapp/scoreStat.jsp`、`src/main/webapp/static/vendor/echarts.min.js`。

### 记录 9｜Excel 批量导入导出（Apache POI）

- **我的提问（摘要）**：用 Apache POI 5.2.5 实现 xlsx 成绩导入导出：模板列为学号、科目名称、学期、分数，要求逐行校验并汇总成功/失败条数，单元格类型不同怎么处理？
- **AI 输出要点**：`XSSFWorkbook` 读工作簿、逐行读取并用 `DataFormatter` 统一转成字符串再解析；逐行校验学号/科目是否存在、分数是否 0~100；导出用 `XSSFWorkbook` 写表头与数据行并设置响应头 `Content-Disposition` 供下载。
- **我的判断与修改**：把通用读写抽到 `ExcelUtil`；导入遇到非法行记录失败原因并继续处理后续行，最后返回成功条数与失败条数；导出导出“当前筛选结果”而不是全表。
- **对应文件**：`src/main/java/com/score/util/ExcelUtil.java`、`ScoreImportServlet.java`、`ScoreExportServlet.java`。

### 记录 10｜部署加固、健康检查与一键脚本（实验五 / 实验七）

- **我的提问（摘要）**：要交课程设计，想让老师或同学换台电脑也能按步骤部署起来：部署文档怎么写、有没有办法一键判断部署成功、启动脚本怎么写？
- **AI 输出要点**：部署文档按“装环境 → 建库 → 改配置 → 打包 → 部署 → 验证 → 常见故障”组织；可加一个 `/health` 端点返回 JSON 状态码，脚本用 `Invoke-WebRequest` 判断状态码即可；PowerShell 启停脚本用 `Start-Process` / 按端口/进程停止 Tomcat。
- **我的判断与修改**：编写 `HealthServlet`（`@WebServlet("/health")`，返回 JSON，含最小 JSON 转义）；`deploy/start.ps1`、`deploy/stop.ps1` 写成一键脚本并实测启动、停止、健康检查全流程；整理 `DEPLOY.md` 的故障分支（端口占用、`jakarta` 混用、数据库连不上等）。
- **对应提交**：`feat(deploy): 配置外置 + /health 健康检查 + 一键启动脚本 + 故障分支文档`。

### 记录 11｜README 与文档整理（实验八：GitHub 最终提交）

- **我的提问（摘要）**：帮我检查 README 结构是否完整（项目简介、技术栈、功能、目录结构、快速开始），并校对文档里的错别字与步骤遗漏。
- **AI 输出要点**：按“简介 → 技术栈表 → 核心功能 → 目录结构 → 快速开始 → 说明”组织 README，并提醒把 `db.properties` 排除在仓库外。
- **我的判断与修改**：采纳结构建议，补充“按 Java EE 8 基线实现、Tomcat 9 与 Tomcat 11 版本差异”的说明；核对每个步骤在本机实际跑通。
- **对应提交**：`docs: 新增README与DEPLOY部署手册`、`docs: 新增实验一至实验八报告（24110741065 王强旭）`。

---

## 二、未采纳的 AI 建议及原因

| AI 建议 | 未采纳原因 | 替代做法 |
| --- | --- | --- |
| 引入 Spring / MyBatis 等框架简化开发 | 课程基线要求只用 Servlet + JSP + JDBC 手写 MVC | 纯 Servlet + 原生 JDBC 手写分层 |
| 密码使用 BCrypt / MD5 加密存储 | 本次作业明确要求测试账号密码为明文 `123456` | 按作业要求存明文，并在设计文档注明真实环境应加盐哈希 |
| 使用 Druid 连接池 | 增加额外依赖，课程设计场景数据量小、直连即可 | `DBUtil` 通过 `db.properties` 直连 MySQL 8 |
| 批量导入中途失败时“回滚整个事务” | 实际需求是逐行校验、跳过错误行并汇总成功/失败条数，更符合教师使用场景 | 逐行独立入库并统计成功/失败条数 |
| 用 CDN 加载 Bootstrap / ECharts | 教室网络不稳定时页面样式和图表会丢失 | 静态资源本地化到 `static/vendor/` |

---

## 三、声明

本人承诺本日志如实记录了课程设计中使用 AI 工具的过程。AI 生成的任何代码均经过本人阅读、修改，并在本机（Windows + JDK 8/11 + Maven 3.9 + Tomcat 9.0.98 + MySQL 8.0）实际运行验证后才提交到仓库；实验报告中的截图、数据与结论均来自本人真实操作与运行结果。

签名：王强旭　　日期：2026-12-28