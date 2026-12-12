<script lang="ts">
  import SongFilterPanel from "../components/SongFilterPanel.svelte"
  import ScoreTime from "../components/ScoreTime.svelte"
  import ChuniScore from "../components/ChuniScore.svelte"
  import ChuniMedal from "../components/ChuniMedal.svelte"
  import { DATA, GAME, USER, type ChuniBest } from '../libs/sdk'
  import { catalog, chartFor, difficultyOptions, folders, loadPreferences, savePreferences, versionName, type Song } from '../libs/chuSongs'
  import { coverNotFound, title } from '../libs/ui'
  import { t } from '../libs/i18n'

  export let musicId = ''
  const params = new URLSearchParams(location.search)
  const loggedIn = USER.isLoggedIn()
  const prefs = loadPreferences()
  let chartLevel = Number(params.get('level') ?? 3)
  let level = prefs.level
  let group = prefs.group
  let sort = prefs.sort
  let filters = prefs.filters
  let scoredFirst = prefs.scoredFirst
  $: preferences = { level, group, sort, scoredFirst, filters }
  $: if (!musicId) savePreferences(preferences)
  let query = ''
  let expanded: Record<string, boolean> = {}
  let songs: Song[] = []
  let loading = true
  let failed = false
  let scoreError = false
  let loadingScores = loggedIn
  let scores: Record<string, ChuniBest> = {}
  let favorites: Set<number> | undefined
  let favoriteBusy = false
  let favoriteError = ''

  async function updateFavorites(id?: number) {
    if (!loggedIn || favoriteBusy) return
    favoriteBusy = true
    favoriteError = ''
    const previous = favorites
    try {
      if (id === undefined) {
        favorites = new Set(await GAME.chuFavoriteSongs())
      } else if (previous) {
        const add = !previous.has(id)
        favorites = new Set(previous)
        if (add) favorites.add(id)
        else favorites.delete(id)
        favorites = new Set(await GAME.setChuFavoriteSong(id, add))
      }
    } catch (error) {
      favorites = previous
      favoriteError = error instanceof Error && error.message === 'Favorite list is full'
        ? t('songs.favoriteFull') : t('songs.favoriteError')
    } finally {
      favoriteBusy = false
    }
  }

  const music = DATA.allMusic('chu3')
  music.then(data => songs = catalog(data))
    .catch(() => failed = true).finally(() => loading = false)

  if (loggedIn) {
    void updateFavorites()
    const request = musicId
      ? GAME.chuSongBest(Number(musicId))
      : Promise.all([USER.me(), music]).then(([user, data]) => GAME.chuScores(user.username, Object.keys(data).map(Number)))
    request.then(rows => {
      scores = Object.fromEntries(rows.map(row => [row.musicId + ':' + row.level, row]))
    }).catch(() => scoreError = true).finally(() => loadingScores = false)
  }

  $: song = songs.find(item => item.id === musicId)
  $: selected = song && (chartFor(song, chartLevel) ?? song.charts[3])
  $: best = selected && scores[musicId + ':' + selected.level]
  $: ranking = selected && GAME.chuRanking(Number(musicId), selected.level)
  $: groups = musicId ? [] : folders(songs, query, preferences, scores)
  $: title(song?.music.name ?? t('navigation.songs'))

  function switchChart(index: number) {
    chartLevel = index
    history.replaceState(null, '', '?level=' + index)
  }
</script>

<svelte:window on:pageshow={event => { if (event.persisted) void updateFavorites() }} />

