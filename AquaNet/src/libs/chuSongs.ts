import type { ChuniBest } from './sdk'
import type { AllMusic } from './generalTypes'
import { DATA_HOST } from './config'

const difficulties = ['BASIC', 'ADVANCED', 'EXPERT', 'MASTER', 'ULTIMA']
const combined = 'ULTIMA+MASTER'
export const difficultyOptions = [
  { label: combined, value: combined },
  ...difficulties.map((label, value) => ({ label, value })).reverse(),
]
export const worldsEnd = "WORLD'S END"
const versionNames: Record<string, string> = {
  '1.00': 'CHUNITHM', '1.05': 'CHUNITHM PLUS',
  '1.10': 'AIR', '1.15': 'AIR PLUS',
  '1.20': 'STAR', '1.25': 'STAR PLUS',
  '1.30': 'AMAZON', '1.35': 'AMAZON PLUS',
  '1.40': 'CRYSTAL', '1.45': 'CRYSTAL PLUS',
  '1.50': 'PARADISE', '1.55': 'PARADISE LOST',
  '2.00': 'NEW', '2.05': 'NEW PLUS',
  '2.10': 'SUN', '2.15': 'SUN PLUS',
  '2.20': 'LUMINOUS', '2.25': 'LUMINOUS PLUS',
  '2.30': 'VERSE', '2.40': 'X-VERSE',
  '2.45': 'X-VERSE-X', '2.50': 'Mate',
}

export function versionName(version: string) {
  return versionNames[version] ?? version
}

const categories = ['POPS & ANIME', 'niconico', '東方Project', 'VARIETY', 'イロドリミドリ', 'ゲキマイ', 'ORIGINAL', 'GAME', '言ノ葉Project']
const collator = new Intl.Collator('ja', { numeric: true })
export const normalize = (text: string) => text.normalize('NFKC').toLowerCase().trim()

export function catalog(data: AllMusic) {
  return Object.entries(data).map(([id, music]) => {
    const special = !!music.worldsEndTag && music.worldsEndTag !== 'Invalid'
    const category = special ? worldsEnd : music.genre || 'Other'
    // e.g. "v2 2.45.00" identifies the X-VERSE-X release.
    const rawVersion = String(music.ver ?? '').trim()
    const version = rawVersion.match(/^(?:v\d+\s+)?(\d+\.\d{2})(?:\.\d+)?$/)?.[1] ?? rawVersion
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
      id, charts, category, special, music, version,
      search: normalize(music.name + ' ' + music.composer),
      cover: DATA_HOST + '/d/chu3/music/' + id.padStart(6, '0') + '.png',
    }
  })
}

export type Song = ReturnType<typeof catalog>[number]
export function chartFor(song: Song, level: number) {
  return song.special ? song.charts[0] : song.charts[level] ?? (level === 4 ? song.charts[3] : undefined)
}

export const levelOptions = Array.from({ length: 16 }, (_, i) => i + 1)
  .flatMap(n => n >= 9 && n < 16 ? [String(n), n + '+'] : [String(n)])

export const constantOptions = Array.from({ length: 151 }, (_, i) => ((160 - i) / 10).toFixed(1))

export function rangeValue(value: string, byConstant: boolean) {
  return byConstant ? Number(value) : levelOptions.indexOf(value)
}

export function emptyFilters() {
  return {
    min: '', max: '',
    byConstant: false, constant: { min: '', max: '' },
    genres: [] as string[], versions: [] as string[],
  }
}

export type SongFilters = ReturnType<typeof emptyFilters>
const storageKey = 'chu3.songList'
type Preferences = { level: number | typeof combined, group: string, sort: string, scoredFirst: boolean, filters: SongFilters }

