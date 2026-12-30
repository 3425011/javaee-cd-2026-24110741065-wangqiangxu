# AI 使用日志（AI_LOG）

> 项目：班级学生成绩管理系统（grade-management）
> 课程：Java EE 及高级开发课程设计
> 作者：王强旭（学号 24110741065）
> 记录时间范围：2026-11 ~ 2026-12（课程设计全程）
> 代码仓库：https://github.com/3425011/javaee-cd-2026-24110741065-wangqiangxu

## 使用说明

- 本人在课程设计中使用的 AI 工具：**豆包（Doubao）、DeepSeek**（用于提问答疑、方案对比、代码初稿与排查报错、文档整理与测试脚本编写）。
- 使用原则：
  1. AI 只作为“辅助工具”，所有功能需求、表结构取舍、最终采用哪版代码均由本人判断决定；
  2. AI 生成的代码必须逐段读懂、按本项目规范修改，并在本机 Tomcat 9 + MySQL 8 上实际运行验证通过后才提交；
  3. AI 不参与编造实验结果，实验报告中的运行截图均来自本人本机实际运行；
  4. 不把数据库密码等敏感信息贴给 AI。
- 说明：下表“日期”按实际提交阶段归档（2026-11-03 初始化、2026-12-01 修复与部署、2026-12-28 评审整改），具体以 git 提交与本人使用记录为准。

---

## 一、分阶段使用记录

### 记录 1｜选题与功能范围确定（实验四：AI 辅助编程入门与个人项目选题）
- **日期 / 工具**：2026-11-03 ／ 豆包
- **我的提问（摘要）**：作为 Java EE 课程设计，只用 Servlet + JSP + JDBC、不引框架，想做“班级学生成绩管理系统”，应该包含哪些功能模块？教师和学生两类角色各有什么权限？请帮列一份功能清单和 MVC 分层方案。
- **AI 输出要点**：给出“登录 → 角色分流 → 教师端成绩 CRUD + 统计分析 + Excel 导入导出 + 操作日志 / 学生端查本人成绩”的功能清单，以及 Servlet–Service–DAO–Entity 的分层建议。
- **我的判断与修改**：采纳双角色与四大功能模块的划分；删掉 AI 建议引入 Spring/MyBatis 的方案，坚持课程基线的纯 Servlet + JSP 手写 MVC；把“多学期成绩趋势”保留为可选加分项。
- **对应产出**：需求与设计文档（现 `docs/需求/需求规格说明书.md`、`docs/设计/架构设计说明书.md`）。

### 记录 2｜数据库表结构设计
- **日期 / 工具**：2026-11-03 ／ DeepSeek
- **我的提问（摘要）**：请为成绩管理系统设计 MySQL 表结构：用户（教师/学生共用）、科目、成绩、操作日志，要求 utf8mb4，同一学生同一科目同一学期不能重复录入，并给出测试数据。
- **AI 输出要点**：`t_user / t_subject / t_grade / t_operation_log` 四张表的建表 SQL，建议给 `t_grade` 加 `(student_id, subject_id, semester)` 联合唯一键和索引，并给出种子数据。
- **我的判断与修改**：
  - 成绩表改用 `student_no` 关联 `t_user.username`（与“学号即登录账号”的约定一致），外键加 `ON UPDATE CASCADE`；
  - 日志表 `t_operation_log` 只存操作人账号快照、**不加外键**，避免删除用户时把审计记录级联删掉；
  - 分数类型定为 `DECIMAL(5,1)`；初始版本密码暂存明文，评审整改时已改为加盐哈希（见记录 14）；
  - 种子数据改为 2 名教师、5 名学生、3 门科目、3 个学期共 45 条成绩，故意包含 <60 和 ≥85 的样本用于演示统计。
- **对应产出**：`sql/init.sql`、`docs/设计/数据库设计说明书.md`。

