import { Textarea } from '@/components/ui/textarea';
import { useEffect, useState } from 'react';
import { toast } from 'sonner';
import { brandImage, brandService, type Branding } from '@/api/brandService';
import { Button } from '@/components/ui/button';
import { Card, CardContent, CardHeader, CardTitle } from '@/components/ui/card';
import { Input } from '@/components/ui/input';
import { Label } from '@/components/ui/label';
import { Dialog, DialogContent, DialogDescription, DialogFooter, DialogHeader, DialogTitle } from '@/components/ui/dialog';
import { brandInk, contrastingText } from '@/lib/brand-colors';

const fields: Array<{ key: keyof Branding; label: string; type?: string }> = [
  { key: 'siteName', label: 'Tên hiển thị' }, { key: 'contactEmail', label: 'Email liên hệ', type: 'email' },
  { key: 'contactPhone', label: 'Số điện thoại' }, { key: 'address', label: 'Địa chỉ' },
  { key: 'facebookUrl', label: 'Facebook (HTTPS)', type: 'url' }, { key: 'instagramUrl', label: 'Instagram (HTTPS)', type: 'url' },
];
export default function BrandingSettings() {
  const [settings, setSettings] = useState<Branding | null>(null);
  const [error, setError] = useState(''); const [busy, setBusy] = useState(false);
  const [logo, setLogo] = useState<File | null>(null); const [favicon, setFavicon] = useState<File | null>(null);
  const [removeLogo, setRemoveLogo] = useState(false); const [removeFavicon, setRemoveFavicon] = useState(false);
  const [confirm, setConfirm] = useState(false);
  const [logoPreview, setLogoPreview] = useState(''); const [faviconPreview, setFaviconPreview] = useState('');
  useEffect(() => { let live = true; brandService.getAdmin().then(x => { if (live) setSettings(x); }).catch(() => { if (live) setError('Không tải được cài đặt thương hiệu.'); }); return () => { live = false; }; }, []);
  useEffect(() => { if (!logo) { setLogoPreview(''); return; } const url = URL.createObjectURL(logo); setLogoPreview(url); return () => URL.revokeObjectURL(url); }, [logo]);
  useEffect(() => { if (!favicon) { setFaviconPreview(''); return; } const url = URL.createObjectURL(favicon); setFaviconPreview(url); return () => URL.revokeObjectURL(url); }, [favicon]);
  const change = (key: keyof Branding, value: string) => setSettings(s => s ? { ...s, [key]: value } : s);
  const save = async () => {
    if (!settings) return; setBusy(true);
    try {
      const result = await brandService.save(settings, logo, favicon, removeLogo, removeFavicon);
      setSettings(result); setLogo(null); setFavicon(null); setRemoveLogo(false); setRemoveFavicon(false); setConfirm(false);
      toast.success('Đã lưu thương hiệu. Tải lại trang để áp dụng.');
    } catch { toast.error('Không lưu được. Kiểm tra dữ liệu hoặc tải lại nếu cấu hình đã thay đổi.'); }
    finally { setBusy(false); }
  };
  if (error) return <p role="alert">{error}</p>;
  if (!settings) return <p role="status">Đang tải cài đặt…</p>;
  return <div className="mx-auto max-w-5xl space-y-6">
    <div><h1 className="text-2xl font-bold">Cài đặt thương hiệu</h1><p>Thay đổi áp dụng sau khi lưu và tải lại trang.</p></div>
    <Card><CardHeader><CardTitle>Thông tin và nhận diện</CardTitle></CardHeader><CardContent className="grid gap-4 md:grid-cols-2">
      {fields.map(f => <div className="grid gap-2" key={f.key}><Label htmlFor={f.key}>{f.label}</Label><Input id={f.key} type={f.type || 'text'} value={String(settings[f.key] ?? '')} onChange={e => change(f.key, e.target.value)} /></div>)}
      <div className="grid gap-2"><Label htmlFor="primaryColor">Màu chủ đạo</Label><Input id="primaryColor" type="color" value={settings.primaryColor} onChange={e => change('primaryColor', e.target.value)} /></div>
      <div className="grid gap-2"><Label htmlFor="logo">Logo (PNG, JPEG hoặc ảnh hợp lệ, tối đa 5 MB)</Label><Input id="logo" type="file" accept="image/png,image/jpeg,image/webp" onChange={e => { setLogo(e.target.files?.[0] || null); setRemoveLogo(false); }} />{settings.hasLogo && <label><Input type="checkbox" checked={removeLogo} onChange={e => { setRemoveLogo(e.target.checked); if (e.target.checked) setLogo(null); }} /> Xóa logo hiện tại</label>}</div>
      <div className="grid gap-2"><Label htmlFor="favicon">Favicon (ảnh tối đa 5 MB)</Label><Input id="favicon" type="file" accept="image/png,image/jpeg,image/webp" onChange={e => { setFavicon(e.target.files?.[0] || null); setRemoveFavicon(false); }} />{settings.hasFavicon && <label><Input type="checkbox" checked={removeFavicon} onChange={e => { setRemoveFavicon(e.target.checked); if (e.target.checked) setFavicon(null); }} /> Xóa favicon hiện tại</label>}</div>
    </CardContent></Card>
    <Card><CardHeader><CardTitle>Chính sách</CardTitle></CardHeader><CardContent className="grid gap-4"><label className="grid gap-2">Chính sách bảo mật<Textarea className="min-h-36 rounded border p-3" maxLength={50000} value={settings.privacyPolicy} onChange={e => change('privacyPolicy',e.target.value)} /></label><label className="grid gap-2">Điều khoản dịch vụ<Textarea className="min-h-36 rounded border p-3" maxLength={50000} value={settings.termsPolicy} onChange={e => change('termsPolicy',e.target.value)} /></label></CardContent></Card>
    <Card><CardHeader><CardTitle>Xem trước</CardTitle></CardHeader><CardContent className="space-y-3"><div className="flex items-center gap-3">{logoPreview ? <img className="h-10 w-10 object-contain" src={logoPreview} alt="Logo mới" /> : !removeLogo && settings.hasLogo && <img className="h-10 w-10 object-contain" src={brandImage('logo',settings.version)} alt="Logo hiện tại" />}<strong>{settings.siteName || 'Tên thương hiệu'}</strong></div>{faviconPreview && <div className="flex items-center gap-2">Favicon mới: <img className="h-6 w-6 object-contain" src={faviconPreview} alt="Favicon mới" /></div>}<span className="inline-block rounded px-4 py-2" style={{ backgroundColor: settings.primaryColor, color: contrastingText(settings.primaryColor) }}>Nút mẫu</span><p style={{ color: brandInk(settings.primaryColor) }}>Văn bản và liên kết mẫu</p><p>{[settings.contactEmail,settings.contactPhone,settings.address].filter(Boolean).join(' · ')}</p><p>{[settings.facebookUrl,settings.instagramUrl].filter(Boolean).join(' · ')}</p></CardContent></Card>
    <Button onClick={() => setConfirm(true)}>Xem và lưu thay đổi</Button>
    <Dialog open={confirm} onOpenChange={setConfirm}><DialogContent><DialogHeader><DialogTitle>Xác nhận áp dụng thương hiệu?</DialogTitle><DialogDescription>Thay đổi sẽ áp dụng ngay. Người xem cần tải lại trang để nhận cấu hình mới.</DialogDescription></DialogHeader><DialogFooter><Button variant="outline" onClick={() => setConfirm(false)}>Quay lại</Button><Button disabled={busy} onClick={() => void save()}>{busy ? 'Đang lưu…' : 'Xác nhận lưu'}</Button></DialogFooter></DialogContent></Dialog>
  </div>;
}
