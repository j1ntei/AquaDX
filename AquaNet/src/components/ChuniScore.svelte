<script lang="ts">
  import { getMult } from '../libs/scoring'

  export let score: number | undefined
  export let loading = false

  $: rank = score ? String(getMult(score, 'chu3')[2]) : ''
</script>

{#if loading}
  <span>…</span>
{:else if score}
  <span class="score rank-{rank[0]}">
    <span class="grade">{rank}</span>
    <span class="number">{#each score.toLocaleString('en-US').split('') as ch}<span class:separator={ch === ','}>{ch}</span>{/each}</span>
  </span>
{:else}
  <span>—</span>
{/if}

<style lang="sass">
  @use "../vars"

  .score
    display: inline-flex
    align-items: baseline
    white-space: nowrap

  .grade
    min-width: var(--grade-width, 40px)
    text-align: left

  .number
    min-width: var(--number-width, 82px)
    text-align: right
    span
      display: inline-block
      width: .58em
      text-align: center
      &.separator
        width: .28em

  .rank-S
    background: vars.$grad-special
    background-clip: text
    color: transparent

  .rank-A
    color: #ff8a8a

  .rank-B
    color: #6ba6ff
</style>
