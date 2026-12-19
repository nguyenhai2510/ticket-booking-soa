import { z } from 'zod'

function validHttps(value: string) {
  if (!/^https:\/\//i.test(value) || /[\\\s]/.test(value)) return false
  try { const url = new URL(value); return url.protocol === 'https:' && !!url.hostname && !url.username && !url.password } catch { return false }
}

function validLink(value: string) {
  return value.length <= 2048 && ((value.startsWith('/') && !value.startsWith('//') && !/[\\\s]/.test(value)) || validHttps(value))
}

function validImage(value: string) {
  return value.length <= 2048 && (/^\/api\/events\/images\/[0-9a-f-]{36}$/i.test(value) || validHttps(value))
}

export const bannerSchema = z.object({
  title: z.string().max(200, 'Tiêu đề tối đa 200 ký tự').trim().min(1, 'Tiêu đề không được để trống'),
  imageUrl: z.string().refine(validImage, 'Dùng ảnh sự kiện hoặc URL HTTPS hợp lệ'),
  linkUrl: z.string().refine(validLink, 'Dùng đường dẫn trong trang hoặc URL HTTPS hợp lệ'),
  displayOrder: z.preprocess(value => value === '' ? undefined : value, z.coerce.number().int('Thứ tự phải là số nguyên').min(0, 'Thứ tự tối thiểu là 0').max(10000, 'Thứ tự tối đa là 10000')),
  isActive: z.boolean().default(true),
})
