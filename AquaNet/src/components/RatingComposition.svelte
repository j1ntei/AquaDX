<!-- Svelte 4.2.11 -->

<script lang="ts">
  import RatingCompSong from "./RatingCompSong.svelte";
  import { parseComposition, type GameName } from "../libs/scoring";
  import { type MusicMeta } from "../libs/generalTypes";

  export let title: string;
  export let comp: string | undefined;
  export let allMusics: Record<string, MusicMeta>;
  export let game: GameName;
  export let top: number | undefined = undefined;

  let split = comp?.split(",")?.filter(it => it.split(":")[0] !== '0')
    ?.map(it => parseComposition(it, allMusics, game))

  if (top) split = split?.toSorted((a, b) => b.score - a.score).slice(0, top)
  if (split) console.log("Split", split)

  const ratingValues = split
    ?.map(p => p.ratingChange !== undefined ? Number(p.ratingChange) : NaN)
    .filter(v => !Number.isNaN(v)) ?? []
  const averageRating = ratingValues.length > 0
    ? (ratingValues.reduce((sum, v) => sum + v, 0) / ratingValues.length).toFixed(2)
    : null

  const mustResize = split && split.length > 12
  let expanded = false
</script>

{#if split && split.length > 0 && comp}
  <div class="rating-composition-container">
    <h2>
      {#if mustResize}
        <button aria-expanded={expanded} on:click={() => expanded = !expanded}>
          {title}
          {#if averageRating !== null}<span class="avg-rating">{averageRating}</span>{/if}
          <span aria-hidden="true">{expanded ? '▴' : '▾'}</span>
        </button>
      {:else}
        {title}
        {#if averageRating !== null}<span class="avg-rating">{averageRating}</span>{/if}
      {/if}
    </h2>
    <div class="rating-composition" class:collapsed={mustResize && !expanded}>
      {#each split as p}
        <div>
          <RatingCompSong {p} {game}/>
        </div>
      {/each}
    </div>
  </div>
{/if}

<style lang="sass">
  @use "../vars"

  .rating-composition
    display: grid
    // 3 columns
    grid-template-columns: repeat(auto-fill, minmax(260px, 1fr))
    gap: vars.$gap

  .rating-composition-container
    container-type: inline-size

    button
      padding: 0
      border: none
      background: none
      color: inherit
      font: inherit
      width: 100%
      text-align: left

    .avg-rating
      margin: 0 0.5em
      font-size: 0.8em
      font-weight: 500
      color: vars.$c-good
      font-variant-numeric: tabular-nums

  // Show four complete rows and keep hidden links out of the tab order.
  .collapsed > div:nth-child(n+13)
    display: none
  @container (width < 820px)
    .collapsed > div:nth-child(n+9)
      display: none
  @container (width < 540px)
    .collapsed > div:nth-child(n+5)
      display: none
</style>
