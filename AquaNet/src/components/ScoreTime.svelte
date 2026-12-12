<script context="module" lang="ts">
  import { readable } from "svelte/store"

  // One clock for all visible scores, stopped when the last row unmounts.
  const now = readable(Date.now(), set => {
    set(Date.now())
    const timer = setInterval(() => set(Date.now()), 15000)
    return () => clearInterval(timer)
  })
</script>

<script lang="ts">
  import moment from "moment"
  import { t } from "../libs/i18n"
  import { tooltip } from "../libs/ui"

  export let value: string | null | undefined

  function relative(timestamp: number, current: number) {
    const minutes = Math.floor((current - timestamp) / 60000)
    if (minutes < -1) return moment(timestamp).format("YYYY-MM-DD HH:mm")
    if (minutes < 1) return t("scoreTime.now")
    if (minutes < 60) return t("scoreTime.minutes", { n: minutes })
    if (minutes < 1440) return t("scoreTime.hours", { n: Math.floor(minutes / 60) })
    return t("scoreTime.days", { n: Math.floor(minutes / 1440) })
  }

  $: date = value ? moment(value, moment.ISO_8601, true) : null
  $: exact = date?.isValid() ? date.format("YYYY-MM-DD HH:mm:ss") : ""
</script>

{#if date && exact}
  {#key exact}
    <time datetime={date.toISOString()} aria-label={exact} use:tooltip={exact}>
      {relative(date.valueOf(), $now)}
    </time>
  {/key}
{/if}

<style lang="sass">
  time
    display: block
    width: fit-content
    color: #aaa
    font-size: .8rem
    font-weight: 500
    white-space: nowrap
</style>
