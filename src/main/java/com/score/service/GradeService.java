package com.score.service;

import com.score.dao.GradeDao;
import com.score.dao.GradeDaoImpl;
import com.score.entity.Grade;
import com.score.entity.GradeVO;
import com.score.entity.Subject;
import com.score.entity.User;
import com.score.util.DBUtil;
import com.score.util.ExcelUtil;
import com.score.util.StringUtil;

import java.io.InputStream;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 成绩业务层：业务校验（0~100、非空、重复拦截）+ 调用 DAO + 记录操作日志
 */
public class GradeService {

    private final GradeDao gradeDao = new GradeDaoImpl();
    private final OperationLogService logService = new OperationLogService();
    private final UserService userService = new UserService();
    private final SubjectService subjectService = new SubjectService();

    /** 新增成绩。返回 null 表示成功，否则返回错误提示信息 */
    public String addGrade(Grade grade, User operator) {
        String error = validate(grade);
        if (error != null) {
            return error;
        }
        // 学号必须是系统中已存在的账号，否则外键约束失败会变成服务器异常（FR-10）
        if (userService.findByUsername(grade.getStudentNo()) == null) {
            return "学号不存在";
        }
        // 重复拦截：同一学生同科同学期不允许重复录入
        if (gradeDao.exists(grade.getStudentNo(), grade.getSubjectId(), grade.getSemester())) {
            return "该学生该科目该学期已有成绩，请勿重复录入";
        }
        int rows = gradeDao.insert(grade);
        if (rows > 0) {
            logService.addLog(operator.getUsername(), "ADD",
                    "录入成绩：学号 " + grade.getStudentNo() + "，科目ID " + grade.getSubjectId()
                            + "，分数 " + grade.getScore() + "，学期 " + grade.getSemester());
            return null;
        }
        return "成绩录入失败";
    }

    /** 修改成绩。返回 null 表示成功，否则返回错误提示信息 */
    public String updateGrade(Grade grade, User operator) {
        if (grade == null || grade.getId() == null) {
            return "参数错误";
        }
        if (grade.getScore() == null || grade.getScore() < 0 || grade.getScore() > 100) {
            return "分数必须在 0~100 之间";
        }
        if (gradeDao.findById(grade.getId()) == null) {
            return "成绩记录不存在";
        }
        int rows = gradeDao.update(grade);
        if (rows > 0) {
            logService.addLog(operator.getUsername(), "MODIFY",
                    "修改成绩：ID " + grade.getId() + "，分数改为 " + grade.getScore());
            return null;
        }
        return "成绩修改失败";
    }

    /** 删除成绩。返回 null 表示成功，否则返回错误提示信息 */
    public String deleteGrade(int id, User operator) {
        // 先判断记录是否存在，区分“记录不存在”和“删除失败”（FR-16）
        if (gradeDao.findById(id) == null) {
            return "成绩记录不存在";
        }
        int rows = gradeDao.delete(id);
        if (rows > 0) {
            logService.addLog(operator.getUsername(), "DELETE", "删除成绩：ID " + id);
            return null;
        }
        return "成绩删除失败";
    }

    /**
     * 查询/导出的分数区间校验：两端都必须在 0~100 之间，且下限不得大于上限。
     *
     * @return null 表示区间合法（两端都未填写也视为合法），否则返回中文提示语
     */
    public String validateScoreRange(Double minScore, Double maxScore) {
        if (isInvalidScore(minScore)) {
            return "最低分必须在 0~100 之间";
        }
        if (isInvalidScore(maxScore)) {
            return "最高分必须在 0~100 之间";
        }
        if (minScore != null && maxScore != null && minScore > maxScore) {
            return "最低分不能大于最高分";
        }
        return null;
    }

    /** 分数是否不合法：非有限数（NaN/Infinity）或超出 0~100 */
    private boolean isInvalidScore(Double score) {
        return score != null && (score.isNaN() || score.isInfinite() || score < 0 || score > 100);
    }

