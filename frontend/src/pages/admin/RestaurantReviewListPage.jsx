import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { adminApi } from '../../api/adminApi.js';
import { Search, Pager, Head, DataState, RowActions } from './AdminShared.jsx';
import { getErrorMessage } from '../../api/baseApi.js';
import { formatDateTime } from '../../utils/restaurantUtils.js';
import Alert from '../../components/Alert.jsx';
import StatusLabel from '../../components/StatusLabel.jsx';
import Icon from '../../components/Icon.jsx';

const TABS = [
  { status: 'PENDING', label: 'Chờ duyệt' },
  { status: 'APPROVED', label: 'Đã duyệt' },
  { status: 'REJECTED', label: 'Bị từ chối' },
  { status: 'LOCKED', label: 'Đã khóa' },
];

export default function RestaurantReviewListPage() {
  const [status, setStatus] = useState('PENDING');
  const [items, setItems] = useState(null);
  const [error, setError] = useState('');
  const [reloadToken, setReloadToken] = useState(0);
  const [q, setQ] = useState('');
  const [page, setPage] = useState(0);
  const [total, setTotal] = useState(0);

  useEffect(() => {
    let active = true;
    setItems(null);
    setError('');
    adminApi
      .get('/restaurant-reviews', { status, q, page })
      .then((data) => {
        if (active) {
          setItems(data.items);
          setTotal(data.total);
        }
      })
      .catch((err) => {
        if (active) setError(getErrorMessage(err, 'Không tải được danh sách hồ sơ.'));
      });
    return () => {
      active = false;
    };
  }, [status, q, page, reloadToken]);

  return (
    <div className="admin-page">
      <Head title="Duyệt nhà hàng" description="Kiểm tra hồ sơ đăng ký trước khi cho quán hoạt động." />
      <section className="admin-panel">
        <div className="tabs" aria-label="Lọc trạng thái hồ sơ">
          {TABS.map((tab) => (
            <button
              key={tab.status}
              type="button"
              aria-pressed={status === tab.status}
              className={'tabs__item' + (status === tab.status ? ' is-active' : '')}
              onClick={() => {
                setStatus(tab.status);
                setPage(0);
              }}
            >
              {tab.label}
            </button>
          ))}
        </div>
        <Search
          value={q}
          label="Tên quán / chủ quán / email"
          onChange={(value) => {
            setQ(value);
            setPage(0);
          }}
        />
      </section>
      {error && (
        <div>
          <Alert type="error">{error}</Alert>
          <button
            type="button"
            className="btn btn--outline btn--sm"
            onClick={() => setReloadToken((value) => value + 1)}
          >
            Thử lại
          </button>
        </div>
      )}
      {!items && !error && <DataState resource={{ loading: true }} />}
      {items && items.length === 0 && (
        <div className="empty-state">
          <Icon name="shield" size={34} />
          <strong>Không có hồ sơ trong mục này</strong>
          <p>Hồ sơ mới sẽ xuất hiện khi đối tác gửi đăng ký.</p>
        </div>
      )}
      {items && items.length > 0 && (
        <div className="tf-admin-table-wrap">
          <table className="tf-admin-table">
            <caption className="tf-visually-hidden">Hồ sơ nhà hàng</caption>
            <thead>
              <tr>
                <th scope="col">Quán</th>
                <th scope="col">Chủ quán</th>
                <th scope="col">Gửi lúc</th>
                <th scope="col">Trạng thái</th>
                <th scope="col">Thao tác</th>
              </tr>
            </thead>
            <tbody>
              {items.map((item) => (
                <tr key={item.id}>
                  <td>
                    <strong>{item.restaurantName || 'Nhà hàng'}</strong>
                    <small>{item.address}</small>
                  </td>
                  <td>
                    {item.ownerName}
                    <small>{item.ownerEmail}</small>
                  </td>
                  <td>{formatDateTime(item.submittedAt)}</td>
                  <td>
                    <StatusLabel status={item.status} />
                  </td>
                  <td>
                    <RowActions label={`Thao tác với ${item.restaurantName || 'nhà hàng'}`}>
                      <Link to={'/admin/restaurants/' + item.id}>
                        {item.status === 'PENDING' ? 'Xem & duyệt' : 'Xem'}
                      </Link>
                    </RowActions>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
      {items && <Pager page={page} total={total} onChange={setPage} />}
    </div>
  );
}
