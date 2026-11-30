package vn.edu.iuh.fit.thunderfood.config;

import jakarta.servlet.http.HttpSession;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Base64;

/**
 * Dấu mật khẩu của phiên đăng nhập (F05).
 * Lúc đăng nhập, phiên lưu dấu SHA-256 của mã băm mật khẩu hiện tại (không lưu mã băm).
 * Khi mật khẩu đổi, mã băm trong DB đổi nên dấu không khớp và LiveAccountFilter thu hồi phiên cũ.
 */
public final class SessionPasswordStamp {
    public static final String ATTRIBUTE = SessionPasswordStamp.class.getName();

    private SessionPasswordStamp() {
    }

    public static String of(String passwordHash) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(String.valueOf(passwordHash).getBytes(StandardCharsets.UTF_8));
            return Base64.getEncoder().encodeToString(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("JVM không hỗ trợ SHA-256", e);
        }
    }

    public static void store(HttpSession session, String passwordHash) {
        session.setAttribute(ATTRIBUTE, of(passwordHash));
    }

    /** true khi phiên được tạo trước lần đổi mật khẩu gần nhất. Phiên chưa có dấu được gắn dấu hiện tại. */
    public static boolean isOutdated(HttpSession session, String passwordHash) {
        String current = of(passwordHash);
        Object saved = session.getAttribute(ATTRIBUTE);
        if (!(saved instanceof String stamp)) {
            session.setAttribute(ATTRIBUTE, current);
            return false;
        }
        return !MessageDigest.isEqual(stamp.getBytes(StandardCharsets.UTF_8), current.getBytes(StandardCharsets.UTF_8));
    }
}