### 记录 3｜环境搭建与 Tomcat 版本踩坑排查（实验一 / 实验三）
- **日期 / 工具**：2026-11-03 ／ 豆包
- **我的提问（摘要）**：项目一开始按 Tomcat 11 引入 `jakarta.servlet.*` 能跑，但课程要求 Tomcat 9，换环境后报类找不到 / 404，怎么排查？
- **AI 输出要点**：`javax.servlet.*` 与 `jakarta.*` 是两套不兼容的命名空间，Tomcat 9 只认 Servlet 4.0（`javax`）+ JSTL 1.2（旧 URI `http://java.sun.com/jsp/jstl/*`），需要同步改 pom 依赖、代码 import、JSP taglib URI、`web.xml` 命名空间。
- **我的判断与修改**：按清单逐项核对并回退到 Java EE 8 基线，重新打包部署验证通过；在 README 里写明“不能用 Tomcat 10+”。
- **对应提交**：`refactor(baseline): 回退到 Java EE 8（javax.servlet 4.0 + JSTL 1.2 + Tomcat 9）并验证通过`（初始化阶段）。

### 记录 4｜工具类与 DAO 层编写
- **日期 / 工具**：2026-11-03 ／ DeepSeek
- **我的提问（摘要）**：用原生 JDBC 写 `DBUtil` 连接管理，以及联表查询成绩（返回含学号、姓名、班级、科目名的 GradeVO）的 DAO 写法，要求防止资源泄露和 SQL 注入。
- **AI 输出要点**：`DBUtil` 读取 `db.properties` 获取连接；DAO 全部使用 `PreparedStatement` 参数化，查询成绩用 `t_grade` 关联 `t_user`、`t_subject` 的联表 SQL 并逐行映射成 `GradeVO`。
- **我的判断与修改**：
  - 把数据库连接信息外置到 `db.properties`，`.gitignore` 排除它，仓库只保留 `db.properties.example`；
  - 检查每个 DAO 方法的连接/语句/结果集关闭，补上异常分支的资源释放；
  - 参考 `StringUtil` 做参数判空，避免拼接空条件导致 SQL 语义错误。
- **对应文件**：`src/main/java/com/score/util/DBUtil.java`、`dao/GradeDaoImpl.java`、`dao/UserDaoImpl.java` 等。

### 记录 5｜Servlet 业务校验（录入 / 修改 / 删除）
- **日期 / 工具**：2026-11-03 ／ 豆包
- **我的提问（摘要）**：录入成绩时后端需要做哪些校验？重复录入怎么拦截才可靠？删除为什么建议用 POST？
- **AI 输出要点**：非空校验、分数 0~100 区间校验、学生存在性校验、同学生同科目同学期重复校验；重复拦截“应用层查询 + 数据库唯一键”双保险；GET 可被链接直接触发，删除应只接受 POST。
- **我的判断与修改**：采纳全部校验点，在 `ScoreAddServlet / ScoreUpdateServlet / ScoreDeleteServlet` 中落地；删除按钮放进表单以 POST 提交并加 confirm 二次确认；校验失败回到原页面带中文错误提示。
- **对应提交**：`fix(web): 静态资源本地化，删除成绩改为 POST 提交`。

### 记录 6｜会话安全与越权防护
- **日期 / 工具**：2026-12-01 ／ 豆包
- **我的提问（摘要）**：登录成功后怎样防止会话固定攻击？学生端查成绩如何保证看不到别人数据？
- **AI 输出要点**：登录成功后在原 Session 上调用 `request.changeSessionId()` 换发 Session ID；用户身份放 Session，退出调用 `invalidate()`；学生查询成绩的后端 SQL 必须用 Session 中的学号拼接 WHERE，绝不读取前端传来的学号参数。
- **我的判断与修改**：在 `LoginServlet` 登录成功分支加入 `request.changeSessionId()`；`ScoreQueryServlet` 中学生端查询一律取 Session 里的 `loginUser` 学号，并测试手动改请求参数无效。
- **对应提交**：`fix(security): 登录成功后换发 Session ID，防会话固定攻击`。

### 记录 7｜页面与前端资源本地化（JSTL + Bootstrap）
- **日期 / 工具**：2026-11-03 ／ DeepSeek
- **我的提问（摘要）**：JSP 页面用 JSTL 渲染成绩表、低分标红怎么写比较简洁？Bootstrap 用 CDN 教室断网打不开怎么办？
- **AI 输出要点**：用 `<c:forEach>` 遍历列表、`<c:if test="${g.score < 60}">` 加标红样式、用 `<c:out>` 转义输出防 XSS；Bootstrap/ECharts 下载后放 `static/vendor/` 本地引用。
- **我的判断与修改**：采纳并统一样式；把 bootstrap、echarts 静态文件本地化到 `src/main/webapp/static/vendor/`，页面不再依赖外网 CDN；`<c:out>` 转义在评审整改中补齐到用户输入回显点（见记录 16）。
- **对应文件**：`src/main/webapp/scoreList.jsp`、`scoreStat.jsp`、`myScore.jsp`、`logList.jsp` 等。

