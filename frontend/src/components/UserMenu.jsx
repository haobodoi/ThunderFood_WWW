import { useEffect, useRef, useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { useAuth } from '../context/AuthContext.jsx';
import { ROLE_LABEL, homePathFor } from '../utils/roleUtils.js';
import Icon from './Icon.jsx';
import UserAvatar from './UserAvatar.jsx';

export default function UserMenu() {
  const { user, logout } = useAuth();
  const navigate = useNavigate();
  const [open, setOpen] = useState(false);
  const ref = useRef(null);
  const roleIcon = user.role === 'ADMIN' ? 'shield' : user.role === 'RESTAURANT_PARTNER' ? 'store' : 'user';

  useEffect(() => {
    if (!open) return undefined;
    const handleClick = (event) => {
      if (ref.current && !ref.current.contains(event.target)) setOpen(false);
    };
    const handleKey = (event) => {
      if (event.key === 'Escape') setOpen(false);
    };
    document.addEventListener('mousedown', handleClick);
    document.addEventListener('keydown', handleKey);
    return () => {
      document.removeEventListener('mousedown', handleClick);
      document.removeEventListener('keydown', handleKey);
    };
  }, [open]);

  const handleLogout = async () => {
    setOpen(false);
    await logout();
    navigate('/', { replace: true });
  };

  return (
    <div className="user-menu" ref={ref}>
      <button
        type="button"
        className="user-menu__trigger"
        onClick={() => setOpen((v) => !v)}
        aria-haspopup="menu"
        aria-expanded={open}
      >
        <UserAvatar name={user.fullName} url={user.avatarUrl} />
        <span className="user-menu__name">{user.fullName}</span>
        <Icon name="chevronDown" size={16} />
      </button>

      {open && (
        <div className="user-menu__dropdown" role="menu">
          <div className="user-menu__header">
            <strong>{user.fullName}</strong>
            <span>{user.email}</span>
            <span className="user-menu__role">
              <Icon name={roleIcon} size={14} />
              {ROLE_LABEL[user.role]}
            </span>
          </div>
          {user.role === 'CUSTOMER' ? (
            <>
              <Link to="/customer/profile" className="user-menu__item" role="menuitem" onClick={() => setOpen(false)}>
                <Icon name="user" size={18} />
                Thông tin tài khoản
              </Link>
              <Link to="/customer/orders" className="user-menu__item" role="menuitem" onClick={() => setOpen(false)}>
                <Icon name="shoppingBag" size={18} />
                Đơn hàng của tôi
              </Link>
              <Link to="/customer/reviews" className="user-menu__item" role="menuitem" onClick={() => setOpen(false)}>
                <Icon name="star" size={18} />
                Đánh giá của tôi
              </Link>
            </>
          ) : (
            <>
              <Link to={homePathFor(user)} className="user-menu__item" role="menuitem" onClick={() => setOpen(false)}>
                <Icon name="home" size={18} />
                Trang của tôi
              </Link>
              {user.role === 'RESTAURANT_PARTNER' && (
                <Link to="/partner/account" className="user-menu__item" role="menuitem" onClick={() => setOpen(false)}>
                  <Icon name="user" size={18} />
                  Cài đặt tài khoản
                </Link>
              )}
            </>
          )}
          <button
            type="button"
            className="user-menu__item user-menu__item--danger"
            role="menuitem"
            onClick={handleLogout}
          >
            <Icon name="logout" size={18} />
            Đăng xuất
          </button>
        </div>
      )}
    </div>
  );
}
