export const eventCategories = [
  { id: 'Music', label: 'Âm nhạc', icon: 'music_note' },
  { id: 'Comedy', label: 'Hài kịch', icon: 'theater_comedy' },
  { id: 'Sports', label: 'Thể thao', icon: 'sports_baseball' },
  { id: 'Conference', label: 'Hội thảo', icon: 'groups' },
  { id: 'Arts', label: 'Nghệ thuật', icon: 'palette' },
  { id: 'Other', label: 'Khác', icon: 'category' },
] as const

export type EventCategory = typeof eventCategories[number]['id']
type SearchableEvent = { title: string; location: string; description?: string | null; category?: string | null }

const normalized = (value: string) => value.trim().toLocaleLowerCase('vi-VN')

export function categorizeEvent(event: SearchableEvent): EventCategory {
  const aliases: Record<string, EventCategory> = {
    'âm nhạc': 'Music', music: 'Music', 'hài kịch': 'Comedy', comedy: 'Comedy',
    'thể thao': 'Sports', sports: 'Sports', 'hội thảo': 'Conference', conference: 'Conference',
    'nghệ thuật': 'Arts', arts: 'Arts', 'khác': 'Other', other: 'Other',
  }
  if (event.category?.trim()) return aliases[normalized(event.category)] ?? 'Other'
  const tag = event.description?.match(/\[category:\s*(music|comedy|sports|conference|arts|other)\]/i)?.[1]
  if (tag) return aliases[normalized(tag)]
  const text = normalized(`${event.title} ${event.description ?? ''}`)
  if (/music|concert|festival|nhạc|ca sĩ/.test(text)) return 'Music'
  if (/comedy|hài/.test(text)) return 'Comedy'
  if (/sports|football|bóng đá|thể thao/.test(text)) return 'Sports'
  return 'Other'
}

export function matchesEventFilter(event: SearchableEvent, search: string, category: EventCategory | 'All'): boolean {
  const query = normalized(search)
  return [event.title, event.location, event.description ?? ''].some(value => normalized(value).includes(query))
    && (category === 'All' || categorizeEvent(event) === category)
}