### 记录 8｜统计分析模块与 ECharts 图表
- **日期 / 工具**：2026-11-03 ／ 豆包
- **我的提问（摘要）**：统计分析页要展示平均分、及格率、优秀率、最高最低分和分数段分布柱状图，统计口径和写法给个参考。
- **AI 输出要点**：及格线 ≥60、优秀线 ≥85；用 SQL 聚合或 Java 遍历计算平均分/及格率/优秀率；分数段分四段统计后通过 JSP 输出数据给 ECharts 初始化柱状图。
- **我的判断与修改**：统计逻辑放在 `ScoreStatServlet` 服务端统一计算后再转发 `scoreStat.jsp` 渲染，避免前端重复计算；用 `sql/init.sql` 的 45 条样本数据手工核对统计结果一致。
- **对应文件**：`src/main/java/com/score/servlet/ScoreStatServlet.java`、`src/main/webapp/scoreStat.jsp`、`src/main/webapp/static/vendor/echarts.min.js`。

### 记录 9｜Excel 批量导入导出（Apache POI）
- **日期 / 工具**：2026-11-03 ／ DeepSeek
- **我的提问（摘要）**：用 Apache POI 5.2.5 实现 xlsx 成绩导入导出：模板列为学号、科目名称、学期、分数，要求逐行校验并汇总成功/失败条数，单元格类型不同怎么处理？
- **AI 输出要点**：`XSSFWorkbook` 读工作簿、逐行读取并用 `DataFormatter` 统一转成字符串再解析；逐行校验学号/科目是否存在、分数是否 0~100；导出用 `XSSFWorkbook` 写表头与数据行并设置响应头 `Content-Disposition` 供下载。
- **我的判断与修改**：把通用读写抽到 `ExcelUtil`；导入遇到非法行记录失败原因并继续处理后续行，最后返回成功条数与失败条数；导出“当前筛选结果”而不是全表。
- **对应文件**：`src/main/java/com/score/util/ExcelUtil.java`、`ScoreImportServlet.java`、`ScoreExportServlet.java`。

### 记录 10｜部署加固、健康检查与一键脚本（实验五 / 实验七）
- **日期 / 工具**：2026-12-01 ／ 豆包
- **我的提问（摘要）**：要交课程设计，想让老师或同学换台电脑也能按步骤部署起来：部署文档怎么写、有没有办法一键判断部署成功、启动脚本怎么写？
- **AI 输出要点**：部署文档按“装环境 → 建库 → 改配置 → 打包 → 部署 → 验证 → 常见故障”组织；可加一个 `/health` 端点返回 JSON 状态码，脚本用 `Invoke-WebRequest` 判断状态码即可；PowerShell 启停脚本用 `Start-Process` / 按端口/进程停止 Tomcat。
- **我的判断与修改**：编写 `HealthServlet`（`@WebServlet("/health")`，返回 JSON，含最小 JSON 转义）；`deploy/start.ps1`、`deploy/stop.ps1` 写成一键脚本并实测启动、停止、健康检查全流程；整理 `DEPLOY.md` 的故障分支（端口占用、`jakarta` 混用、数据库连不上等）。
- **对应提交**：`feat(deploy): 配置外置 + /health 健康检查 + 一键启动脚本 + 故障分支文档`。

### 记录 11｜README 与文档整理（实验八：GitHub 最终提交）
- **日期 / 工具**：2026-12-01 ／ 豆包
- **我的提问（摘要）**：帮我检查 README 结构是否完整（项目简介、技术栈、功能、目录结构、快速开始），并校对文档里的错别字与步骤遗漏。
- **AI 输出要点**：按“简介 → 技术栈表 → 核心功能 → 目录结构 → 快速开始 → 说明”组织 README，并提醒把 `db.properties` 排除在仓库外。
- **我的判断与修改**：采纳结构建议，补充“按 Java EE 8 基线实现、Tomcat 9 与 Tomcat 11 版本差异”的说明；核对每个步骤在本机实际跑通。
- **对应提交**：`docs: 新增README与DEPLOY部署手册`、`docs: 新增实验一至实验八报告（24110741065 王强旭）`。

