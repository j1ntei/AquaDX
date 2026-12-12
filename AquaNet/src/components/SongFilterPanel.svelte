<script lang="ts">
  import { emptyFilters, filterOptions, levelOptions, versionName, type Song, type SongFilters } from '../libs/chuSongs'
  import { t } from '../libs/i18n'

  export let songs: Song[]
  export let filters: SongFilters

  let open = false
  $: options = filterOptions(songs)
  $: active = [
    ...(filters.min || filters.max ? [(filters.min || '1') + ' – ' + (filters.max || '16')] : []),
    ...filters.genres,
    ...filters.versions.map(versionName),
  ]

  function changeBound(bound: 'min' | 'max', value: string) {
    filters[bound] = value
    if (filters.min && filters.max && levelOptions.indexOf(filters.min) > levelOptions.indexOf(filters.max)) {
      filters[bound === 'min' ? 'max' : 'min'] = value
    }
  }
</script>

<section>
  <div class="toolbar">
    <button type="button" aria-expanded={open} on:click={() => open = !open}>
      {t('songs.filters')} {open ? '▴' : '▾'}
    </button>
    {#if active.length}
      <small title={active.join(' · ')}>{active.join(' · ')}</small>
      <button type="button" class="clear" on:click={() => filters = emptyFilters()}>{t('songs.clear')}</button>
    {/if}
  </div>
  {#if open}
    <div class="panel">
      <fieldset>
        <legend>{t('songs.range')}</legend>
        <div class="range">
          <select aria-label={t('songs.min')} value={filters.min} on:change={e => changeBound('min', e.currentTarget.value)}>
            <option value="">{t('songs.any')}</option>
            {#each levelOptions as level}<option value={level}>{level}</option>{/each}
          </select>
          <span>–</span>
          <select aria-label={t('songs.max')} value={filters.max} on:change={e => changeBound('max', e.currentTarget.value)}>
            <option value="">{t('songs.any')}</option>
            {#each levelOptions as level}<option value={level}>{level}</option>{/each}
          </select>
        </div>
      </fieldset>
      <fieldset>
        <legend>{t('songs.genre')}</legend>
        <div class="choices">
          {#each options.genres as genre}
            <label><input type="checkbox" bind:group={filters.genres} value={genre} />{genre}</label>
          {/each}
        </div>
      </fieldset>
      <fieldset>
        <legend>{t('songs.version')}</legend>
        <div class="choices">
          {#each options.versions as version}
            <label><input type="checkbox" bind:group={filters.versions} value={version} />{versionName(version)}</label>
          {/each}
        </div>
      </fieldset>
    </div>
  {/if}
</section>

<style lang="sass">
  @use "../vars"

  .toolbar, .range, label
    display: flex
    align-items: center
    gap: 8px

  button, select
    font-size: .875rem
    min-height: 40px
    padding: 6px 12px

  select
    min-width: 96px

  small
    overflow: hidden
    text-overflow: ellipsis
    white-space: nowrap
    color: vars.$c-main

  .clear
    margin-left: auto
    color: vars.$c-main

  .panel
    display: grid
    gap: 14px
    padding: 16px
    margin-top: 10px
    background: vars.$ov-light
    border-radius: vars.$border-radius

  fieldset
    border: 0
    padding: 0
    margin: 0
    min-width: 0

  legend
    color: vars.$c-main
    font-weight: bold
    margin-bottom: 6px

  .choices
    display: grid
    grid-template-columns: repeat(auto-fit, minmax(158px, 1fr))
    gap: 4px 12px

  label
    font-size: .875rem
    min-height: 34px
    &:has(:checked)
      color: vars.$c-main

  input[type="checkbox"]
    border-radius: 4px
    &:checked::after
      content: '✓'
      display: block
      color: vars.$c-bg
      font-weight: bold
      text-align: center
      line-height: 1

  @media (max-width: vars.$w-mobile)
    .toolbar
      flex-wrap: wrap
      small
        order: 1
        width: 100%
        white-space: normal
    .panel
      padding: 12px
    .choices
      grid-template-columns: repeat(2, minmax(0, 1fr))
      gap: 4px 8px
    label
      font-size: .78rem
      min-height: 40px
    .range select
      flex: 1
</style>