    /** 业务校验：非空 + 分数 0~100 */
    private String validate(Grade grade) {
        if (grade == null) {
            return "参数错误";
        }
        if (StringUtil.isEmpty(grade.getStudentNo())) {
            return "学号不能为空";
        }
        if (grade.getSubjectId() == null) {
            return "请选择科目";
        }
        if (StringUtil.isEmpty(grade.getSemester())) {
            return "请选择学期";
        }
        if (grade.getScore() == null) {
            return "请输入分数";
        }
        if (grade.getScore() < 0 || grade.getScore() > 100) {
            return "分数必须在 0~100 之间";
        }
        return null;
    }

    /** 教师端：多条件筛选查询成绩 */
    public List<GradeVO> queryGrades(String studentNo, String studentName, Integer subjectId,
                                     String semester, String className, Double minScore, Double maxScore) {
        return gradeDao.queryGrades(studentNo, studentName, subjectId, semester, className, minScore, maxScore);
    }

    /** 学生端：查询本人成绩 */
    public List<GradeVO> queryStudentGrades(String studentNo, String semester) {
        return gradeDao.queryByStudentNo(studentNo, semester);
    }

    /** 根据 ID 查询成绩（修改表单回显用） */
    public Grade findById(int id) {
        return gradeDao.findById(id);
    }

    /** 统计：平均分、及格率、优秀率、分数分布 */
    public Map<String, Object> getStatistics(Integer subjectId, String semester) {
        Map<String, Object> stats = new HashMap<>();
        stats.put("average", gradeDao.getAverageScore(subjectId, semester));
        stats.put("passRate", gradeDao.getPassRate(subjectId, semester));
        stats.put("excellentRate", gradeDao.getExcellentRate(subjectId, semester));
        stats.put("distribution", gradeDao.getScoreDistribution(subjectId, semester));
        return stats;
    }

    /** 查询所有学期（筛选下拉框用） */
    public List<String> findDistinctSemesters() {
        return gradeDao.findDistinctSemesters();
    }

