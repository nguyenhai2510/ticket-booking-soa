import listings from './showcase.json'

export function getShowcase(id: string) {
  const item = listings.find(entry => entry.id === id)
  if (!item) return undefined
  return { originalDate: item.originalDate, source: item.source, photoCredit: 'Vietnam Tourism · vietnam.travel' }
}