### 记录 12｜仓库规范与课设平台维护
- **日期 / 工具**：2026-12-28 ／ 豆包
- **我的提问（摘要）**：课程设计平台要求仓库名 `javaee-cd-年份-学号-姓名拼音`、仓库公开，怎么改名？平台里的仓库地址和个人访问令牌怎么填？
- **AI 输出要点**：GitHub 仓库 Settings → General → Repository name 改名后旧地址自动重定向；课设平台只填 GitHub 地址与 GitHub Token，Gitee 栏留空；仓库需 Public。
- **我的判断与修改**：将仓库 `GradeManagement` 改名为 `javaee-cd-2026-24110741065-wangqiangxu` 并设为公开；平台地址填仓库首页、仅配置 GitHub 令牌；补充仓库缺失的 `AI_LOG.md` 与需求文档并推送。
- **对应提交**：`d80c320 docs: 新增 AI_LOG 与需求文档`。

### 记录 13｜对照评分要点自查与整改方案选择
- **日期 / 工具**：2026-12-28 ／ 豆包
- **我的提问（摘要）**：对照四份课设文件（教学计划、考核大纲、考核内容及评分要点、设计方案）逐项检查仓库，列出失分点并比较“复制副本改代码+同步文档”与“只改文档”两个方案。
- **AI 输出要点**：缺 `docs/测试`、`docs/过程` 与接口/架构/数据库文档；旧设计文档与代码不一致（Filter、密码、事务等）；只有 master 分支、提交时间集中；给出方案一（副本 `GradeManagement-v1.0` 上以 dev + feature 分支改代码并同步文档，估分 78~86）与方案二（仅改文档，估分 65~75）的对比。
- **我的判断与修改**：选择方案一；明确原实验报告 docx 不改动、不伪造提交历史，功能与文档演进在设计文档统一说明。
- **对应产出**：`docs/过程/整改台账.md`。

### 记录 14｜整改：过滤器、密码哈希、导入事务
- **日期 / 工具**：2026-12-28 ／ 豆包（代码实现建议）+ 本机实测（PowerShell / openpyxl）
- **我的提问（摘要）**：按方案一实现三个 feature：统一过滤器链（编码/登录/权限）、加盐 SHA-256 密码哈希（兼容旧明文自动升级）、批量导入单连接事务并在异常时整体回滚。
- **AI 输出要点**：`EncodingFilter/LoginFilter/AuthFilter` 及 `web.xml` 注册顺序；`PasswordUtil` 生成 `sha256$盐$哈希`，`UserService.login` 命中旧明文自动升级，`init.sql` 中 `password` 列改 `VARCHAR(120)`；`GradeDao` 增加带 `Connection` 的 `insert` 重载，`GradeService.importGrades` 单连接事务 + `seenInFile` 文件内重复拦截。
- **我的判断与修改**：逐个 feature 分支实现 → `mvn package` → `deploy/start.ps1` 部署 → HTTP 回归与两个导入夹具实测（回滚用例成功 0 失败 2、库仍 45 条；混合用例成功 3 失败 6、库 45→48）→ 提 PR 合并 `dev`；旧库列宽不足导致自动升级失败的问题写入 README/DEPLOY 迁移说明。
- **对应提交**：PR #1 `feature/filters`（`df54a0b`）、PR #2 `feature/pwd-hash`、PR #3 `feature/import-tx`（`d8be48a`），标签 `v0.5`。

### 记录 15｜整改：文档体系重建与测试证据
- **日期 / 工具**：2026-12-28 ／ 豆包 + 本机实测
- **我的提问（摘要）**：删除与代码不一致的旧设计文档，按评分要点重建 docs 目录，并补充真实测试记录与安全自查。
- **AI 输出要点**：目录调整为 `docs/需求`、`docs/设计`、`docs/测试`、`docs/过程`；编写架构设计说明书、数据库设计说明书、接口清单、测试用例与测试报告、安全自查表、整改台账；需求文档升级 v0.2 补用例图与 FR-34~38；README 增补安全特性、文档索引、测试账号与 AI 声明。
- **我的判断与修改**：逐份核对文档与 `web.xml`、`sql/init.sql`、Servlet 参数/错误提示一致；测试报告只记录真实执行过的 24 条用例，未执行项如实列入“未覆盖项”。
- **对应提交**：`feature/docs-align`（PR #4）。

