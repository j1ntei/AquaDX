<!-- Svelte 4.2.11 -->

<script lang="ts">
  import { slide } from "svelte/transition";
  import { t } from "../libs/i18n";
  import type { GenericGameSummary } from "../libs/generalTypes";

  export let g: GenericGameSummary
  export let game: string

  function levelSortValue(lv: string): number {
    const plus = lv.endsWith("+") ? 0.5 : 0
    return parseFloat(lv) + plus
  }

  let ranks: GenericGameSummary["detailedRanks"]
  $: ranks = game === "chu3" ? { "16": {}, "15+": {}, ...g.detailedRanks } : g.detailedRanks
  $: detail = Object.entries(ranks).toSorted((a, b) => levelSortValue(b[0]) - levelSortValue(a[0]))
</script>

<div class="rank-detail-container fw-block" transition:slide>
  <div>
    <h2>{t("UserHome.RankDetail.Title")}</h2>
    <table><tbody>
      <!-- rankDetails: { Level : { Rank : Count } } -->
      <!-- Rows are levels, columns are ranks -->

      <!-- Headers -->
      <tr>
        <th>{t("UserHome.RankDetail.Level")}</th>
        {#each Object.values(g.ranks) as rankMap}<th>{rankMap.name}</th>{/each}
      </tr>

      <!-- Data -->
      {#each detail as [level, rankMap]}
        <tr>
          <td>{level}</td>
          {#each g.ranks as r}<td>{rankMap[r.name] ?? 0}</td>{/each}
        </tr>
      {/each}
    </tbody></table>
  </div>
</div>

<style lang="sass">
  @use "../vars"

  .rank-detail-container
    > div
      margin: 1em auto
      max-width: 500px
      overflow-x: auto

    table
      width: 100%
      border-collapse: collapse
      table-layout: fixed

      th:not(:first-child)
        background: vars.$grad-special
        -webkit-background-clip: text
        -webkit-text-fill-color: transparent
        background-clip: text
        color: vars.$c-main
        padding: 0.5em

      th, td
        padding: 0.5em
        text-align: center

        &:first-child
          color: vars.$c-main

      @media (max-width: vars.$w-mobile)
        th:not(:first-child)
          padding: 0.35em 0.15em

        th, td
          padding: 0.35em 0.15em
          font-size: 0.85rem
</style>
