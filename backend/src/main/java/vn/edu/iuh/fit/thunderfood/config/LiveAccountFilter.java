package vn.edu.iuh.fit.thunderfood.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;
import vn.edu.iuh.fit.thunderfood.dto.UserDetailsDto;
import vn.edu.iuh.fit.thunderfood.enums.AccountStatusEnum;
import vn.edu.iuh.fit.thunderfood.repository.UserRepository;

/**
 * Thu hồi phiên ngay khi tài khoản bị khóa, đổi vai trò hoặc đổi mật khẩu ở phiên khác.
 * Sau khi đổi mật khẩu, phiên đang thao tác bị AccountController kết thúc; các phiên khác bị thu hồi tại đây.
 */
public class LiveAccountFilter extends OncePerRequestFilter {
    private final UserRepository users;

    public LiveAccountFilter(UserRepository users) {
        this.users = users;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        var authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.getPrincipal() instanceof UserDetailsDto principal) {
            var user = users.findById(principal.getId());
            if (user.isEmpty()
                    || user.get().getAccountStatus() != AccountStatusEnum.ACTIVE
                    || !user.get().getRole().getRoleCode().equals(principal.getRoleCode())) {
                revoke(
                        request,
                        response,
                        "SESSION_REVOKED",
                        "Tài khoản hoặc quyền truy cập đã thay đổi. Vui lòng đăng nhập lại.");
                return;
            }
            var session = request.getSession(false);
            if (session != null
                    && SessionPasswordStamp.isOutdated(session, user.get().getPasswordHash())) {
                revoke(
                        request,
                        response,
                        "PASSWORD_CHANGED",
                        "Mật khẩu tài khoản đã được đổi. Vui lòng đăng nhập lại bằng mật khẩu mới.");
                return;
            }
        }
        if (request.getRequestURI().startsWith(request.getContextPath() + "/api/admin/")
                || request.getRequestURI().startsWith(request.getContextPath() + "/api/partner/statistics/"))
            response.setHeader("Cache-Control", "no-store");
        chain.doFilter(request, response);
    }

    private static void revoke(HttpServletRequest request, HttpServletResponse response, String code, String message)
            throws IOException {
        SecurityContextHolder.clearContext();
        var session = request.getSession(false);
        if (session != null) session.invalidate();
        response.setStatus(401);
        response.setContentType("application/json;charset=UTF-8");
        response.getWriter().write("{\"code\":\"" + code + "\",\"message\":\"" + message + "\"}");
    }
}
