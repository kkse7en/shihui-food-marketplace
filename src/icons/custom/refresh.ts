import { defineIcon } from '../define'

export default defineIcon(
  '<g fill="none" stroke="currentColor" stroke-linecap="round" stroke-linejoin="round" stroke-width="2">' +
    '<path stroke-dasharray="44" d="M20 12a8 8 0 0 1 -13.7 5.6">' +
      '<animate fill="freeze" attributeName="stroke-dashoffset" dur="0.4s" values="44;0"/>' +
    '</path>' +
    '<path stroke-dasharray="44" d="M4 12a8 8 0 0 1 13.7 -5.6">' +
      '<animate fill="freeze" attributeName="stroke-dashoffset" begin="0.35s" dur="0.4s" values="44;0"/>' +
    '</path>' +
    '<path stroke-dasharray="10" stroke-dashoffset="10" d="M17.7 2.6v4.2h-4.2M6.3 21.4v-4.2h4.2">' +
      '<animate fill="freeze" attributeName="stroke-dashoffset" begin="0.75s" dur="0.2s" to="0"/>' +
    '</path>' +
  '</g>',
)