{#snippet chartLabel(chart: Song['charts'][number])}
  {chart.name} <b>{chart.label}</b>
  {#if chart.level !== 10}
    <span class="constant" title={t('songs.constant')}>{chart.value.toFixed(1)}</span>
  {/if}
{/snippet}

{#snippet favoriteButton(item: Song)}
  {#if loggedIn}
    {@const id = Number(item.id)}
    {@const active = favorites?.has(id) ?? false}
    {@const action = active ? t('userbox.picker.favoriteRemove') : t('userbox.picker.favoriteAdd')}
    <button class="favorite" class:active aria-pressed={active} aria-label={action + ' · ' + item.music.name}
      title={action} disabled={!favorites || favoriteBusy} on:click={() => updateFavorites(id)}>
      {active ? '★' : '☆'}
    </button>
  {/if}
{/snippet}

<main class="content songs">
  <header>
    {#if musicId}<a href="/songs">← {t('navigation.songs')}</a>
    {:else}<h2>{t('navigation.songs')}</h2>{/if}
    <small>CHUNITHM</small>
  </header>
  {#if favoriteError}
    <div role="alert" class="favorite-error">
      {favoriteError}
      {#if !favorites}<button on:click={() => updateFavorites()}>{t('songs.retry')}</button>{/if}
    </div>
  {/if}
  {#if scoreError}<p>{t('songs.scoreError')}</p>{/if}
  {#if loading}
    <p>…</p>
  {:else if failed}
    <p>{t('songs.error')}</p>
  {:else if musicId}
    {#if song && selected}
      <section class="hero">
        <img src={song.cover} alt="" on:error={coverNotFound} />
        <div>
          <small>{song.music.genre} · {song.music.ver}</small>
          <div class="song-title">
            <h2>{song.music.name}</h2>
            {@render favoriteButton(song)}
          </div>
          <span>{song.music.composer}</span>
        </div>
      </section>
      <div class="tabs">
        {#each [...song.charts].reverse() as chart}
          <button class="level-{chart.level === 10 ? 5 : chart.level}" aria-pressed={chart === selected}
            on:click={() => switchChart(chart.level)}>
            {@render chartLabel(chart)}
          </button>
        {/each}
      </div>
      {#if loggedIn && !scoreError}
        <header class="personal">
          <div>
            {t('songs.best')}
            <ScoreTime value={best?.achievedAt} />
          </div>
          <div class="achievement">
            <ChuniMedal score={best?.scoreMax} fullCombo={best?.isFullCombo} allJustice={best?.isAllJustice} />
            <ChuniScore loading={loadingScores} score={best?.scoreMax} />
          </div>
        </header>
      {/if}
      <header><h3>{t('navigation.rankings')}</h3><small>{t('songs.top')}</small></header>
      {#await ranking ?? []}
        <p>…</p>
      {:then rows}
        <div>
          {#each rows as row}
            <a class="rank" href="/u/{encodeURIComponent(row.username)}/chu3">
              <small>#{rows.findIndex(r => r.score === row.score) + 1}</small>
              <div class="player">
                {row.name}
                <ScoreTime value={row.achievedAt} />
              </div>
              <div class="achievement">
                <ChuniMedal score={row.score} fullCombo={row.fullCombo} allJustice={row.allJustice} />
                <ChuniScore score={row.score} />
              </div>
            </a>
          {:else}
            <p>{t('songs.none')}</p>
          {/each}
        </div>
      {:catch}
        <p>{t('songs.rankingError')}</p>
      {/await}
    {:else}
      <p>{t('songs.missing')}</p>
    {/if}
  {:else}
    <div class="filters">
      <input type="search" placeholder={t('songs.search')} aria-label={t('songs.search')} bind:value={query} on:input={() => expanded = {}} />
      <select aria-label={t('songs.difficulty')} bind:value={level}>
        {#each difficultyOptions as option}
          <option value={option.value}>{option.label}</option>
        {/each}
      </select>
      <label>{t('songs.group')}
        <select bind:value={group}>
          <option value="category">{t('songs.category')}</option>
          <option value="version">{t('songs.version')}</option>
          <option value="difficulty">{t('songs.difficulty')}</option>
        </select>
      </label>
      <label>{t('songs.sort')}
        <select bind:value={sort}>
          <option value="category">{t('songs.category')}</option>
          <option value="version">{t('songs.version')}</option>
          <option value="difficulty">{t('songs.difficulty')}</option>
          <option value="name">{t('songs.name')}</option>
          <option value="score">{t('songs.score')}</option>
        </select>
      </label>
    </div>
    <SongFilterPanel {songs} bind:filters />
    {#if loggedIn && !scoreError}
      <div class="score-options">
        <label>
          <input type="checkbox" role="switch" checked={sort === 'score' || scoredFirst}
            disabled={sort === 'score'} on:change={e => scoredFirst = e.currentTarget.checked} />
          {t('songs.scoredFirst')}
        </label>
        <small>{t('songs.best')}</small>
      </div>
    {/if}
    {#each groups as [key, rows] (key)}
      {@const open = expanded[key] ?? !!query.trim()}
      <details {open} on:toggle={event => expanded[key] = event.currentTarget.open}>
        <summary>{group === 'version' ? versionName(key) : key} <small>{rows.length}</small></summary>
        {#if open}
          {#each rows as {song: item, chart, record} (item.id + ':' + chart.level)}
            <div class="song-row">
              <a class="track" href="/songs/{item.id}?level={chart.level}">
                <img class="jacket" loading="lazy" src={item.cover} alt="" on:error={coverNotFound} />
                <div class="track-info">
                  <b>{item.music.name}</b>
                  {#if group === 'version'}
                    <small>{item.category}</small>
                  {:else if sort === 'version'}
                    <small>{group === 'difficulty' ? item.category + ' · ' : ''}{versionName(item.version)}</small>
                  {:else if group === 'difficulty'}
                    <small>{item.category}</small>
                  {/if}
                </div>
                <div class="result">
                  <span class="difficulty level-{chart.level === 10 ? 5 : chart.level}">{@render chartLabel(chart)}</span>
                  {#if loggedIn && !scoreError}
                    <div class="list-score">
                      {#if record}
                        <div class="medal">
                          <ChuniMedal score={record.scoreMax} fullCombo={record.isFullCombo} allJustice={record.isAllJustice} />
                        </div>
                      {/if}
                      <ChuniScore loading={loadingScores} score={record?.scoreMax} />
                    </div>
                  {/if}
                </div>
              </a>
              {@render favoriteButton(item)}
            </div>
          {/each}
        {/if}
      </details>
    {:else}
      <p>{t('songs.empty')}</p>
    {/each}
  {/if}
</main>

<style lang="sass">
  @use "../vars"

  .songs
    gap: 12px
    overflow-wrap: anywhere

  header, .hero, .track, .rank, .tabs
    display: flex
    align-items: center
    gap: 16px

  header
    justify-content: space-between

  h2, h3
    margin: 6px 0

  small
    color: #bbb

  .filters
    display: grid
    grid-template-columns: 1fr auto auto auto
    align-items: end
    gap: 12px
    margin-bottom: 8px

  label
    display: grid
    gap: 4px
    color: vars.$c-main
    font-size: .875rem

  .filters input, .filters select
    min-width: 0
    height: 44px
    padding: 0 12px
    font-size: 1rem
    color: white

  .personal, details
    background: vars.$ov-light
    border-radius: vars.$border-radius
    overflow: hidden

  .personal, summary
    padding: 14px 18px

  summary
    cursor: pointer
    font-weight: bold
    color: vars.$c-main
    small
      float: right

  .score-options
    display: flex
    align-items: center
    justify-content: space-between
    gap: 8px
    padding-right: 8px

    label
      display: flex
      align-items: center
      gap: 8px
      min-height: 36px

    input
      width: 36px
      height: 20px
      border-radius: 12px
      padding: 2px
      &::before
        content: ""
        display: block
        width: 14px
        height: 14px
        border-radius: 50%
        background: vars.$c-main
        transition: transform 150ms
      &:checked::before
        transform: translateX(16px)
        background: vars.$c-bg
      &:disabled
        opacity: .65
        cursor: default
      &:focus-visible
        outline: 2px solid vars.$c-main
        outline-offset: 3px

  .song-row, .song-title
    display: flex
    align-items: center
    gap: 8px

  .song-row, .rank
    &:nth-child(even)
      background: vars.$ov-dark

  .song-row
    padding-right: 8px

  .track
    flex: 1
    min-width: 0

  .favorite
    flex: 0 0 44px
    padding: 0
    height: 44px
    font-size: 1.75rem
    line-height: 1
    color: vars.$c-main
    background: transparent
    opacity: 1
    &.active
      color: #ffda55
    &:disabled
      cursor: wait

  .favorite-error
    position: sticky
    top: 8px
    z-index: 1
    background: vars.$c-bg
    color: vars.$c-error
    padding: 10px

  .track, .rank
    padding: 10px 16px
    color: inherit

  summary:hover, .song-row:hover, .rank:hover
    background: vars.$ov-lighter

  .track-info, .player
    flex: 1
    min-width: 0

  .track-info small, .track-info b
    display: block

  .track-info b, .player
    color: vars.$c-main

  img
    width: 56px
    aspect-ratio: 1
    border-radius: 8px

  .list-score
    display: flex
    align-items: center
    gap: 6px
    .medal
      display: flex
      zoom: .8
      &:empty
        display: none

  .hero
    margin: 12px 0
    img
      width: 25%
      max-width: 160px
      border-radius: vars.$border-radius

  .tabs
    flex-wrap: wrap
    gap: 8px
    button
      flex: 1
      padding: 12px 8px
      font-size: .875rem
      border-bottom: 3px solid rgb(var(--lv-color, 220, 220, 220))
      &[aria-pressed=true]
        background: rgb(var(--lv-color, 220, 220, 220))
        color: #111
        font-weight: bold

  .constant
    display: inline-block
    border-left: 1px solid currentColor
    margin-left: .35em
    padding-left: .55em
    line-height: 1
    font-variant-numeric: tabular-nums

  .result
    display: grid
    justify-items: end
    gap: 4px
    .difficulty
      display: block
      padding: 2px 6px
      font-size: .75rem
      font-weight: bold
      border-radius: 6px
      background: rgba(var(--lv-color, 220, 220, 220), .36)

  .achievement
    display: flex
    align-items: center
    gap: 8px
    min-height: 32px

  .rank small
    width: 3em

  @media (max-width: 800px)
    .filters
      grid-template-columns: repeat(2, minmax(0, 1fr))
      input, > select
        grid-column: span 2

  @media (max-width: vars.$w-mobile)
    main.songs
      margin-top: 24px
      padding: 16px
    .track, .rank
      gap: 8px
      padding: 10px 8px
      font-size: .875rem
    .song-row
      gap: 0
      padding-right: 0
    .track
      display: grid
      grid-template-columns: auto 1fr
      row-gap: 4px
      padding-right: 0
      .jacket
        grid-row: span 2
    .list-score
      --grade-width: 2.5em
      --number-width: 4.7em
      gap: 4px
      .medal
        zoom: .75
    .result
      display: flex
      align-items: center
      flex-wrap: wrap
      gap: 6px
    .result .difficulty
      padding-inline: 4px
      font-size: .68rem
    img
      width: 42px
    .tabs
      display: grid
      grid-template-columns: repeat(2, minmax(0, 1fr))
      button
        padding: 12px 3px
        font-size: clamp(.7rem, 3.35vw, .875rem)
      button:last-child:nth-child(odd)
        grid-column: span 2
    .hero h2
      font-size: 1.15rem
</style>
