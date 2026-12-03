import { createContext, useCallback, useContext, useEffect, useMemo, useState } from 'react';
import { authApi } from '../api/authApi.js';

const AuthContext = createContext(null);

export function AuthProvider({ children }) {
  const [user, setUser] = useState(null);
  const [initializing, setInitializing] = useState(true);
  // Thông báo cho trang đăng nhập khi phiên kết thúc: { type, title, text } (đổi mật khẩu, bị khóa, đổi quyền).
  const [sessionNotice, setSessionNotice] = useState(null);

  const refresh = useCallback(async () => {
    try {
      const data = await authApi.me();
      const current = data.authenticated ? data.user : null;
      setUser(current);
      return current;
    } catch {
      setUser(null);
      return null;
    }
  }, []);

  useEffect(() => {
    let active = true;
    (async () => {
      try {
        await authApi.csrf();
      } catch {
        // backend chưa chạy: vẫn cho hiển thị giao diện khách
      }
      await refresh();
      if (active) setInitializing(false);
    })();
    return () => {
      active = false;
    };
  }, [refresh]);

  useEffect(() => {
    const handleUnauthorized = (event) => {
      const code = event.detail?.code;
      if (code === 'PASSWORD_CHANGED' || code === 'SESSION_REVOKED') {
        setSessionNotice({ type: 'warning', title: 'Phiên đăng nhập đã kết thúc', text: event.detail.message });
      }
      setUser(null);
    };
    window.addEventListener('auth:unauthorized', handleUnauthorized);
    return () => window.removeEventListener('auth:unauthorized', handleUnauthorized);
  }, []);

  const login = useCallback(async (username, password) => {
    const data = await authApi.login(username, password);
    setSessionNotice(null);
    setUser(data.user);
    return data.user;
  }, []);

  const logout = useCallback(async ({ strict = false } = {}) => {
    try {
      await authApi.logout();
    } catch (error) {
      if (strict) throw error;
      // vẫn xóa trạng thái phía client nếu server lỗi
    }
    try {
      await authApi.csrf();
    } catch {
      // bỏ qua
    }
    setSessionNotice(null);
    setUser(null);
  }, []);

  // Server đã hủy phiên (ví dụ sau khi đổi mật khẩu): lấy CSRF mới rồi chuyển về trang đăng nhập kèm thông báo.
  const endSession = useCallback(async (notice) => {
    try {
      await authApi.csrf();
    } catch {
      // bỏ qua
    }
    setSessionNotice(notice);
    setUser(null);
  }, []);

  const register = useCallback((payload) => authApi.register(payload), []);

  const value = useMemo(
    () => ({
      user,
      initializing,
      isAuthenticated: Boolean(user),
      login,
      logout,
      register,
      refresh,
      sessionNotice,
      endSession,
    }),
    [user, initializing, login, logout, register, refresh, sessionNotice, endSession],
  );

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth() {
  const context = useContext(AuthContext);
  if (!context) {
    throw new Error('useAuth phải được dùng bên trong AuthProvider');
  }
  return context;
}