    /**
     * 批量导入成绩（Excel）。
     *
     * <p>流程：逐行解析并校验（学号存在、科目匹配、分数 0~100、库内重复拦截、文件内重复行），
     * 校验不通过的行跳过并计入 fail；通过校验的行先收集到 pending，
     * 最后在<b>同一个连接、同一个事务</b>里一次性写入：全部成功才提交，
     * 出现数据库异常则整体回滚，保证“要么全部写入、要么一条不写”。</p>
     *
     * 返回结果集：success=成功条数，fail=失败条数，errors=逐条错误提示。
     */
    public Map<String, Object> importGrades(InputStream in, User operator) {
        Map<String, Object> result = new HashMap<>();
        List<String> errors = new ArrayList<>();
        int success = 0;
        int fail = 0;

        try {
            List<List<String>> rows = ExcelUtil.readFirstSheet(in);
            if (rows.size() <= 1) {
                errors.add("文件中没有数据行（请至少填写一行成绩）");
                result.put("success", success);
                result.put("fail", fail);
                result.put("errors", errors);
                return result;
            }

            // 科目名称/编码 -> ID 映射（导入时按名称或编码匹配科目）
            Map<String, Integer> subjectMap = new HashMap<>();
            for (Subject s : subjectService.findAll()) {
                if (StringUtil.isNotEmpty(s.getSubjectName())) {
                    subjectMap.put(s.getSubjectName().trim(), s.getId());
                }
                if (StringUtil.isNotEmpty(s.getSubjectCode())) {
                    subjectMap.put(s.getSubjectCode().trim(), s.getId());
                }
            }

            // 通过校验、等待事务写入的成绩；seenInFile 用于拦截同一个 Excel 内的重复行
            List<Grade> pending = new ArrayList<>();
            Set<String> seenInFile = new HashSet<>();

            // 第 0 行为表头，从第 1 行开始解析数据
            for (int i = 1; i < rows.size(); i++) {
                int rowNo = i + 1; // Excel 中的实际行号
                List<String> cells = rows.get(i);
                String studentNo = getCell(cells, 0);
                String subjectName = getCell(cells, 1);
                String semester = getCell(cells, 2);
                String scoreStr = getCell(cells, 3);

                // 跳过整行为空的空白行
                if (StringUtil.isEmpty(studentNo) && StringUtil.isEmpty(subjectName)
                        && StringUtil.isEmpty(semester) && StringUtil.isEmpty(scoreStr)) {
                    continue;
                }
                if (StringUtil.isEmpty(studentNo)) {
                    fail++;
                    errors.add("第" + rowNo + "行：学号不能为空");
                    continue;
                }
                if (userService.findByUsername(studentNo) == null) {
                    fail++;
                    errors.add("第" + rowNo + "行：学号「" + studentNo + "」不存在");
                    continue;
                }
                Integer subjectId = subjectMap.get(subjectName);
                if (subjectId == null) {
                    fail++;
                    errors.add("第" + rowNo + "行：科目「" + subjectName + "」不存在");
                    continue;
                }
                Double score = StringUtil.toDouble(scoreStr);
                if (score == null) {
                    fail++;
                    errors.add("第" + rowNo + "行：分数「" + scoreStr + "」不是数字");
                    continue;
                }

                Grade grade = new Grade();
                grade.setStudentNo(studentNo);
                grade.setSubjectId(subjectId);
                grade.setScore(score);
                grade.setSemester(semester);

                // 复用新增时的业务校验与重复拦截
                String error = validate(grade);
                String key = grade.getStudentNo() + "|" + grade.getSubjectId() + "|" + grade.getSemester();
                if (error == null && seenInFile.contains(key)) {
                    error = "Excel 文件中该学生该科目该学期出现重复行";
                }
                if (error == null && gradeDao.exists(grade.getStudentNo(), grade.getSubjectId(), grade.getSemester())) {
                    error = "该学生该科目该学期已有成绩";
                }
                if (error != null) {
                    fail++;
                    errors.add("第" + rowNo + "行：" + error);
                    continue;
                }
                seenInFile.add(key);
                pending.add(grade);
            }

            // 事务写入：同一连接、同一事务；全部成功提交，异常整体回滚
            if (!pending.isEmpty()) {
                Connection conn = null;
                try {
                    conn = DBUtil.getConnection();
                    conn.setAutoCommit(false);
                    int inserted = 0;
                    for (Grade grade : pending) {
                        inserted += gradeDao.insert(conn, grade);
                    }
                    conn.commit();
                    success = inserted;
                } catch (SQLException ex) {
                    rollbackQuietly(conn);
                    ex.printStackTrace();
                    fail += pending.size();
                    errors.add("写入数据库失败，本次待写入的 " + pending.size() + " 行已全部回滚：" + ex.getMessage());
                } finally {
                    closeQuietly(conn);
                }
            }
        } catch (Exception e) {
            e.printStackTrace();
            errors.add("读取 Excel 文件失败，请确认上传的是 .xlsx 文件且格式正确");
        }

        result.put("success", success);
        result.put("fail", fail);
        result.put("errors", errors);

        // 记录一条 IMPORT 汇总日志
        logService.addLog(operator.getUsername(), "IMPORT",
                "批量导入成绩：成功 " + success + " 条，失败 " + fail + " 条");
        return result;
    }

    /** 回滚事务并吞掉回滚异常，保证原始异常能继续向上报告 */
    private void rollbackQuietly(Connection conn) {
        if (conn != null) {
            try {
                conn.rollback();
            } catch (SQLException e) {
                e.printStackTrace();
            }
        }
    }

    /** 恢复自动提交并关闭连接 */
    private void closeQuietly(Connection conn) {
        if (conn != null) {
            try {
                conn.setAutoCommit(true);
            } catch (SQLException e) {
                e.printStackTrace();
            }
            try {
                conn.close();
            } catch (SQLException e) {
                e.printStackTrace();
            }
        }
    }

    /** 取一行中的第 index 列，越界或为 null 返回空串 */
    private String getCell(List<String> cells, int index) {
        return (cells != null && index < cells.size() && cells.get(index) != null) ? cells.get(index) : "";
    }
}
