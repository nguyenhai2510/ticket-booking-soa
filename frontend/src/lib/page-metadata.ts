type PageEvent = { title: string; description?: string | null; imageUrl?: string | null; id: string }
const defaultDescription = 'Khám phá sự kiện và đặt vé trực tuyến.'

function setMeta(doc: Document, attribute: 'name' | 'property', key: string, value: string | null) {
  let node = doc.head.querySelector<HTMLMetaElement>(`meta[${attribute}="${key}"]`)
  if (value === null) { node?.remove(); return }
  if (!node) { node = doc.createElement('meta'); node.setAttribute(attribute, key); doc.head.appendChild(node) }
  node.content = value
}

export function setPageMetadata(doc: Document, origin: string, site: string, event?: PageEvent | null) {
  const title = event?.title || site
  const description = event?.description?.replace(/\[Category:\s*(Music|Comedy|Sports|Other)\]$/i, '').trim().slice(0, 160) || defaultDescription
  doc.title = event ? `${title} · ${site}` : site
  setMeta(doc, 'name', 'description', description)
  setMeta(doc, 'property', 'og:site_name', site)
  setMeta(doc, 'property', 'og:title', title)
  setMeta(doc, 'property', 'og:description', description)
  setMeta(doc, 'property', 'og:url', event ? new URL(`/events/${event.id}`, origin).href : null)
  let image: string | null = null
  if (event?.imageUrl) {
    try { const url = new URL(event.imageUrl, origin); if (['http:', 'https:'].includes(url.protocol)) image = url.href } catch { /* ignore invalid URLs */ }
  }
  setMeta(doc, 'property', 'og:image', image)
  setMeta(doc, 'name', 'twitter:card', event ? (image ? 'summary_large_image' : 'summary') : null)
  setMeta(doc, 'name', 'twitter:title', event ? title : null)
  setMeta(doc, 'name', 'twitter:description', event ? description : null)
}