### 记录 16｜整改：JSP 输出转义修复（反射型 XSS）
- **日期 / 工具**：2026-12-28 ／ 豆包（自查发现）+ 本机实测
- **我的提问（摘要）**：安全自查时发现 `error.jsp` 直接输出 `${param.msg}` 等用户输入，是否存在 XSS，如何以最小改动修复？
- **AI 输出要点**：`param.*`、`msg`、`errorMsg` 等回显点改用 `<c:out>` 转义；属性内的回显统一用 `<c:out value='${...}'/>`。
- **我的判断与修改**：修改 `error.jsp`、`login.jsp`、`scoreList.jsp`、`logList.jsp` 四处，重新打包部署后实测 `<script>` 载荷以 HTML 实体输出、正常页面 200；表格业务字段的原生 EL 输出作为残余风险写入安全自查表。
- **对应提交**：随 `feature/docs-align` 合并（PR #4）。

### 记录 17｜第二轮评审整改：文档 FR 映射、日志种子数据与权限专项回归
- **日期 / 工具**：2026-12-30 ／ 豆包（文档修订与测试建议）+ 本机实测（PowerShell HttpClient 回归、MySQL 临时库校验）
- **我的提问（摘要）**：按平台第二轮评审意见补齐需求权限 FR 映射、`ScoreDeleteServlet` 等控制层职责说明、`ScoreQueryServlet` 参数说明、操作日志种子数据、`AuthFilter` 权限校验测试案例，并规范本轮提交信息与 PR 描述。
- **AI 输出要点**：需求规格说明书升 v0.4 增加权限矩阵 FR 列与 3.1.1 角色权限说明；架构设计说明书升 v1.2 增加 10 个 Servlet 职责表；接口清单升 v1.2 将 2.2 节参数改为参数表并注明不接收 `teacherId`（以代码为准）；`sql/init.sql` 日志种子扩为 6 条覆盖六类操作；测试报告升 v1.1 增加 TC-25~TC-29 与 3.1 节路径覆盖矩阵；安全自查表、数据库设计说明书、README、整改台账同步更新。
- **我的判断与修改**：未照搬评审建议中“teacherId 参数”的写法（代码中无此参数，教师身份取自 Session），按实际实现写入并说明原因；用关闭自动重定向的 `HttpClient` 实测 17 个匿名请求、14 个学生越权请求、教师访问学生页、越权 POST 后数据库行数及登出后旧 Cookie 复访，结果全部符合预期后写入测试报告；`init.sql` 在临时库跑通后已删除临时库，未改动现有测试库数据。
- **对应提交**：`docs/review-v2` 分支系列提交，PR #8。

---

## 二、未采纳的 AI 建议及原因

| AI 建议 | 当时处理 | 现状 / 替代做法 |
| --- | --- | --- |
| 引入 Spring / MyBatis 等框架简化开发 | 未采纳：课程基线要求只用 Servlet + JSP + JDBC 手写 MVC | 维持纯 Servlet + 原生 JDBC 手写分层 |
| 密码使用 BCrypt / Argon2 加密存储 | 初版未采纳（教学测试口令需为 `123456`）；整改时采纳“加盐哈希”思路 | 已用 `PasswordUtil` 加盐 SHA-256 存库（登录口令仍为 `123456`）；BCrypt/Argon2 列为后续改进 |
| 使用 Druid 连接池 | 未采纳：增加额外依赖，课程设计场景数据量小、直连即可 | `DBUtil` 通过外置配置直连 MySQL 8 |
| 批量导入中途失败时“回滚整个事务” | 初版未采纳：当时按“逐行校验、跳过错误行并统计成功/失败”实现 | 整改后折中方案：校验失败行跳过计数；**通过校验的行**同一事务写入，数据库异常整体回滚（PR #3） |
| 用 CDN 加载 Bootstrap / ECharts | 未采纳：教室网络不稳定时页面样式和图表会丢失 | 静态资源本地化到 `static/vendor/` |

---

## 三、声明

本人承诺本日志如实记录了课程设计中使用 AI 工具的过程。AI 生成的任何代码均经过本人阅读、修改，并在本机（Windows + JDK 11 编译 / Tomcat 9.0.98 + MySQL 8.0 + Maven 3.9）实际运行验证后才提交到仓库；实验报告中的截图、数据与结论均来自本人真实操作与运行结果。

签名：王强旭　　日期：2026-12-28