export function loadPreferences(): Preferences {
  const defaults = { level: 3, group: 'category', sort: 'name', scoredFirst: false, filters: emptyFilters() }
  try {
    const saved = JSON.parse(localStorage.getItem(storageKey) ?? 'null')
    if (!saved) return defaults
    const groups = ['category', 'difficulty', 'version']
    const filters = saved.filters ?? {}
    const strings = (v: unknown) => Array.isArray(v) ? v.filter(x => typeof x === 'string') : []
    return {
      level: difficultyOptions.some(option => option.value === saved.level) ? saved.level : defaults.level,
      group: groups.includes(saved.group) ? saved.group : defaults.group,
      sort: [...groups, 'name', 'score'].includes(saved.sort) ? saved.sort : defaults.sort,
      scoredFirst: saved.scoredFirst === true,
      filters: {
        min: levelOptions.includes(filters.min) ? filters.min : '',
        max: levelOptions.includes(filters.max) ? filters.max : '',
        byConstant: filters.byConstant === true,
        constant: {
          min: constantOptions.includes(filters.constant?.min) ? filters.constant.min : '',
          max: constantOptions.includes(filters.constant?.max) ? filters.constant.max : '',
        },
        genres: strings(filters.genres),
        versions: strings(filters.versions),
      },
    }
  } catch {
    return defaults
  }
}

export function savePreferences(value: Preferences) {
  try {
    localStorage.setItem(storageKey, JSON.stringify(value))
  } catch {
    // Storage may be disabled. Keep the current page usable.
  }
}

const categoryOrder = (key: string) => categories.includes(key) ? categories.indexOf(key) : categories.length
const byCategory = (a: string, b: string) => categoryOrder(a) - categoryOrder(b) || collator.compare(a, b)
const byVersion = (a: string, b: string) => collator.compare(b, a)

export function filterOptions(songs: Song[]) {
  return {
    genres: [...new Set(songs.map(song => song.music.genre || 'Other'))].sort(byCategory),
    versions: [...new Set(songs.map(song => song.version))].sort(byVersion),
  }
}

export function folders(songs: Song[], query: string, prefs: Preferences, scores: Record<string, ChuniBest>) {
  const { level, group, sort, scoredFirst, filters } = prefs
  type Row = { song: Song, chart: Song['charts'][number], record?: ChuniBest }
  const groups = new Map<string, Row[]>()
  const term = normalize(query)
  const range = filters.byConstant ? filters.constant : filters
  const min = range.min ? rangeValue(range.min, filters.byConstant) : -Infinity
  const max = range.max ? rangeValue(range.max, filters.byConstant) : Infinity
  for (const song of songs) {
    if (!song.search.includes(term)) continue
    if (filters.genres.length && !filters.genres.includes(song.music.genre || 'Other')) continue
    if (filters.versions.length && !filters.versions.includes(song.version)) continue

    // Combined mode lists each real chart once, without ULTIMA's MASTER fallback.
    const charts = level === combined
      ? song.special ? song.charts : [song.charts[4], song.charts[3]]
      : [chartFor(song, level)]
    for (const chart of charts) {
      if (!chart) continue
      if (range.min || range.max) {
        if (song.special) continue
        const value = filters.byConstant ? chart.value : levelOptions.indexOf(chart.folder)
        if (value < min || value > max) continue
      }
      const key = song.special ? worldsEnd :
        group === 'version' ? song.version :
        group === 'category' ? song.category : chart.folder
      if (!groups.has(key)) groups.set(key, [])
      const record = scores[song.id + ':' + chart.level]
      groups.get(key)!.push({ song, chart, record })
    }
  }

  for (const rows of groups.values()) {
    rows.sort((a, b) => {
      const scoreA = a.record?.scoreMax ?? 0
      const scoreB = b.record?.scoreMax ?? 0
      if (scoredFirst && (scoreA > 0) !== (scoreB > 0)) return scoreA > 0 ? -1 : 1
      const order = sort === 'score' ? scoreB - scoreA :
        sort === 'difficulty' ? b.chart.value - a.chart.value :
        sort === 'version' ? byVersion(a.song.version, b.song.version) :
        sort === 'category' ? byCategory(a.song.category, b.song.category) : 0
      return order || collator.compare(a.song.music.name, b.song.music.name)
    })
  }
  return [...groups].sort(([a], [b]) => {
    if (a === worldsEnd || b === worldsEnd) return Number(a === worldsEnd) - Number(b === worldsEnd)
    if (group === 'version') return byVersion(a, b)
    if (group === 'category') return byCategory(a, b)
    return parseInt(b) - parseInt(a) || b.length - a.length
  })
}
