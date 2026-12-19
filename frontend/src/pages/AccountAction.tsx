import { Input } from '@/components/ui/input';
import { Button } from '@/components/ui/button';
import { useBrand } from '@/components/BrandProvider';
import { useState, type FormEvent } from 'react';
import { Link, useLocation } from 'react-router-dom';
import axiosClient from '@/api/axiosClient';
import { clearSession, currentToken } from '@/api/session';
import { getApiErrorMessage } from '@/lib/apiError';

const actions = {
  'verify-email': ['Xác minh email', 'Email đã được xác minh. Bạn có thể đặt vé ngay.'],
  'forgot-password': ['Gửi liên kết đặt lại mật khẩu', 'Nếu email đã đăng ký, bạn sẽ nhận được liên kết có hiệu lực trong 30 phút. Kiểm tra cả thư rác và đợi 60 giây trước khi gửi lại.'],
  'reset-password': ['Đặt lại mật khẩu', 'Đã đặt lại mật khẩu. Hãy đăng nhập bằng mật khẩu mới.'],
  'change-password': ['Đổi mật khẩu', 'Đã đổi mật khẩu và kết thúc các phiên cũ. Hãy đăng nhập lại.'],
};

export default function AccountAction({ action }: { action: keyof typeof actions }) {
  const brand = useBrand();
  const { pathname, hash } = useLocation();
  const [title, success] = actions[action];
  const token = new URLSearchParams(hash.slice(1)).get('token');
  const changing = action === 'change-password';
  const resetting = action === 'reset-password';
  const verifying = action === 'verify-email';
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);
  const [done, setDone] = useState(false);

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const values = new FormData(event.currentTarget);
    if (values.get('password') !== values.get('confirm')) {
      setError('Mật khẩu xác nhận chưa khớp.');
      return;
    }
    values.delete('confirm');
    setBusy(true);
    setError('');
    try {
      await axiosClient.post('/api/users/' + action, { ...Object.fromEntries(values), token: token ?? undefined });
      if (resetting || changing) clearSession();
      if (hash) window.history.replaceState(window.history.state, '', pathname);
      setDone(true);
    } catch (err) {
      setError(getApiErrorMessage(err, 'Không thể thực hiện yêu cầu. Hãy thử lại.'));
    } finally {
      setBusy(false);
    }
  }

  const input = 'mt-2 block w-full rounded-xl border border-slate-300 p-3 font-normal';
  return (
    <main className="min-h-screen bg-slate-50 px-5 py-16 text-slate-900">
      <div className="mx-auto max-w-md rounded-2xl bg-white p-7 shadow-sm">
        <Link to="/" className="font-bold text-violet-700">{brand.siteName}</Link>
        <h1 className="my-6 text-2xl font-bold">{title}</h1>
        {done ? <p role="status">{success}</p> :
          (resetting || verifying) && !token ? <p role="alert">Thiếu mã xác nhận. Hãy mở lại liên kết trong email.</p> :
          changing && !currentToken() ? <p>Hãy đăng nhập để đổi mật khẩu.</p> :
          <form className="grid gap-5 font-medium" onSubmit={submit}>
            {verifying && <p>Xác nhận địa chỉ nhận vé của bạn trên {brand.siteName}.</p>}
            {action === 'forgot-password' && <label>Email đã đăng ký
              <Input className={input} type="email" name="email" autoComplete="email" required />
            </label>}
            {changing && <label>Mật khẩu hiện tại
              <Input className={input} type="password" name="currentPassword" autoComplete="current-password" required />
            </label>}
            {(changing || resetting) && <>
              <label>Mật khẩu mới (ít nhất 6 ký tự)
                <Input className={input} name="password" type="password" autoComplete="new-password" minLength={6} maxLength={72} required />
              </label>
              <label>Xác nhận mật khẩu mới
                <Input className={input} name="confirm" type="password" autoComplete="new-password" required />
              </label>
            </>}
            {error && <p role="alert" className="text-red-700">{error}</p>}
            <Button variant="unstyled" size="auto" disabled={busy} className="rounded-xl bg-violet-700 p-3 font-bold text-white disabled:opacity-60">
              {busy ? 'Đang xử lý…' : title}
            </Button>
          </form>}
        <div className="mt-6 flex flex-wrap gap-4 text-violet-700">
          {resetting && !done && <Link to="/forgot-password">Yêu cầu liên kết mới</Link>}
          {verifying && !done && <Link to="/profile">Gửi lại từ hồ sơ</Link>}
          <Link to={currentToken() ? '/' : '/login'}>{currentToken() ? 'Trang chủ' : 'Đăng nhập'}</Link>
        </div>
      </div>
    </main>
  );
}
