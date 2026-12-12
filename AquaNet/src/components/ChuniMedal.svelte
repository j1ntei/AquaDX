<script lang="ts">
  export let score: number | undefined
  export let fullCombo = false
  export let allJustice = false

  $: critical = score === 1_010_000
  $: label = critical ? 'ALL JUSTICE CRITICAL' : 'ALL JUSTICE'
</script>

{#if critical || allJustice}
  <span class="medal" class:critical role="img" aria-label={label} title={label}>
    {critical ? 'AJC' : 'AJ'}
  </span>
{:else if fullCombo}
  <img src="/assets/imgs/Full Combo.png" width="32" height="32" alt="FULL COMBO" title="FULL COMBO" />
{/if}

<style lang="sass">
  .medal
    display: grid
    place-items: center
    width: 32px
    height: 32px
    box-sizing: border-box
    border-radius: 50%
    background: radial-gradient(#f67b52, #b22236 56%, #ffdc98 58%, #bb3835 67%)
    border: 1px solid #ffb58a
    color: #fff698
    font-size: 13px
    font-weight: 800
    text-shadow: 0 1px 2px #670021
    &.critical
      background: radial-gradient(#fff6c8, #ffc355 56%, transparent 59%), conic-gradient(#8ef, #ffc1ed, #fff195, #8ef)
      color: #732640
      text-shadow: none
      border-color: #fff4ad
      font-size: 11px
</style>
