package com.score.filter;

import com.score.entity.User;

import javax.servlet.Filter;
import javax.servlet.FilterChain;
import javax.servlet.FilterConfig;
import javax.servlet.ServletException;
import javax.servlet.ServletRequest;
import javax.servlet.ServletResponse;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import java.io.IOException;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

/**
 * 角色权限过滤器（过滤器链第 3 位）
 *
 * <p>在登录过滤器之后执行：对教师专属路径与学生专属路径做角色校验，
 * 角色不符时统一转发到错误页并给出提示。</p>
 *
 * <p>受保护路径分三类：</p>
 * <ul>
 *   <li>教师专属：成绩增删改、导入、统计、操作日志页及其对应 JSP；</li>
 *   <li>学生专属：学生主页与“我的成绩”页；</li>
 *   <li>双角色共用（此处不拦截）：/scoreQuery（按角色分发）、/scoreExport（学生只导出本人）。</li>
 * </ul>
 */
public class AuthFilter implements Filter {

    /** 仅教师可访问的路径 */
    private static final Set<String> TEACHER_ONLY = new HashSet<>(Arrays.asList(
            "/teacherIndex.jsp", "/scoreList.jsp", "/scoreStat.jsp", "/logList.jsp",
            "/scoreAdd", "/scoreUpdate", "/scoreDelete", "/scoreImport", "/scoreStat", "/logQuery"
    ));

    /** 仅学生可访问的路径 */
    private static final Set<String> STUDENT_ONLY = new HashSet<>(Arrays.asList(
            "/studentIndex.jsp", "/myScore.jsp"
    ));

    @Override
    public void init(FilterConfig filterConfig) {
        // 无需初始化参数
    }

    @Override
    public void doFilter(ServletRequest req, ServletResponse resp, FilterChain chain)
            throws IOException, ServletException {
        HttpServletRequest request = (HttpServletRequest) req;
        HttpServletResponse response = (HttpServletResponse) resp;

        String path = request.getRequestURI().substring(request.getContextPath().length());
        if (path.isEmpty()) {
            path = "/";
        }

        boolean teacherOnly = TEACHER_ONLY.contains(path);
        boolean studentOnly = STUDENT_ONLY.contains(path);
        if (!teacherOnly && !studentOnly) {
            chain.doFilter(req, resp);
            return;
        }

        // 登录过滤器已保证有 loginUser；这里再取一次作为兜底
        HttpSession session = request.getSession(false);
        User loginUser = session == null ? null : (User) session.getAttribute("loginUser");
        if (loginUser == null) {
            response.sendRedirect(request.getContextPath() + "/login");
            return;
        }

        String role = loginUser.getRole();
        if ((teacherOnly && !"teacher".equals(role)) || (studentOnly && !"student".equals(role))) {
            request.setAttribute("msg", "您无权访问该页面");
            request.getRequestDispatcher("/error.jsp").forward(request, response);
            return;
        }
        chain.doFilter(req, resp);
    }

    @Override
    public void destroy() {
        // 无需清理资源
    }
}