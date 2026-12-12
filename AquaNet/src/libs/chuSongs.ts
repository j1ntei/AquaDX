import type { AllMusic } from './generalTypes'
import { DATA_HOST } from './config'

export const difficulties = ['BASIC', 'ADVANCED', 'EXPERT', 'MASTER', 'ULTIMA']
export const worldsEnd = "WORLD'S END"
const categories = ['POPS & ANIME', 'niconico', '東方Project', 'VARIETY', 'イロドリミドリ', 'ゲキマイ', 'ORIGINAL', 'GAME', '言ノ葉Project']
const collator = new Intl.Collator('ja', { numeric: true })
export const normalize = (text: string) => text.normalize('NFKC').toLowerCase().trim()

export function catalog(data: AllMusic) {
  return Object.entries(data).map(([id, music]) => {
    const special = !!music.worldsEndTag && music.worldsEndTag !== 'Invalid'
    const category = special ? worldsEnd : music.genre || 'Other'
    const charts = music.notes.map(({ lv }, index) => {
      const base = Math.floor(lv)
      const label = base + (base >= 9 && lv >= base + 0.5 ? '+' : '')
      return {
        level: special ? 10 : index,
        value: special ? music.worldsEndStars ?? 0 : lv,
        folder: special ? worldsEnd : label,
        name: special ? worldsEnd : difficulties[index],
        label: special ? music.worldsEndTag + ' ★' + music.worldsEndStars : label,
      }
    })
    return {
      id, charts, category, special, music,
      search: normalize(music.name + ' ' + music.composer),
      cover: DATA_HOST + '/d/chu3/music/' + id.padStart(6, '0') + '.png',
    }
  })
}

export type Song = ReturnType<typeof catalog>[number]
export function chartFor(song: Song, level: number) {
  return song.special ? song.charts[0] : song.charts[level] ?? (level === 4 ? song.charts[3] : undefined)
}

export function folders(songs: Song[], level: number, group: string, sort: string, query: string) {
  type Row = { song: Song, chart: Song['charts'][number] }
  const groups = new Map<string, Row[]>()
  const term = normalize(query)
  for (const song of songs) {
    const chart = chartFor(song, level)
    if (!chart || !song.search.includes(term)) continue
    const key = group === 'category' ? song.category : chart.folder
    if (!groups.has(key)) groups.set(key, [])
    groups.get(key)!.push({ song, chart })
  }

  const categoryOrder = (key: string) => categories.includes(key) ? categories.indexOf(key) : categories.length
  const byCategory = (a: string, b: string) => categoryOrder(a) - categoryOrder(b) || collator.compare(a, b)
  for (const rows of groups.values()) {
    rows.sort((a, b) => {
      const order = sort === 'difficulty' ? b.chart.value - a.chart.value :
        sort === 'category' ? byCategory(a.song.category, b.song.category) : 0
      return order || collator.compare(a.song.music.name, b.song.music.name)
    })
  }
  return [...groups].sort(([a], [b]) => {
    if (a === worldsEnd || b === worldsEnd) return Number(a === worldsEnd) - Number(b === worldsEnd)
    if (group === 'category') return byCategory(a, b)
    return parseInt(b) - parseInt(a) || b.length - a.length
  })
}
