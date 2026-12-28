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

/**
 * 登录过滤器（过滤器链第 2 位）
 *
 * <p>统一拦截未登录访问：除登录页/登录接口、健康检查、静态资源与错误页外，
 * 其余请求一律要求 Session 中存在 loginUser，否则重定向到登录页。</p>
 *
 * <p>白名单只放明确公开的路径，未列出的路径默认需要登录（安全默认值）。</p>
 */
public class LoginFilter implements Filter {

    /** 无需登录即可访问的精确路径（相对于应用上下文） */
    private static final String[] PUBLIC_PATHS = {
            "/", "/login", "/login.jsp", "/health", "/error.jsp", "/favicon.ico"
    };

    /** 无需登录即可访问的路径前缀（静态资源） */
    private static final String[] PUBLIC_PREFIXES = {
            "/static/"
    };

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
        if (isPublic(path)) {
            chain.doFilter(req, resp);
            return;
        }

        HttpSession session = request.getSession(false);
        User loginUser = session == null ? null : (User) session.getAttribute("loginUser");
        if (loginUser == null) {
            response.sendRedirect(request.getContextPath() + "/login");
            return;
        }
        chain.doFilter(req, resp);
    }

    /** 判断路径是否属于公开白名单 */
    private boolean isPublic(String path) {
        for (String p : PUBLIC_PATHS) {
            if (p.equals(path)) {
                return true;
            }
        }
        for (String prefix : PUBLIC_PREFIXES) {
            if (path.startsWith(prefix)) {
                return true;
            }
        }
        return false;
    }

    @Override
    public void destroy() {
        // 无需清理资源
    }
}